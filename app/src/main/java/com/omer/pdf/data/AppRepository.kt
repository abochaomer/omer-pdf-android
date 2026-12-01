package com.omer.pdf.data

import android.content.Context
import com.omer.pdf.engine.NormalizedPoint
import com.omer.pdf.engine.ScanFilterMode
import com.omer.pdf.engine.ScannedPageModel
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class AppLanguage { ARABIC, ENGLISH }
enum class AppThemeMode { DARK, LIGHT }
enum class ReadingMode { NORMAL, SMART_DARK, SEPIA }
enum class PageLayoutMode { CONTINUOUS, SINGLE_PAGE }

/**
 * Image saving quality presets for Camera Document Scanner & PDF-to-Images.
 * LOSSLESS_PNG_100 saves full sensor resolution as lossless PNG (0% quality loss).
 * ULTRA_JPEG_100 saves full sensor resolution at JPEG quality = 100.
 */
enum class ScanImageQuality(val jpegQuality: Int, val maxDimensionPx: Int, val isLosslessPng: Boolean) {
    LOSSLESS_PNG_100(100, Int.MAX_VALUE, true),
    ULTRA_JPEG_100(100, Int.MAX_VALUE, false),
    HIGH_JPEG_95(95, 4200, false),
    BALANCED_JPEG_85(85, 2800, false)
}

