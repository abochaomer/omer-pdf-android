package com.omer.pdf.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.os.ParcelFileDescriptor
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.omer.pdf.data.ReadingMode
import com.omer.pdf.data.ScanImageQuality
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.graphics.blend.BlendMode
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.Normalizer
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class PdfNeedPasswordException(val wrongPassword: Boolean) : Exception("Password required")

data class OutlineEntry(
    val title: String,
    val pageIndex: Int,
    val level: Int
)

data class SearchHit(
    val pageIndex: Int,
    val snippet: String
)

enum class PdfAnnotKind {
    PEN, HIGHLIGHT, RECT, ARROW, TEXT, NOTE, SIGNATURE
}

/**
 * Normalized coordinates (0f..1f) relative to the displayed page (top-left origin),
 * so annotations always map accurately regardless of screen zoom, DPI, or page /Rotate!
 */
data class PageAnnotation(
    val id: String = java.util.UUID.randomUUID().toString(),
    val pageIndex: Int,
    val kind: PdfAnnotKind,
    val colorArgb: Int = 0xFFE53935.toInt(),
    val strokeWidthNorm: Float = 0.0045f,
    val points: List<NormalizedPoint> = emptyList(),
    val start: NormalizedPoint = NormalizedPoint(0.2f, 0.2f),
    val end: NormalizedPoint = NormalizedPoint(0.6f, 0.35f),
    val text: String = "",
    val signaturePngPath: String? = null
)

data class OrganizeSpec(
    val sourcePageIndex: Int,
    val rotationDeltaDeg: Int = 0
)

enum class PdfCompressPreset(val maxImageDim: Int, val jpegQuality: Float) {
    LOW(2600, 0.86f),
    MEDIUM(1700, 0.72f),
    HIGH(1150, 0.54f)
}

data class CompressStats(
    val outputFile: File,
    val beforeBytes: Long,
    val afterBytes: Long,
    val imagesRecompressed: Int
) {
    val savedPercent: Int
        get() = if (beforeBytes <= 0 || afterBytes >= beforeBytes) 0
        else (((beforeBytes - afterBytes) * 100L) / beforeBytes).toInt()
}

/**
 * Thread-safe PDF rendering session backed by Android's native C++/PDFium PdfRenderer.
 */
