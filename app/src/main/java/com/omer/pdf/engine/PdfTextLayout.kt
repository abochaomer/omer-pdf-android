package com.omer.pdf.engine

import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.File
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * One glyph on a page, with its box in page-normalized coordinates (0..1, origin top-left,
 * same frame the page bitmap is drawn in). Glyphs inside [PageTextLayout] are kept in
 * READING order, so a selection is simply an index range.
 */
data class PageGlyph(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val line: Int,
    /** True when this glyph reads right-to-left (Arabic letters, or neutrals inside an Arabic line). */
    val rtl: Boolean
) {
    val isSpace: Boolean get() = text.isBlank()
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

class PageTextLayout(
    val glyphs: List<PageGlyph>,
    private val pageWidthPt: Float,
    private val pageHeightPt: Float
) {
    val isEmpty: Boolean get() = glyphs.isEmpty()

    /** Glyph under (or closest to) a normalized point, or null when the page has no text. */
    fun nearestGlyph(x: Float, y: Float): Int? {
        if (glyphs.isEmpty()) return null
        var best = -1
        var bestScore = Float.MAX_VALUE
        for (i in glyphs.indices) {
            val g = glyphs[i]
            // distance in points from the point to the glyph box (0 when inside)
            val dx = when {
                x < g.left -> (g.left - x) * pageWidthPt
                x > g.right -> (x - g.right) * pageWidthPt
                else -> 0f
            }
            val dy = when {
                y < g.top -> (g.top - y) * pageHeightPt
                y > g.bottom -> (y - g.bottom) * pageHeightPt
                else -> 0f
            }
            // Vertical distance weighs more: prefer staying on the same line
            val score = dx + dy * 3f
            if (score < bestScore) {
                bestScore = score
                best = i
            }
        }
        return best.takeIf { it >= 0 }
    }

    /** Range (inclusive) of the word around [index]. */
    fun wordRange(index: Int): Pair<Int, Int> {
        if (glyphs.isEmpty()) return 0 to 0
        val i = index.coerceIn(0, glyphs.lastIndex)
        if (glyphs[i].isSpace) return i to i
        var a = i
        while (a > 0 && sameWord(a - 1, a)) a--
        var b = i
        while (b < glyphs.lastIndex && sameWord(b, b + 1)) b++
        return a to b
    }

    private fun sameWord(i: Int, j: Int): Boolean {
        val g1 = glyphs[i]
        val g2 = glyphs[j]
        if (g1.line != g2.line || g1.isSpace || g2.isSpace) return false
        if (isWordBreak(g1.text) || isWordBreak(g2.text)) return false
        return gapPt(g1, g2) <= heightPt(g1) * 0.22f
    }

    private fun isWordBreak(t: String): Boolean =
        t.length == 1 && t[0] in ".,;:!?()[]{}\"'«»،؛؟/\\|"

    private fun heightPt(g: PageGlyph) = (g.bottom - g.top) * pageHeightPt

    private fun gapPt(a: PageGlyph, b: PageGlyph): Float {
        val g = max(b.left - a.right, a.left - b.right)
        return g * pageWidthPt
    }

    /** Text of the inclusive glyph range, with spaces and line breaks restored, in logical order. */
    fun textOf(from: Int, to: Int): String {
        if (glyphs.isEmpty()) return ""
        val a = min(from, to).coerceIn(0, glyphs.lastIndex)
        val b = max(from, to).coerceIn(0, glyphs.lastIndex)
        val sb = StringBuilder()
        for (i in a..b) {
            val g = glyphs[i]
            if (i > a) {
                val prev = glyphs[i - 1]
                if (g.line != prev.line) {
                    // Trim a trailing space before the new line
                    while (sb.isNotEmpty() && sb.last() == ' ') sb.setLength(sb.length - 1)
                    sb.append('\n')
                } else if (!prev.isSpace && !g.isSpace && gapPt(prev, g) > heightPt(prev) * 0.22f) {
                    sb.append(' ')
                }
            }
            if (g.isSpace) {
                if (sb.isNotEmpty() && sb.last() != ' ' && sb.last() != '\n') sb.append(' ')
            } else {
                sb.append(g.text)
            }
        }
        // Arabic presentation forms (ﻻ ﺍ ﺏ ...) back to normal letters so the copied text is searchable
        return Normalizer.normalize(sb.toString(), Normalizer.Form.NFKC).trim()
    }

    companion object {
        private class Raw(
            val text: String,
            val x: Float,
            val baseline: Float,
            val w: Float,
            val h: Float
        )

        private fun isRtlChar(c: Char): Boolean {
            val code = c.code
            return code in 0x0590..0x08FF || code in 0xFB1D..0xFDFF || code in 0xFE70..0xFEFF
        }

        private fun isStrongLtr(t: String): Boolean =
            t.any { it.isLetterOrDigit() && !isRtlChar(it) }

        private fun isStrongRtl(t: String): Boolean = t.any { isRtlChar(it) }

        fun extract(doc: PDDocument, pageIndex: Int): PageTextLayout {
            val page = doc.getPage(pageIndex)
            val crop = page.cropBox
            val rot = ((page.rotation % 360) + 360) % 360
            val pw = (if (rot == 90 || rot == 270) crop.height else crop.width).coerceAtLeast(1f)
            val ph = (if (rot == 90 || rot == 270) crop.width else crop.height).coerceAtLeast(1f)

            val raw = ArrayList<Raw>(2048)
            val stripper = object : PDFTextStripper() {
                override fun processTextPosition(text: TextPosition) {
                    val u = text.unicode ?: return
                    if (u.isEmpty()) return
                    val fs = text.fontSizeInPt
                    var h = text.heightDir
                    h = if (fs > 1f) h.coerceIn(fs * 0.6f, fs * 1.3f) else if (h <= 0f) 8f else h
                    val w = text.widthDirAdj.coerceAtLeast(0f)
                    val x = text.x
                    val y = text.y
                    // Skip duplicated glyphs drawn twice for "fake bold"
                    val last = raw.lastOrNull()
                    if (last != null && last.text == u && abs(last.x - x) < max(w, 1f) * 0.3f && abs(last.baseline - y) < h * 0.2f) {
                        return
                    }
                    raw.add(Raw(u, x, y, w, h))
                }
            }
            stripper.sortByPosition = false
            stripper.startPage = pageIndex + 1
            stripper.endPage = pageIndex + 1
            stripper.getText(doc)

            if (raw.isEmpty()) return PageTextLayout(emptyList(), pw, ph)

            // ---- Group glyphs into lines by baseline ----
            val byY = raw.sortedBy { it.baseline }
            val lines = mutableListOf<MutableList<Raw>>()
            var lineBase = Float.NaN
            var lineH = 0f
            for (r in byY) {
                if (lines.isEmpty() || abs(r.baseline - lineBase) > min(lineH, r.h) * 0.5f) {
                    lines.add(mutableListOf(r))
                    lineBase = r.baseline
                    lineH = r.h
                } else {
                    lines.last().add(r)
                    lineH = max(lineH, r.h)
                }
            }

            // ---- Reading order inside each line ----
            val out = ArrayList<PageGlyph>(raw.size)
            lines.forEachIndexed { lineIdx, lineGlyphs ->
                val visual = lineGlyphs.sortedBy { it.x }
                val rtlCount = visual.count { isStrongRtl(it.text) }
                val ltrCount = visual.count { isStrongLtr(it.text) }
                val lineRtl = rtlCount > ltrCount

                val ordered: List<Raw> = if (!lineRtl) {
                    visual
                } else {
                    // Arabic line: read right->left, but keep numbers / English words left->right
                    val rev = visual.reversed()
                    val res = ArrayList<Raw>(rev.size)
                    var i = 0
                    while (i < rev.size) {
                        if (isStrongLtr(rev[i].text)) {
                            var j = i
                            // extend the LTR run over neutrals that sit between LTR chars (e.g. "12.5", "a-b")
                            while (j + 1 < rev.size && !isStrongRtl(rev[j + 1].text) &&
                                (isStrongLtr(rev[j + 1].text) || (j + 2 < rev.size && isStrongLtr(rev[j + 2].text) && !rev[j + 1].text.isBlank()))
                            ) j++
                            for (k in j downTo i) res.add(rev[k])
                            i = j + 1
                        } else {
                            res.add(rev[i])
                            i++
                        }
                    }
                    res
                }

                for (r in ordered) {
                    val glyphRtl = when {
                        isStrongRtl(r.text) -> true
                        isStrongLtr(r.text) -> false
                        else -> lineRtl
                    }
                    out.add(
                        PageGlyph(
                            text = r.text,
                            left = (r.x / pw).coerceIn(0f, 1f),
                            top = ((r.baseline - r.h) / ph).coerceIn(0f, 1f),
                            right = ((r.x + r.w) / pw).coerceIn(0f, 1f),
                            bottom = ((r.baseline + r.h * 0.25f) / ph).coerceIn(0f, 1f),
                            line = lineIdx,
                            rtl = glyphRtl
                        )
                    )
                }
            }
            return PageTextLayout(out, pw, ph)
        }

        fun extract(file: File, password: String?, pageIndex: Int): PageTextLayout {
            val doc = if (password.isNullOrEmpty()) PDDocument.load(file) else PDDocument.load(file, password)
            doc.use { return extract(it, pageIndex) }
        }
    }
}