data class RecentPdfItem(
    val path: String,
    val name: String,
    val pageCount: Int,
    val lastPage: Int,
    val lastOpenedMillis: Long,
    val pinned: Boolean = false,
    val sizeBytes: Long = 0L,
    val isScannedDoc: Boolean = false
) {
    val progress: Float
        get() = if (pageCount <= 1) 1f else (lastPage.toFloat() / (pageCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
}

data class UserBookmark(
    val id: String,
    val filePath: String,
    val pageIndex: Int,
    val title: String,
    val createdMillis: Long
)

data class SavedSignatureItem(
    val id: String,
    val pngPath: String,
    val createdMillis: Long
)

class AppRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("omer_pdf_prefs", Context.MODE_PRIVATE)
    private val rootDir = File(context.filesDir, "omer_store").apply { mkdirs() }
    val workingPdfsDir = File(context.filesDir, "pdfs").apply { mkdirs() }
    val scansCacheDir = File(context.filesDir, "scans").apply { mkdirs() }
    val thumbsDir = File(rootDir, "thumbs").apply { mkdirs() }
    val signaturesDir = File(rootDir, "signatures").apply { mkdirs() }

    private val recentFile = File(rootDir, "recent.json")
    private val bookmarksFile = File(rootDir, "bookmarks.json")
    private val signaturesFile = File(rootDir, "signatures.json")
    private val scanProjectsFile = File(rootDir, "scan_projects.json")

    var language: AppLanguage
        get() = runCatching {
            AppLanguage.valueOf(prefs.getString("language", AppLanguage.ARABIC.name) ?: AppLanguage.ARABIC.name)
        }.getOrDefault(AppLanguage.ARABIC)
        set(value) = prefs.edit().putString("language", value.name).apply()

    var themeMode: AppThemeMode
        get() = runCatching {
            AppThemeMode.valueOf(prefs.getString("theme", AppThemeMode.DARK.name) ?: AppThemeMode.DARK.name)
        }.getOrDefault(AppThemeMode.DARK)
        set(value) = prefs.edit().putString("theme", value.name).apply()

    var defaultReadingMode: ReadingMode
        get() = runCatching {
            ReadingMode.valueOf(prefs.getString("reading_mode", ReadingMode.NORMAL.name) ?: ReadingMode.NORMAL.name)
        }.getOrDefault(ReadingMode.NORMAL)
        set(value) = prefs.edit().putString("reading_mode", value.name).apply()

    var defaultScanQuality: ScanImageQuality
        get() = runCatching {
            ScanImageQuality.valueOf(
                prefs.getString("scan_quality", ScanImageQuality.LOSSLESS_PNG_100.name)
                    ?: ScanImageQuality.LOSSLESS_PNG_100.name
            )
        }.getOrDefault(ScanImageQuality.LOSSLESS_PNG_100)
        set(value) = prefs.edit().putString("scan_quality", value.name).apply()

    var rememberLastPosition: Boolean
        get() = prefs.getBoolean("remember_pos", true)
        set(value) = prefs.edit().putBoolean("remember_pos", value).apply()

    /** JSON lists are written to a temp file then renamed, so a crash mid-write can't wipe the recent list / scan projects. */
    @Synchronized
    private fun writeTextAtomic(target: File, text: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(target)) {
            target.writeText(text)
            tmp.delete()
        }
    }

    // -------------------- Recent Files --------------------

    fun loadRecent(): List<RecentPdfItem> {
        if (!recentFile.exists()) return emptyList()
        val scanMap = loadAllScanProjects()
        return runCatching {
            val arr = JSONArray(recentFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val path = o.optString("path")
                    if (path.isNotBlank() && File(path).exists()) {
                        add(
                            RecentPdfItem(
                                path = path,
                                name = o.optString("name", File(path).name),
                                pageCount = o.optInt("pageCount", 1),
                                lastPage = o.optInt("lastPage", 0),
                                lastOpenedMillis = o.optLong("lastOpened", 0L),
                                pinned = o.optBoolean("pinned", false),
                                sizeBytes = File(path).length(),
                                isScannedDoc = scanMap.containsKey(path)
                            )
                        )
                    }
                }
            }.sortedWith(compareByDescending<RecentPdfItem> { it.pinned }.thenByDescending { it.lastOpenedMillis })
        }.getOrDefault(emptyList())
    }

    fun upsertRecent(path: String, name: String, pageCount: Int, lastPage: Int) {
        val current = loadRecent().toMutableList()
        val existingIdx = current.indexOfFirst { it.path == path }
        val pinned = if (existingIdx >= 0) current[existingIdx].pinned else false
        if (existingIdx >= 0) current.removeAt(existingIdx)
        current.add(
            0,
            RecentPdfItem(
                path = path,
                name = name,
                pageCount = pageCount,
                lastPage = lastPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
                lastOpenedMillis = System.currentTimeMillis(),
                pinned = pinned,
                sizeBytes = File(path).length(),
                isScannedDoc = loadScanProject(path) != null
            )
        )
        saveRecent(current.take(60))
    }

    fun renamePdfFile(oldPath: String, newBaseName: String): File? {
        val src = File(oldPath)
        if (!src.exists()) return null
        val safeBase = newBaseName.trim()
            .removeSuffix(".pdf")
            .removeSuffix(".PDF")
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .ifBlank { src.nameWithoutExtension }
        var dst = File(src.parentFile, "$safeBase.pdf")
        if (dst.absolutePath == src.absolutePath) return src
        // Never overwrite ANOTHER document that already has this name
        var n = 1
        while (dst.exists()) {
            dst = File(src.parentFile, "$safeBase ($n).pdf")
            n++
        }
        if (!src.renameTo(dst)) {
            src.copyTo(dst, overwrite = true)
            src.delete()
        }

        // Update recent list
        val updatedRecent = loadRecent().map {
            if (it.path == oldPath) it.copy(path = dst.absolutePath, name = dst.name) else it
        }
        saveRecent(updatedRecent)

        // Update bookmarks
        val updatedBm = loadAllBookmarks().map {
            if (it.filePath == oldPath) it.copy(filePath = dst.absolutePath) else it
        }
        saveAllBookmarks(updatedBm)

        // Update scan project link if present
        val projects = loadAllScanProjects().toMutableMap()
        projects.remove(oldPath)?.let { pages ->
            projects[dst.absolutePath] = pages
            saveAllScanProjects(projects)
        }

        // Move cached thumbnail if present
        val oldThumb = getThumbnailFile(oldPath)
        if (oldThumb.exists()) {
            oldThumb.copyTo(getThumbnailFile(dst.absolutePath), overwrite = true)
            oldThumb.delete()
        }
        return dst
    }

    fun deletePdfCompletely(path: String) {
        removeRecent(path)
        getThumbnailFile(path).delete()
        val projects = loadAllScanProjects().toMutableMap()
        projects.remove(path)?.forEach { page ->
            runCatching { File(page.rawFilePath).delete() }
        }
        saveAllScanProjects(projects)
        runCatching { File(path).delete() }
    }

    fun getThumbnailFile(pdfPath: String): File {
        val hash = pdfPath.hashCode().toUInt().toString(16)
        return File(thumbsDir, "thumb_$hash.jpg")
    }

    fun togglePin(path: String) {
        val updated = loadRecent().map {
            if (it.path == path) it.copy(pinned = !it.pinned) else it
        }
        saveRecent(updated)
    }

    fun removeRecent(path: String) {
        saveRecent(loadRecent().filterNot { it.path == path })
    }

    fun clearUnpinnedRecent() {
        saveRecent(loadRecent().filter { it.pinned })
    }

    private fun saveRecent(items: List<RecentPdfItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("path", item.path)
                    put("name", item.name)
                    put("pageCount", item.pageCount)
                    put("lastPage", item.lastPage)
                    put("lastOpened", item.lastOpenedMillis)
                    put("pinned", item.pinned)
                }
            )
        }
        writeTextAtomic(recentFile, arr.toString())
    }

    // -------------------- Scan Projects ("Modify Scan" Persistence!) --------------------

    fun saveScanProject(pdfPath: String, pages: List<ScannedPageModel>) {
        val all = loadAllScanProjects().toMutableMap()
        all[pdfPath] = pages
        saveAllScanProjects(all)
    }

    fun loadScanProject(pdfPath: String): List<ScannedPageModel>? {
        val pages = loadAllScanProjects()[pdfPath] ?: return null
        val valid = pages.filter { File(it.rawFilePath).exists() }
        return valid.ifEmpty { null }
    }

    private fun loadAllScanProjects(): Map<String, List<ScannedPageModel>> {
        if (!scanProjectsFile.exists()) return emptyMap()
        return runCatching {
            val root = JSONObject(scanProjectsFile.readText())
            val map = LinkedHashMap<String, List<ScannedPageModel>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val pdfPath = keys.next()
                val arr = root.optJSONArray(pdfPath) ?: continue
                val list = ArrayList<ScannedPageModel>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val rawPath = o.optString("rawFilePath")
                    if (rawPath.isBlank() || !File(rawPath).exists()) continue
                    val filter = runCatching {
                        ScanFilterMode.valueOf(o.optString("filter", ScanFilterMode.VIVID_COLOR.name))
                    }.getOrDefault(ScanFilterMode.VIVID_COLOR)
                    val cornersArr = o.optJSONArray("corners")
                    val corners = if (cornersArr != null && cornersArr.length() == 4) {
                        List(4) { k ->
                            val co = cornersArr.getJSONObject(k)
                            NormalizedPoint(co.optDouble("x").toFloat(), co.optDouble("y").toFloat())
                        }
                    } else null

                    list.add(
                        ScannedPageModel(
                            id = o.optString("id"),
                            rawFilePath = rawPath,
                            widthPx = o.optInt("widthPx", 1000),
                            heightPx = o.optInt("heightPx", 1400),
                            filter = filter,
                            rotationDeg = o.optInt("rotationDeg", 0),
                            corners = corners
                        )
                    )
                }
                if (list.isNotEmpty()) map[pdfPath] = list
            }
            map
        }.getOrDefault(emptyMap())
    }

    private fun saveAllScanProjects(map: Map<String, List<ScannedPageModel>>) {
        val root = JSONObject()
        for ((pdfPath, pages) in map) {
            val arr = JSONArray()
            for (p in pages) {
                val o = JSONObject().apply {
                    put("id", p.id)
                    put("rawFilePath", p.rawFilePath)
                    put("widthPx", p.widthPx)
                    put("heightPx", p.heightPx)
                    put("filter", p.filter.name)
                    put("rotationDeg", p.rotationDeg)
                    if (p.corners != null && p.corners.size == 4) {
                        val ca = JSONArray()
                        p.corners.forEach { pt ->
                            ca.put(JSONObject().apply {
                                put("x", pt.x.toDouble())
                                put("y", pt.y.toDouble())
                            })
                        }
                        put("corners", ca)
                    }
                }
                arr.put(o)
            }
            root.put(pdfPath, arr)
        }
        writeTextAtomic(scanProjectsFile, root.toString())
    }

    // -------------------- User Bookmarks --------------------

    fun getBookmarks(filePath: String): List<UserBookmark> {
        return loadAllBookmarks().filter { it.filePath == filePath }.sortedBy { it.pageIndex }
    }

    fun addBookmark(filePath: String, pageIndex: Int, title: String) {
        val all = loadAllBookmarks().toMutableList()
        all.removeAll { it.filePath == filePath && it.pageIndex == pageIndex }
        all.add(
            UserBookmark(
                id = java.util.UUID.randomUUID().toString(),
                filePath = filePath,
                pageIndex = pageIndex,
                title = title,
                createdMillis = System.currentTimeMillis()
            )
        )
        saveAllBookmarks(all)
    }

    fun removeBookmark(id: String) {
        saveAllBookmarks(loadAllBookmarks().filterNot { it.id == id })
    }

    private fun loadAllBookmarks(): List<UserBookmark> {
        if (!bookmarksFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(bookmarksFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        UserBookmark(
                            id = o.optString("id"),
                            filePath = o.optString("filePath"),
                            pageIndex = o.optInt("pageIndex"),
                            title = o.optString("title"),
                            createdMillis = o.optLong("createdMillis")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveAllBookmarks(items: List<UserBookmark>) {
        val arr = JSONArray()
        items.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("filePath", b.filePath)
                    put("pageIndex", b.pageIndex)
                    put("title", b.title)
                    put("createdMillis", b.createdMillis)
                }
            )
        }
        writeTextAtomic(bookmarksFile, arr.toString())
    }

    // -------------------- Saved Signatures --------------------

    fun loadSignatures(): List<SavedSignatureItem> {
        if (!signaturesFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(signaturesFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val p = o.optString("pngPath")
                    if (p.isNotBlank() && File(p).exists()) {
                        add(
                            SavedSignatureItem(
                                id = o.optString("id"),
                                pngPath = p,
                                createdMillis = o.optLong("createdMillis")
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addSignature(pngBytes: ByteArray): SavedSignatureItem {
        val id = java.util.UUID.randomUUID().toString().take(8)
        val outFile = File(signaturesDir, "sig-$id.png")
        outFile.writeBytes(pngBytes)
        val item = SavedSignatureItem(id = id, pngPath = outFile.absolutePath, createdMillis = System.currentTimeMillis())
        val all = listOf(item) + loadSignatures()
        saveSignatures(all)
        return item
    }

    fun deleteSignature(id: String) {
        val current = loadSignatures()
        current.find { it.id == id }?.let { File(it.pngPath).delete() }
        saveSignatures(current.filterNot { it.id == id })
    }

    private fun saveSignatures(items: List<SavedSignatureItem>) {
        val arr = JSONArray()
        items.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("pngPath", s.pngPath)
                    put("createdMillis", s.createdMillis)
                }
            )
        }
        writeTextAtomic(signaturesFile, arr.toString())
    }
}
