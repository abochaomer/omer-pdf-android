package com.omer.pdf.engine

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.omer.pdf.data.ScanImageQuality
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

object MediaStoreHelper {

    /**
     * Makes a name safe for Android file systems / MediaStore:
     * removes invisible bidi marks (\u200E/\u200F etc. that the Arabic default title contained),
     * reserved characters, and trims length.
     */
    fun sanitizeFileBaseName(raw: String, fallback: String = "OmerPDF"): String {
        val cleaned = raw
            .replace(Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]"), "")
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .trim('.')
            .take(120)
            .trim()
        return cleaned.ifBlank { fallback }
    }

    /**
     * Saves a bitmap to the public Gallery under Pictures/OmerPDF Scans at the exact requested quality.
     * If anything fails mid-way the half-written gallery entry is removed (no broken 0-byte images).
     */
    fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        baseName: String,
        quality: ScanImageQuality,
        subFolder: String = "OmerPDF Scans"
    ): Uri {
        val ext = if (quality.isLosslessPng) "png" else "jpg"
        val mime = if (quality.isLosslessPng) "image/png" else "image/jpeg"
        val format = if (quality.isLosslessPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        val fileName = "${sanitizeFileBaseName(baseName, "OmerScan")}.$ext"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$subFolder")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Could not create gallery entry")
            try {
                val ok = resolver.openOutputStream(uri, "w")?.use { out ->
                    bitmap.compress(format, quality.jpegQuality, out)
                } ?: throw IOException("Could not open gallery output stream")
                if (!ok) throw IOException("Image encoding failed")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return uri
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), subFolder)
            if (!dir.exists() && !dir.mkdirs()) throw IOException("Storage permission denied: ${dir.absolutePath}")
            val file = uniqueFile(dir, fileName)
            try {
                FileOutputStream(file).use { out ->
                    if (!bitmap.compress(format, quality.jpegQuality, out)) throw IOException("Image encoding failed")
                }
            } catch (t: Throwable) {
                file.delete()
                throw t
            }
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(mime), null)
            return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }

    /**
     * Copies a generated/saved PDF into public Downloads/OmerPDF so the user can find it in any file manager.
     * - If a copy with the same name that THIS app created already exists, it is OVERWRITTEN
     *   (old behaviour created "name (1).pdf", "name (2).pdf"... on every save/edit).
     * - Throws a readable exception on failure (old behaviour swallowed errors silently, so the
     *   user thought the file was saved while nothing appeared in Downloads).
     */
    fun exportPdfToDownloads(context: Context, sourcePdf: File, displayFileName: String): Uri {
        val base = sanitizeFileBaseName(displayFileName.removeSuffix(".pdf").removeSuffix(".PDF"), "OmerPDF")
        val cleanName = "$base.pdf"
        if (!sourcePdf.exists() || sourcePdf.length() == 0L) throw IOException("PDF file is empty: ${sourcePdf.name}")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val relPath = "${Environment.DIRECTORY_DOWNLOADS}/OmerPDF/"
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI

            // 1) Overwrite our own previous copy if present
            val existing = runCatching {
                resolver.query(
                    collection,
                    arrayOf(MediaStore.Downloads._ID),
                    "${MediaStore.Downloads.DISPLAY_NAME}=? AND ${MediaStore.Downloads.RELATIVE_PATH}=?",
                    arrayOf(cleanName, relPath),
                    null
                )?.use { c -> if (c.moveToFirst()) ContentUris.withAppendedId(collection, c.getLong(0)) else null }
            }.getOrNull()

            if (existing != null) {
                val overwritten = runCatching {
                    resolver.openOutputStream(existing, "wt")?.use { out ->
                        FileInputStream(sourcePdf).use { input -> input.copyTo(out) }
                    } ?: throw IOException("open failed")
                }.isSuccess
                if (overwritten) return existing
                // Not ours anymore (e.g. app reinstalled) -> fall through and create a new entry
            }

            // 2) Create a new entry
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, cleanName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, relPath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values)
                ?: throw IOException("Could not create file in Downloads/OmerPDF")
            try {
                resolver.openOutputStream(uri, "w")?.use { out ->
                    FileInputStream(sourcePdf).use { input -> input.copyTo(out) }
                } ?: throw IOException("Could not write to Downloads/OmerPDF")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return uri
            } catch (t: Throwable) {
                // Remove the half-written pending entry so it does not block the name next time
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "OmerPDF")
            if (!dir.exists() && !dir.mkdirs()) throw IOException("Storage permission denied: ${dir.absolutePath}")
            val dest = File(dir, cleanName)
            sourcePdf.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf("application/pdf"), null)
            return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dest)
        }
    }

    /** Non-throwing variant: returns true if the public copy succeeded. */
    fun tryExportPdfToDownloads(context: Context, sourcePdf: File, displayFileName: String): Boolean =
        runCatching { exportPdfToDownloads(context, sourcePdf, displayFileName) }.isSuccess

    private fun uniqueFile(dir: File, fileName: String): File {
        var f = File(dir, fileName)
        if (!f.exists()) return f
        val base = fileName.substringBeforeLast('.')
        val ext = fileName.substringAfterLast('.', "")
        var i = 1
        while (f.exists()) {
            f = File(dir, if (ext.isEmpty()) "$base ($i)" else "$base ($i).$ext")
            i++
        }
        return f
    }

    /**
     * Imports an external content:// or file:// PDF URI into Omer PDF's fast local storage.
     */
    fun importPdfUriToLocal(context: Context, uri: Uri, destDir: File): Pair<File, String> {
        var displayName = "document-${System.currentTimeMillis()}.pdf"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                val name = cursor.getString(idx)
                if (!name.isNullOrBlank()) displayName = name
            }
        }
        if (!displayName.endsWith(".pdf", true)) displayName += ".pdf"
        val safeName = sanitizeFileBaseName(displayName.removeSuffix(".pdf").removeSuffix(".PDF"), "document") + ".pdf"
        val tmp = File(destDir, ".import_${System.nanoTime()}.tmp")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmp).use { out -> input.copyTo(out) }
            } ?: error("Unable to open PDF stream")
            var destFile = File(destDir, safeName)
            // Same name already imported? If identical size assume same file and reuse it, otherwise keep both.
            if (destFile.exists() && destFile.length() != tmp.length()) destFile = uniqueFile(destDir, safeName)
            if (destFile.exists()) destFile.delete()
            if (!tmp.renameTo(destFile)) {
                tmp.copyTo(destFile, overwrite = true)
            }
            return destFile to displayName
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String = "application/pdf") {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, file.name))
    }

    fun formatSize(bytes: Long): String {
        return when {
            bytes >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024 -> "${bytes / 1024} KB"
            else -> "$bytes B"
        }
    }
}