class PdfRenderSession private constructor(
    val originalFile: File,
    private val renderableFile: File,
    val password: String?,
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer
) : AutoCloseable {

    private val lock = Any()
    val pageCount: Int = renderer.pageCount
    private val pageAspectRatios = FloatArray(pageCount)

    init {
        synchronized(lock) {
            for (i in 0 until pageCount) {
                renderer.openPage(i).use { p ->
                    val w = p.width.coerceAtLeast(1).toFloat()
                    val h = p.height.coerceAtLeast(1).toFloat()
                    pageAspectRatios[i] = w / h
                }
            }
        }
    }

    fun getAspectRatio(pageIndex: Int): Float =
        pageAspectRatios[pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))]

    fun renderPage(pageIndex: Int, targetWidthPx: Int, readingMode: ReadingMode): Bitmap {
        val ratio = getAspectRatio(pageIndex)
        val w = targetWidthPx.coerceIn(64, 4096)
        val h = (w / ratio).roundToInt().coerceIn(64, 4096)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)

        synchronized(lock) {
            renderer.openPage(pageIndex).use { page ->
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
        if (readingMode != ReadingMode.NORMAL) {
            applyReadingModeInPlace(bmp, readingMode)
        }
        return bmp
    }

    override fun close() {
        synchronized(lock) {
            runCatching { renderer.close() }
            runCatching { pfd.close() }
            if (renderableFile != originalFile) {
                runCatching { renderableFile.delete() }
            }
        }
    }

    companion object {
        fun open(context: Context, file: File, password: String? = null): PdfRenderSession {
            // Check encryption via PDFBox; if encrypted, unlock into a private cache file for PdfRenderer
            var renderTarget = file
            try {
                val doc = if (password.isNullOrEmpty()) PDDocument.load(file) else PDDocument.load(file, password)
                doc.use { pd ->
                    if (pd.isEncrypted) {
                        pd.isAllSecurityToBeRemoved = true
                        val unlocked = File(context.cacheDir, "unlocked_${System.nanoTime()}.pdf")
                        pd.save(unlocked)
                        renderTarget = unlocked
                    }
                }
            } catch (_: InvalidPasswordException) {
                throw PdfNeedPasswordException(wrongPassword = !password.isNullOrEmpty())
            }

            val pfd = ParcelFileDescriptor.open(renderTarget, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            return PdfRenderSession(file, renderTarget, password, pfd, renderer)
        }

        /**
         * Smart Dark Mode & Sepia Eye-Care filter matching Omer PDF Desktop:
         * - Smart Dark maps white paper to #1E1E1E charcoal and black ink to soft off-white,
         *   while preserving hue/chroma of colored headings and stamps!
         */
        fun applyReadingModeInPlace(bmp: Bitmap, mode: ReadingMode) {
            val w = bmp.width
            val h = bmp.height
            val row = IntArray(w)
            if (mode == ReadingMode.SMART_DARK) {
                val darkBg = 30
                val darkFg = 224
                val lut = IntArray(256) { y -> darkBg + (darkFg - darkBg) * (255 - y) / 255 }
                for (y in 0 until h) {
                    bmp.getPixels(row, 0, w, 0, y, w, 1)
                    for (x in 0 until w) {
                        val c = row[x]
                        val r = (c shr 16) and 0xFF
                        val g = (c shr 8) and 0xFF
                        val b = c and 0xFF
                        val lum = (r * 77 + g * 150 + b * 29) shr 8
                        val nl = lut[lum]
                        val nr = (nl + (((r - lum) * 3) shr 2)).coerceIn(0, 255)
                        val ng = (nl + (((g - lum) * 3) shr 2)).coerceIn(0, 255)
                        val nb = (nl + (((b - lum) * 3) shr 2)).coerceIn(0, 255)
                        row[x] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
                    }
                    bmp.setPixels(row, 0, w, 0, y, w, 1)
                }
            } else if (mode == ReadingMode.SEPIA) {
                for (y in 0 until h) {
                    bmp.getPixels(row, 0, w, 0, y, w, 1)
                    for (x in 0 until w) {
                        val c = row[x]
                        val r = 46 + (((c shr 16) and 0xFF) * (248 - 46)) / 255
                        val g = 35 + (((c shr 8) and 0xFF) * (238 - 35)) / 255
                        val b = 22 + ((c and 0xFF) * (214 - 22)) / 255
                        row[x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    bmp.setPixels(row, 0, w, 0, y, w, 1)
                }
            }
        }
    }
}

object PdfEngine {

    /**
     * Writes a file SAFELY: [writer] writes into a temp file in the same folder, and only when it
     * finished successfully the temp file replaces [dest]. A crash, cancel or out-of-memory in the
     * middle can therefore never leave a half-written / corrupted PDF (old code wrote straight
     * into the destination, even over the original document being edited).
     */
    fun writeAtomically(dest: File, writer: (File) -> Unit) {
        val dir = dest.absoluteFile.parentFile ?: throw java.io.IOException("Invalid destination")
        if (!dir.exists()) dir.mkdirs()
        val tmp = File(dir, ".${dest.name}.${System.nanoTime()}.tmp")
        try {
            writer(tmp)
            if (!tmp.exists() || tmp.length() == 0L) throw java.io.IOException("Empty output for ${dest.name}")
            if (dest.exists() && !dest.delete()) {
                // Could not delete (rare): overwrite contents instead
                tmp.copyTo(dest, overwrite = true)
            } else if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
            }
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    /** Large documents use a temp file on disk instead of RAM (prevents OutOfMemory on 20+ page scans). */
    private fun newDocument(): PDDocument = PDDocument(MemoryUsageSetting.setupMixed(48L * 1024 * 1024))

    private fun openPd(file: File, password: String?): PDDocument =
        if (password.isNullOrEmpty()) PDDocument.load(file) else PDDocument.load(file, password)

    // -------------------- Text Extraction, Outline & Search --------------------

    fun extractPageText(file: File, password: String?, pageIndex: Int): String {
        openPd(file, password).use { doc ->
            val stripper = PDFTextStripper().apply {
                startPage = pageIndex + 1
                endPage = pageIndex + 1
                sortByPosition = true
            }
            return stripper.getText(doc).trim()
        }
    }

    fun searchDocument(file: File, password: String?, query: String): List<SearchHit> {
        val foldedQuery = foldArabicAndCase(query)
        if (foldedQuery.isBlank()) return emptyList()
        val hits = mutableListOf<SearchHit>()
        openPd(file, password).use { doc ->
            val stripper = PDFTextStripper().apply { sortByPosition = true }
            for (p in 1..doc.numberOfPages) {
                stripper.startPage = p
                stripper.endPage = p
                val raw = stripper.getText(doc)
                val folded = foldArabicAndCase(raw)
                var idx = folded.indexOf(foldedQuery)
                while (idx >= 0) {
                    val start = (idx - 28).coerceAtLeast(0)
                    val end = (idx + foldedQuery.length + 36).coerceAtMost(folded.length)
                    val snippet = folded.substring(start, end).replace('\n', ' ').trim()
                    hits.add(SearchHit(pageIndex = p - 1, snippet = snippet))
                    idx = folded.indexOf(foldedQuery, idx + foldedQuery.length.coerceAtLeast(1))
                }
            }
        }
        return hits
    }

    private fun foldArabicAndCase(s: String): String {
        val nfkc = Normalizer.normalize(s, Normalizer.Form.NFKC)
        val sb = StringBuilder(nfkc.length)
        for (ch in nfkc) {
            // Strip Arabic tashkeel / tatweel so Arabic search matches with or without harakat
            if (ch in '\u064B'..'\u065F' || ch == '\u0670' || ch == '\u0640') continue
            sb.append(ch.lowercaseChar())
        }
        return sb.toString()
    }

    fun readOutline(file: File, password: String?): List<OutlineEntry> {
        val list = mutableListOf<OutlineEntry>()
        openPd(file, password).use { doc ->
            val outline = doc.documentCatalog?.documentOutline ?: return emptyList()
            walkOutline(doc, outline, 0, list)
        }
        return list
    }

    private fun walkOutline(doc: PDDocument, node: PDOutlineNode, level: Int, out: MutableList<OutlineEntry>) {
        if (level > 10) return
        var cur = node.firstChild
        while (cur != null) {
            val destPage = runCatching {
                val page = cur.findDestinationPage(doc)
                if (page != null) doc.pages.indexOf(page) else {
                    (cur.destination as? PDPageDestination)?.retrievePageNumber() ?: -1
                }
            }.getOrDefault(-1)
            if (cur.title.isNotBlank()) {
                out.add(OutlineEntry(cur.title.trim(), destPage, level))
            }
            walkOutline(doc, cur, level + 1, out)
            cur = cur.nextSibling
        }
    }

    // -------------------- Save Annotations & Signatures (Rotation-Aware!) --------------------

    fun saveAnnotationsIntoPdf(
        sourceFile: File,
        password: String?,
        annotations: List<PageAnnotation>,
        destFile: File
    ) {
        if (annotations.isEmpty()) {
            if (sourceFile.absolutePath != destFile.absolutePath) sourceFile.copyTo(destFile, overwrite = true)
            return
        }
        var pending: File? = null
        openPd(sourceFile, password).use { doc ->
            if (doc.isEncrypted) doc.isAllSecurityToBeRemoved = true
            val grouped = annotations.groupBy { it.pageIndex }
            for ((pageIdx, pageAnnots) in grouped) {
                if (pageIdx !in 0 until doc.numberOfPages) continue
                val page = doc.getPage(pageIdx)
                writeAnnotationsOnPage(doc, page, pageAnnots)
            }
            reapplyPasswordIfNeeded(doc, password)
            // Save to a temp file first; the source is still open/being read by PDFBox here.
            val tmp = File(destFile.absoluteFile.parentFile, ".${destFile.name}.${System.nanoTime()}.annot.tmp")
            try {
                doc.save(tmp)
                pending = tmp
            } catch (t: Throwable) {
                tmp.delete()
                throw t
            }
        }
        // Source document is CLOSED now -> safe to replace the file
        val tmp = pending ?: return
        writeAtomically(destFile) { out -> if (!tmp.renameTo(out)) tmp.copyTo(out, overwrite = true) }
        tmp.delete()
    }

    private fun writeAnnotationsOnPage(doc: PDDocument, page: PDPage, annots: List<PageAnnotation>) {
        val box = page.cropBox ?: page.mediaBox
        val rot = ((page.rotation % 360) + 360) % 360
        val dispW = if (rot == 90 || rot == 270) box.height else box.width
        val dispH = if (rot == 90 || rot == 270) box.width else box.height

        // Map normalized display coordinates (u,v in 0..1, top-left origin) -> PDF user space (x,y)
        fun toPdfPoint(u: Float, v: Float): Pair<Float, Float> {
            val dx = u * dispW
            val dy = v * dispH
            return when (rot) {
                90 -> (box.lowerLeftX + dy) to (box.lowerLeftY + dx)
                180 -> (box.upperRightX - dx) to (box.lowerLeftY + dy)
                270 -> (box.upperRightX - dy) to (box.upperRightY - dx)
                else -> (box.lowerLeftX + dx) to (box.upperRightY - dy)
            }
        }

        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            for (a in annots) {
                val r = ((a.colorArgb shr 16) and 0xFF) / 255f
                val g = ((a.colorArgb shr 8) and 0xFF) / 255f
                val b = (a.colorArgb and 0xFF) / 255f

                when (a.kind) {
                    PdfAnnotKind.PEN, PdfAnnotKind.HIGHLIGHT -> {
                        if (a.points.size < 2) continue
                        cs.saveGraphicsState()
                        if (a.kind == PdfAnnotKind.HIGHLIGHT) {
                            val gs = PDExtendedGraphicsState().apply {
                                strokingAlphaConstant = 0.38f
                                blendMode = BlendMode.MULTIPLY
                            }
                            cs.setGraphicsStateParameters(gs)
                            cs.setLineWidth(max(10f, dispW * 0.028f))
                        } else {
                            cs.setLineWidth(max(1.2f, a.strokeWidthNorm * dispW))
                        }
                        cs.setStrokingColor(r, g, b)
                        cs.setLineCapStyle(1)
                        cs.setLineJoinStyle(1)
                        val (x0, y0) = toPdfPoint(a.points[0].x, a.points[0].y)
                        cs.moveTo(x0, y0)
                        for (i in 1 until a.points.size) {
                            val (xi, yi) = toPdfPoint(a.points[i].x, a.points[i].y)
                            cs.lineTo(xi, yi)
                        }
                        cs.stroke()
                        cs.restoreGraphicsState()
                    }

                    PdfAnnotKind.RECT -> {
                        cs.saveGraphicsState()
                        cs.setStrokingColor(r, g, b)
                        cs.setLineWidth(max(1.5f, a.strokeWidthNorm * dispW))
                        val u1 = min(a.start.x, a.end.x)
                        val v1 = min(a.start.y, a.end.y)
                        val u2 = max(a.start.x, a.end.x)
                        val v2 = max(a.start.y, a.end.y)
                        val (p1x, p1y) = toPdfPoint(u1, v1)
                        val (p2x, p2y) = toPdfPoint(u2, v1)
                        val (p3x, p3y) = toPdfPoint(u2, v2)
                        val (p4x, p4y) = toPdfPoint(u1, v2)
                        cs.moveTo(p1x, p1y)
                        cs.lineTo(p2x, p2y)
                        cs.lineTo(p3x, p3y)
                        cs.lineTo(p4x, p4y)
                        cs.closePath()
                        cs.stroke()
                        cs.restoreGraphicsState()
                    }

                    PdfAnnotKind.ARROW -> {
                        cs.saveGraphicsState()
                        cs.setStrokingColor(r, g, b)
                        cs.setNonStrokingColor(r, g, b)
                        val lw = max(1.8f, a.strokeWidthNorm * dispW)
                        cs.setLineWidth(lw)
                        val (sx, sy) = toPdfPoint(a.start.x, a.start.y)
                        val (ex, ey) = toPdfPoint(a.end.x, a.end.y)
                        cs.moveTo(sx, sy)
                        cs.lineTo(ex, ey)
                        cs.stroke()
                        val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                        val head = max(10f, lw * 4.5f)
                        val a1 = angle + Math.PI * 0.82
                        val a2 = angle - Math.PI * 0.82
                        cs.moveTo(ex, ey)
                        cs.lineTo((ex + head * cos(a1)).toFloat(), (ey + head * sin(a1)).toFloat())
                        cs.lineTo((ex + head * cos(a2)).toFloat(), (ey + head * sin(a2)).toFloat())
                        cs.closePath()
                        cs.fill()
                        cs.restoreGraphicsState()
                    }

                    PdfAnnotKind.TEXT -> {
                        if (a.text.isBlank()) continue
                        val u1 = min(a.start.x, a.end.x)
                        val v1 = min(a.start.y, a.end.y)
                        val wPt = (kotlin.math.abs(a.end.x - a.start.x) * dispW).coerceAtLeast(140f)
                        val textBmp = renderRichTextBitmap(a.text, a.colorArgb, wPt)
                        val hPt = wPt * textBmp.height.toFloat() / textBmp.width.toFloat()
                        drawUprightBitmapOnRotatedPage(doc, cs, textBmp, u1, v1, wPt / dispW, hPt / dispH, box, rot, dispW, dispH)
                        textBmp.recycle()
                    }

                    PdfAnnotKind.SIGNATURE -> {
                        val sigFile = a.signaturePngPath?.let { File(it) }
                        if (sigFile != null && sigFile.exists()) {
                            val sigBmp = BitmapFactory.decodeFile(sigFile.absolutePath) ?: continue
                            val u1 = min(a.start.x, a.end.x)
                            val v1 = min(a.start.y, a.end.y)
                            val wNorm = kotlin.math.abs(a.end.x - a.start.x).coerceAtLeast(0.18f)
                            val hNorm = (wNorm * dispW * sigBmp.height.toFloat() / sigBmp.width.toFloat().coerceAtLeast(1f)) / dispH
                            drawUprightBitmapOnRotatedPage(doc, cs, sigBmp, u1, v1, wNorm, hNorm, box, rot, dispW, dispH)
                            sigBmp.recycle()
                        }
                    }

                    PdfAnnotKind.NOTE -> {
                        val (nx, ny) = toPdfPoint(a.start.x, a.start.y)
                        val note = PDAnnotationText().apply {
                            contents = a.text
                            titlePopup = "Omer PDF"
                            rectangle = PDRectangle(nx - 10f, ny - 10f, 22f, 22f)
                            isPrinted = true
                        }
                        page.annotations.add(note)
                    }
                }
            }
        }
    }

    /**
     * Draws an image/text-bitmap upright relative to the viewer's screen orientation,
     * properly counter-rotating when page.rotation is 90, 180, or 270!
     */
    private fun drawUprightBitmapOnRotatedPage(
        doc: PDDocument,
        cs: PDPageContentStream,
        bmp: Bitmap,
        u: Float,
        v: Float,
        wNorm: Float,
        hNorm: Float,
        box: PDRectangle,
        rot: Int,
        dispW: Float,
        dispH: Float
    ) {
        val finalBmp = if (rot != 0) {
            val m = Matrix().apply { postRotate(rot.toFloat()) }
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        } else bmp

        val pdImg = LosslessFactory.createFromImage(doc, finalBmp)
        if (finalBmp !== bmp) finalBmp.recycle()

        val wDisp = wNorm * dispW
        val hDisp = hNorm * dispH
        val dx = u * dispW
        val dy = v * dispH

        val (x, y, pw, ph) = when (rot) {
            90 -> floatArrayOf(box.lowerLeftX + dy, box.lowerLeftY + dx, hDisp, wDisp)
            180 -> floatArrayOf(box.upperRightX - dx - wDisp, box.lowerLeftY + dy, wDisp, hDisp)
            270 -> floatArrayOf(box.upperRightX - dy - hDisp, box.upperRightY - dx - wDisp, hDisp, wDisp)
            else -> floatArrayOf(box.lowerLeftX + dx, box.upperRightY - dy - hDisp, wDisp, hDisp)
        }
        cs.drawImage(pdImg, x, y, pw, ph)
    }

    /**
     * Renders Arabic & English text using Android's HarfBuzz-powered StaticLayout at 4x DPI
     * to a crisp transparent ARGB_8888 Bitmap.
     */
    private fun renderRichTextBitmap(text: String, colorArgb: Int, widthPt: Float): Bitmap {
        val scale = 4f
        val widthPx = (widthPt * scale).roundToInt().coerceAtLeast(120)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = colorArgb or (0xFF shl 24)
            textSize = 15f * scale
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val isRtl = text.any { it.code in 0x0590..0x08FF || it.code in 0xFB50..0xFEFF }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx - 16)
            .setAlignment(if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(true)
            .build()
        val heightPx = (layout.height + 16).coerceAtLeast(48)
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.translate(8f, 8f)
        layout.draw(canvas)
        return bmp
    }

    // -------------------- Offline PDF Toolkit (7 Tools) --------------------

    /**
     * Converts Scanned Pages or Gallery Images into a single PDF.
     * Supports LOSSLESS_PNG_100 (LosslessFactory — zero compression loss!) and ULTRA_JPEG_100!
     */
    fun createPdfFromBitmaps(
        bitmapsProvider: List<() -> Bitmap>,
        fitToImage: Boolean,
        marginPt: Float,
        quality: ScanImageQuality,
        destFile: File,
        onProgress: (Float) -> Unit = {}
    ) {
        writeAtomically(destFile) { tmpOut -> newDocument().use { doc ->
            bitmapsProvider.forEachIndexed { index, provider ->
                val bmp = provider()
                try {
                    val imgWPt = bmp.width * 72f / 300f // 300 DPI print scale for Fit-to-Image
                    val imgHPt = bmp.height * 72f / 300f

                    val (pageW, pageH) = if (fitToImage) {
                        (imgWPt + 2 * marginPt) to (imgHPt + 2 * marginPt)
                    } else {
                        val a4W = PDRectangle.A4.width
                        val a4H = PDRectangle.A4.height
                        if (bmp.width > bmp.height) a4H to a4W else a4W to a4H
                    }

                    val page = PDPage(PDRectangle(pageW, pageH))
                    doc.addPage(page)

                    val pdImg = if (quality.isLosslessPng) {
                        LosslessFactory.createFromImage(doc, bmp)
                    } else {
                        JPEGFactory.createFromImage(doc, bmp, quality.jpegQuality / 100f)
                    }

                    val availW = (pageW - 2 * marginPt).coerceAtLeast(10f)
                    val availH = (pageH - 2 * marginPt).coerceAtLeast(10f)
                    val scale = min(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())
                    val drawW = bmp.width * scale
                    val drawH = bmp.height * scale
                    val drawX = marginPt + (availW - drawW) / 2f
                    val drawY = marginPt + (availH - drawH) / 2f

                    PDPageContentStream(doc, page).use { cs ->
                        cs.drawImage(pdImg, drawX, drawY, drawW, drawH)
                    }
                } finally {
                    bmp.recycle()
                }
                onProgress((index + 1).toFloat() / bitmapsProvider.size)
            }
            doc.save(tmpOut)
        } }
    }

    fun mergePdfs(inputs: List<Pair<File, String?>>, ranges: List<String>, destFile: File) {
        newDocument().use { outDoc ->
            val sourceDocs = mutableListOf<PDDocument>()
            try {
                inputs.forEachIndexed { idx, (file, pwd) ->
                    val src = openPd(file, pwd)
                    if (src.isEncrypted) src.isAllSecurityToBeRemoved = true
                    sourceDocs.add(src)
                    val pages = PageRangeParser.parse(ranges.getOrElse(idx) { "" }, src.numberOfPages)
                    val merger = PDFMergerUtility()
                    for (p in pages) {
                        outDoc.importPage(src.getPage(p))
                    }
                    merger.toString() // keep reference clear
                }
                writeAtomically(destFile) { outDoc.save(it) }
            } finally {
                sourceDocs.forEach { runCatching { it.close() } }
            }
        }
    }

    fun splitPdf(
        sourceFile: File,
        password: String?,
        rangeSpec: String,
        everyN: Int?,
        outDir: File,
        baseName: String
    ): List<File> {
        val created = mutableListOf<File>()
        openPd(sourceFile, password).use { src ->
            if (src.isEncrypted) src.isAllSecurityToBeRemoved = true
            val total = src.numberOfPages
            val groups: List<List<Int>> = if (everyN != null && everyN > 0) {
                (0 until total step everyN).map { start ->
                    (start until min(total, start + everyN)).toList()
                }
            } else {
                PageRangeParser.parseGroups(rangeSpec, total)
            }

            groups.forEachIndexed { idx, pages ->
                newDocument().use { part ->
                    for (p in pages) part.importPage(src.getPage(p))
                    val out = File(outDir, "$baseName-part${idx + 1}.pdf")
                    writeAtomically(out) { part.save(it) }
                    created.add(out)
                }
            }
        }
        return created
    }

    fun organizePages(
        sourceFile: File,
        password: String?,
        specs: List<OrganizeSpec>,
        destFile: File
    ) {
        require(specs.isNotEmpty()) { "PDF must keep at least 1 page" }
        openPd(sourceFile, password).use { src ->
            if (src.isEncrypted) src.isAllSecurityToBeRemoved = true
            newDocument().use { out ->
                for (spec in specs) {
                    val imported = out.importPage(src.getPage(spec.sourcePageIndex))
                    if (spec.rotationDeltaDeg % 360 != 0) {
                        imported.rotation = (((imported.rotation + spec.rotationDeltaDeg) % 360) + 360) % 360
                    }
                }
                reapplyPasswordIfNeeded(out, password)
                writeAtomically(destFile) { out.save(it) }
            }
        }
    }

    fun exportPdfPagesToGallery(
        context: Context,
        sourceFile: File,
        password: String?,
        rangeSpec: String,
        dpi: Int,
        quality: ScanImageQuality,
        onProgress: (Float) -> Unit = {}
    ): Int {
        PdfRenderSession.open(context, sourceFile, password).use { session ->
            val pages = PageRangeParser.parse(rangeSpec, session.pageCount)
            val baseName = sourceFile.nameWithoutExtension
            pages.forEachIndexed { idx, p ->
                // A4 width ~8.27 inches -> target pixel width = 8.27 * dpi
                val pxW = (8.27f * dpi).roundToInt().coerceIn(400, 4960)
                val bmp = session.renderPage(p, pxW, ReadingMode.NORMAL)
                try {
                    MediaStoreHelper.saveBitmapToGallery(
                        context = context,
                        bitmap = bmp,
                        baseName = "$baseName-p${p + 1}",
                        quality = quality,
                        subFolder = "OmerPDF Exports"
                    )
                } finally {
                    bmp.recycle()
                }
                onProgress((idx + 1).toFloat() / pages.size)
            }
            return pages.size
        }
    }

    fun compressPdf(
        sourceFile: File,
        password: String?,
        preset: PdfCompressPreset,
        destFile: File,
        onProgress: (Float) -> Unit = {}
    ): CompressStats {
        val beforeSize = sourceFile.length()
        var recompressed = 0

        openPd(sourceFile, password).use { doc ->
            if (doc.isEncrypted) doc.isAllSecurityToBeRemoved = true
            val seenNames = HashSet<String>()
            val totalPages = doc.numberOfPages.coerceAtLeast(1)

            doc.pages.forEachIndexed { pageIdx, page ->
                val resources = page.resources ?: return@forEachIndexed
                for (name: COSName in resources.xObjectNames) {
                    if (!resources.isImageXObject(name)) continue
                    val key = "${name.name}_${resources.getXObject(name)?.cosObject?.hashCode()}"
                    if (!seenNames.add(key)) continue

                    runCatching {
                        val imgObj = resources.getXObject(name) as? PDImageXObject ?: return@runCatching
                        // Skip tiny icons or images with alpha masks so transparency never breaks
                        if (imgObj.width * imgObj.height < 120 * 120) return@runCatching
                        if (imgObj.softMask != null || imgObj.mask != null) return@runCatching

                        val bmp = imgObj.image ?: return@runCatching
                        val maxSide = max(bmp.width, bmp.height)
                        val scaled = if (maxSide > preset.maxImageDim) {
                            val s = preset.maxImageDim.toFloat() / maxSide.toFloat()
                            Bitmap.createScaledBitmap(
                                bmp,
                                (bmp.width * s).roundToInt().coerceAtLeast(1),
                                (bmp.height * s).roundToInt().coerceAtLeast(1),
                                true
                            )
                        } else bmp

                        val newImg = JPEGFactory.createFromImage(doc, scaled, preset.jpegQuality)
                        if (scaled !== bmp) scaled.recycle()
                        bmp.recycle()
                        resources.put(name, newImg)
                        recompressed++
                    }
                }
                onProgress((pageIdx + 1).toFloat() / totalPages)
            }

            reapplyPasswordIfNeeded(doc, password)
            writeAtomically(destFile) { doc.save(it) }
        }

        if (destFile.length() >= beforeSize && sourceFile.absolutePath != destFile.absolutePath) {
            sourceFile.copyTo(destFile, overwrite = true)
        }
        return CompressStats(
            outputFile = destFile,
            beforeBytes = beforeSize,
            afterBytes = destFile.length(),
            imagesRecompressed = recompressed
        )
    }

    fun encryptPdf(sourceFile: File, currentPassword: String?, newPassword: String, destFile: File) {
        require(newPassword.isNotEmpty()) { "Password cannot be empty" }
        openPd(sourceFile, currentPassword).use { doc ->
            if (doc.isEncrypted) doc.isAllSecurityToBeRemoved = true
            val ap = AccessPermission()
            val policy = StandardProtectionPolicy(newPassword, newPassword, ap).apply {
                encryptionKeyLength = 256
                permissions = ap
            }
            doc.protect(policy)
            writeAtomically(destFile) { doc.save(it) }
        }
    }

    fun decryptPdf(sourceFile: File, currentPassword: String, destFile: File) {
        openPd(sourceFile, currentPassword).use { doc ->
            doc.isAllSecurityToBeRemoved = true
            writeAtomically(destFile) { doc.save(it) }
        }
    }

    private fun reapplyPasswordIfNeeded(doc: PDDocument, password: String?) {
        if (!password.isNullOrEmpty()) {
            val ap = AccessPermission()
            val policy = StandardProtectionPolicy(password, password, ap).apply {
                encryptionKeyLength = 256
            }
            doc.protect(policy)
        }
    }

    // -------------------- Native Android Print --------------------

    fun printPdf(context: Context, pdfFile: File, jobTitle: String) {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(jobTitle)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("No destination")
                    return
                }
                runCatching {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                }.onFailure { ex ->
                    callback?.onWriteFailed(ex.message)
                }
            }
        }
        pm.print(jobTitle, adapter, PrintAttributes.Builder().build())
    }
}
