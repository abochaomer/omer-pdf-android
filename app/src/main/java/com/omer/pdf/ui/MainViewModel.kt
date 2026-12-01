package com.omer.pdf.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omer.pdf.data.AppLanguage
import com.omer.pdf.data.AppRepository
import com.omer.pdf.data.AppThemeMode
import com.omer.pdf.data.ReadingMode
import com.omer.pdf.data.RecentPdfItem
import com.omer.pdf.data.SavedSignatureItem
import com.omer.pdf.data.ScanImageQuality
import com.omer.pdf.engine.MediaStoreHelper
import com.omer.pdf.engine.NormalizedPoint
import com.omer.pdf.engine.PdfCompressPreset
import com.omer.pdf.engine.PdfEngine
import com.omer.pdf.engine.PdfNeedPasswordException
import com.omer.pdf.engine.PdfRenderSession
import com.omer.pdf.engine.ScanFilterMode
import com.omer.pdf.engine.ScanImageEngine
import com.omer.pdf.engine.ScannedPageModel
import com.omer.pdf.engine.UserErrors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CapturedScanInput(
    val uri: Uri,
    val liveDetectedCorners: List<NormalizedPoint>? = null,
    val fromUprightCamera: Boolean = false
)

data class AppUiState(
    val language: AppLanguage = AppLanguage.ARABIC,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val defaultReadingMode: ReadingMode = ReadingMode.NORMAL,
    val rememberLastPosition: Boolean = true,
    val recentFiles: List<RecentPdfItem> = emptyList(),
    val signatures: List<SavedSignatureItem> = emptyList(),
    val scannedPages: List<ScannedPageModel> = emptyList(),
    val currentScanTitle: String = "",
    val editingExistingScanPdfPath: String? = null,
    val selectedScanQuality: ScanImageQuality = ScanImageQuality.LOSSLESS_PNG_100,
    val fitScanPdfToImage: Boolean = true,
    val autoLaunchCameraTrigger: Int = 0,
    val isSavingScanPdf: Boolean = false,
    val isBusy: Boolean = false,
    val toastMessage: String? = null,
    val activePdfPath: String? = null,
    val activePdfPassword: String? = null,
    val openReaderInSignMode: Boolean = false,
    val preselectedMergeFilePath: String? = null,
    val pendingPasswordFile: File? = null,
    val passwordErrorWrong: Boolean = false
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val repo = AppRepository(app.applicationContext)
    private var saveScanJob: Job? = null

    private fun generateDefaultScanTitle(lang: AppLanguage): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH.mm", Locale.US).format(Date())
        return if (lang == AppLanguage.ARABIC) "مسح عمر \u200E$dateStr" else "Omer Scan $dateStr"
    }

    private val _state = MutableStateFlow(
        AppUiState(
            language = repo.language,
            themeMode = repo.themeMode,
            defaultReadingMode = repo.defaultReadingMode,
            rememberLastPosition = repo.rememberLastPosition,
            recentFiles = repo.loadRecent(),
            signatures = repo.loadSignatures(),
            selectedScanQuality = repo.defaultScanQuality,
            currentScanTitle = generateDefaultScanTitle(repo.language)
        )
    )
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    fun showToast(msg: String?) {
        _state.value = _state.value.copy(toastMessage = msg)
    }

    private val isArabic: Boolean get() = _state.value.language == AppLanguage.ARABIC

    /** Readable error for the user (never a silent failure, never a null message). */
    fun friendlyError(t: Throwable): String = UserErrors.message(t, isArabic)

    fun reportError(t: Throwable) {
        if (t is kotlinx.coroutines.CancellationException) return
        showToast(friendlyError(t))
    }

    fun downloadsCopyFailedMessage(): String = UserErrors.downloadsCopyFailed(isArabic)

    fun requestImmediateCameraLaunch() {
        _state.value = _state.value.copy(autoLaunchCameraTrigger = _state.value.autoLaunchCameraTrigger + 1)
    }

    fun clearPreselectedMergeFile() {
        _state.value = _state.value.copy(preselectedMergeFilePath = null)
    }

    fun setPreselectedMergeFile(path: String) {
        _state.value = _state.value.copy(preselectedMergeFilePath = path)
    }

    fun updateCurrentScanTitle(title: String) {
        _state.value = _state.value.copy(currentScanTitle = title)
    }

    fun toggleLanguage() {
        val next = if (_state.value.language == AppLanguage.ARABIC) AppLanguage.ENGLISH else AppLanguage.ARABIC
        repo.language = next
        _state.value = _state.value.copy(language = next)
    }

    fun setLanguage(lang: AppLanguage) {
        repo.language = lang
        _state.value = _state.value.copy(language = lang)
    }

    fun toggleTheme() {
        val next = if (_state.value.themeMode == AppThemeMode.DARK) AppThemeMode.LIGHT else AppThemeMode.DARK
        repo.themeMode = next
        _state.value = _state.value.copy(themeMode = next)
    }

    fun setTheme(mode: AppThemeMode) {
        repo.themeMode = mode
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun setDefaultReadingMode(mode: ReadingMode) {
        repo.defaultReadingMode = mode
        _state.value = _state.value.copy(defaultReadingMode = mode)
    }

    fun setScanQuality(q: ScanImageQuality) {
        repo.defaultScanQuality = q
        _state.value = _state.value.copy(selectedScanQuality = q)
    }

    fun setFitScanPdfToImage(fit: Boolean) {
        _state.value = _state.value.copy(fitScanPdfToImage = fit)
    }

    fun setRememberPosition(remember: Boolean) {
        repo.rememberLastPosition = remember
        _state.value = _state.value.copy(rememberLastPosition = remember)
    }

    fun refreshRecent() {
        _state.value = _state.value.copy(recentFiles = repo.loadRecent())
    }

    fun togglePinRecent(path: String) {
        repo.togglePin(path)
        refreshRecent()
    }

    fun removeRecent(path: String) {
        repo.removeRecent(path)
        refreshRecent()
    }

    fun deleteFilePermanently(path: String) {
        repo.deletePdfCompletely(path)
        refreshRecent()
    }

    fun renamePdf(path: String, newName: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.renamePdfFile(path, newName) }
            refreshRecent()
        }
    }

    fun clearUnpinnedRecent() {
        repo.clearUnpinnedRecent()
        refreshRecent()
    }

    // -------------------- Thumbnail Generation for Home Cards --------------------

    suspend fun loadOrCreatePdfThumbnail(path: String): Bitmap? = withContext(Dispatchers.IO) {
        val thumbFile = repo.getThumbnailFile(path)
        if (thumbFile.exists() && thumbFile.length() > 100) {
            android.graphics.BitmapFactory.decodeFile(thumbFile.absolutePath)?.let { return@withContext it }
        }
        val pdfFile = File(path)
        if (!pdfFile.exists()) return@withContext null
        runCatching {
            PdfRenderSession.open(getApplication(), pdfFile, null).use { session ->
                val bmp = session.renderPage(0, 380, ReadingMode.NORMAL)
                FileOutputStream(thumbFile).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                bmp
            }
        }.getOrNull()
    }

    // -------------------- Opening PDFs & Fill-and-Sign Mode --------------------

    fun openPdfUri(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            runCatching {
                val (localFile, _) = withContext(Dispatchers.IO) {
                    MediaStoreHelper.importPdfUriToLocal(ctx, uri, repo.workingPdfsDir)
                }
                openLocalPdfFile(localFile, null, signMode = false)
            }.onFailure { ex ->
                _state.value = _state.value.copy(isBusy = false, toastMessage = friendlyError(ex))
            }
        }
    }

    fun openLocalPdfPath(path: String, password: String? = null, signMode: Boolean = false) {
        val file = File(path)
        if (!file.exists()) {
            repo.removeRecent(path)
            refreshRecent()
            return
        }
        viewModelScope.launch {
            openLocalPdfFile(file, password, signMode)
        }
    }

    private suspend fun openLocalPdfFile(file: File, password: String?, signMode: Boolean) {
        val ctx = getApplication<Application>()
        _state.value = _state.value.copy(isBusy = true)
        try {
            val pageCount = withContext(Dispatchers.IO) {
                PdfRenderSession.open(ctx, file, password).use { it.pageCount }
            }
            val existing = repo.loadRecent().find { it.path == file.absolutePath }
            val startPage = if (repo.rememberLastPosition && existing != null) existing.lastPage else 0
            repo.upsertRecent(file.absolutePath, file.name, pageCount, startPage)
            _state.value = _state.value.copy(
                isBusy = false,
                recentFiles = repo.loadRecent(),
                activePdfPath = file.absolutePath,
                activePdfPassword = password,
                openReaderInSignMode = signMode,
                pendingPasswordFile = null,
                passwordErrorWrong = false
            )
        } catch (pwdEx: PdfNeedPasswordException) {
            _state.value = _state.value.copy(
                isBusy = false,
                pendingPasswordFile = file,
                passwordErrorWrong = pwdEx.wrongPassword
            )
        } catch (ex: Exception) {
            _state.value = _state.value.copy(isBusy = false, toastMessage = friendlyError(ex))
        }
    }

    fun dismissPasswordPrompt() {
        _state.value = _state.value.copy(pendingPasswordFile = null, passwordErrorWrong = false)
    }

    fun closeReader(lastPage: Int, pageCount: Int) {
        val path = _state.value.activePdfPath
        if (path != null) {
            repo.upsertRecent(path, File(path).name, pageCount, lastPage)
        }
        _state.value = _state.value.copy(
            activePdfPath = null,
            activePdfPassword = null,
            openReaderInSignMode = false,
            recentFiles = repo.loadRecent()
        )
    }

    fun closeReaderWithoutSaving() {
        _state.value = _state.value.copy(
            activePdfPath = null,
            activePdfPassword = null,
            openReaderInSignMode = false,
            isBusy = false
        )
    }

    // -------------------- Signatures --------------------

    fun saveSignaturePng(bytes: ByteArray): SavedSignatureItem {
        val item = repo.addSignature(bytes)
        _state.value = _state.value.copy(signatures = repo.loadSignatures())
        return item
    }

    fun deleteSignature(id: String) {
        repo.deleteSignature(id)
        _state.value = _state.value.copy(signatures = repo.loadSignatures())
    }

    // -------------------- Quick Home Card Actions (00:20 - 00:33) --------------------

    fun shareCompressedCopy(pdfPath: String) {
        val ctx = getApplication<Application>()
        val src = File(pdfPath)
        if (!src.exists()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            runCatching {
                val compressedTemp = File(ctx.cacheDir, "${src.nameWithoutExtension}-compressed.pdf")
                withContext(Dispatchers.IO) {
                    PdfEngine.compressPdf(src, null, PdfCompressPreset.MEDIUM, compressedTemp)
                }
                _state.value = _state.value.copy(isBusy = false)
                MediaStoreHelper.shareFile(ctx, compressedTemp)
            }.onFailure { ex ->
                _state.value = _state.value.copy(isBusy = false, toastMessage = friendlyError(ex))
            }
        }
    }

    /**
     * Saves all pages of a PDF (or its underlying full-res scan masters if it's a scanned document!)
     * as maximum-quality images (Lossless PNG 100% or Ultra JPG 100%) in Pictures/OmerPDF Scans!
     */
    fun exportDocumentPagesAsMaxQualityImages(
        pdfPath: String,
        quality: ScanImageQuality,
        onDone: (Int, String) -> Unit
    ) {
        val ctx = getApplication<Application>()
        val src = File(pdfPath)
        if (!src.exists()) return
        val baseName = src.nameWithoutExtension
        val scanPages = repo.loadScanProject(pdfPath)

        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            runCatching {
                val count = withContext(Dispatchers.IO) {
                    if (scanPages != null) {
                        // Use the original full-sensor lossless camera masters for TRUE camera megapixel export!
                        scanPages.forEachIndexed { idx, page ->
                            val bmp = ScanImageEngine.renderFinalBitmap(page, quality)
                            try {
                                MediaStoreHelper.saveBitmapToGallery(
                                    context = ctx,
                                    bitmap = bmp,
                                    baseName = "${baseName}_p${idx + 1}",
                                    quality = quality,
                                    subFolder = "OmerPDF Scans"
                                )
                            } finally {
                                bmp.recycle()
                            }
                        }
                        scanPages.size
                    } else {
                        PdfEngine.exportPdfPagesToGallery(ctx, src, null, "", 300, quality)
                    }
                }
                _state.value = _state.value.copy(isBusy = false)
                onDone(count, "Pictures/OmerPDF Scans")
            }.onFailure { ex ->
                _state.value = _state.value.copy(isBusy = false, toastMessage = friendlyError(ex))
            }
        }
    }

    /**
     * "Modify Scan / Edit Pages":
     * - If the PDF was scanned in Omer PDF, reloads its original lossless camera masters!
     * - If it's any other PDF, renders its pages at high resolution (300 DPI) into lossless masters
     *   so the user can ALWAYS add new scanned/gallery pages and reorder pages on ANY document!
     */
    fun loadDocumentForScanModification(pdfPath: String) {
        val existingScanPages = repo.loadScanProject(pdfPath)
        val name = File(pdfPath).nameWithoutExtension
        if (existingScanPages != null) {
            _state.value = _state.value.copy(
                scannedPages = existingScanPages,
                currentScanTitle = name,
                editingExistingScanPdfPath = pdfPath
            )
            return
        }

        val src = File(pdfPath)
        if (!src.exists()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            runCatching {
                val importedPages = withContext(Dispatchers.IO) {
                    PdfRenderSession.open(ctx, src, null).use { session ->
                        List(session.pageCount) { pageIdx ->
                            val bmp = session.renderPage(pageIdx, 2200, ReadingMode.NORMAL)
                            val id = java.util.UUID.randomUUID().toString().take(8)
                            val masterFile = File(repo.scansCacheDir, "pdf_master_${id}_p${pageIdx + 1}.png")
                            FileOutputStream(masterFile).use { out ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }
                            val w = bmp.width
                            val h = bmp.height
                            bmp.recycle()
                            ScannedPageModel(
                                id = id,
                                rawFilePath = masterFile.absolutePath,
                                widthPx = w,
                                heightPx = h,
                                filter = ScanFilterMode.ORIGINAL,
                                corners = null
                            )
                        }
                    }
                }
                _state.value = _state.value.copy(
                    isBusy = false,
                    scannedPages = importedPages,
                    currentScanTitle = name,
                    editingExistingScanPdfPath = pdfPath
                )
            }.onFailure { ex ->
                _state.value = _state.value.copy(isBusy = false, toastMessage = friendlyError(ex))
            }
        }
    }

    fun moveScannedPage(fromIdx: Int, toIdx: Int) {
        val list = _state.value.scannedPages.toMutableList()
        if (fromIdx !in list.indices || toIdx !in list.indices || fromIdx == toIdx) return
        val item = list.removeAt(fromIdx)
        list.add(toIdx, item)
        _state.value = _state.value.copy(scannedPages = list)
    }

    fun quickCompressFromHome(pdfPath: String, preset: PdfCompressPreset, onDone: (String) -> Unit) {
        val ctx = getApplication<Application>()
        val src = File(pdfPath)
        if (!src.exists()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            runCatching {
                val out = File(repo.workingPdfsDir, "${src.nameWithoutExtension}-compressed.pdf")
                val stats = withContext(Dispatchers.IO) {
                    val st = PdfEngine.compressPdf(src, null, preset, out)
                    MediaStoreHelper.tryExportPdfToDownloads(ctx, out, out.name)
                    val cnt = PdfRenderSession.open(ctx, out, null).use { it.pageCount }
                    repo.upsertRecent(out.absolutePath, out.name, cnt, 0)
                    st
                }
                _state.value = _state.value.copy(isBusy = false, recentFiles = repo.loadRecent())
                onDone("${MediaStoreHelper.formatSize(stats.beforeBytes)} → ${MediaStoreHelper.formatSize(stats.afterBytes)} (-${stats.savedPercent}%)")
            }.onFailure { ex ->
                _state.value = _state.value.copy(isBusy = false, toastMessage = friendlyError(ex))
            }
        }
    }

    fun quickEncryptFromHome(pdfPath: String, password: String, onDone: () -> Unit) {
        val ctx = getApplication<Application>()
        val src = File(pdfPath)
        if (!src.exists()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            runCatching {
                val out = File(repo.workingPdfsDir, "${src.nameWithoutExtension}-protected.pdf")
                withContext(Dispatchers.IO) {
                    PdfEngine.encryptPdf(src, null, password, out)
                    MediaStoreHelper.tryExportPdfToDownloads(ctx, out, out.name)
                    repo.upsertRecent(out.absolutePath, out.name, 1, 0)
                }
                _state.value = _state.value.copy(isBusy = false, recentFiles = repo.loadRecent())
                onDone()
            }.onFailure { ex ->
                _state.value = _state.value.copy(isBusy = false, toastMessage = friendlyError(ex))
            }
        }
    }

    // -------------------- Unified Adobe Scan Post-Capture Editor State --------------------

    fun importCapturedScans(inputs: List<CapturedScanInput>, replacePageId: String? = null) {
        if (inputs.isEmpty()) return
        val ctx = getApplication<Application>()
        val defaultFilter = ScanFilterMode.VIVID_COLOR
        val freshSession = _state.value.scannedPages.isEmpty() && _state.value.editingExistingScanPdfPath == null

        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            var firstError: Throwable? = null
            val added = withContext(Dispatchers.IO) {
                inputs.mapNotNull { item ->
                    runCatching {
                        ScanImageEngine.importUriAtFullResolution(
                            context = ctx,
                            uri = item.uri,
                            destDir = repo.scansCacheDir,
                            hintCorners = item.liveDetectedCorners,
                            defaultFilter = defaultFilter,
                            forceUprightIgnoreUpsideDownExif = item.fromUprightCamera
                        )
                    }.onFailure { if (firstError == null) firstError = it }.getOrNull()
                }
            }
            // Clean up camera temp JPEGs (they are copied into lossless masters; old code left them forever)
            withContext(Dispatchers.IO) {
                inputs.forEach { item ->
                    if (item.fromUprightCamera && item.uri.scheme == "file") {
                        item.uri.path?.let { p -> runCatching { File(p).delete() } }
                    }
                }
            }

            val updatedList = if (replacePageId != null && added.isNotEmpty()) {
                // "Retake" replaces the current page in-place!
                _state.value.scannedPages.map { existing ->
                    if (existing.id == replacePageId) added.first() else existing
                }
            } else {
                _state.value.scannedPages + added
            }

            _state.value = _state.value.copy(
                isBusy = false,
                scannedPages = updatedList,
                currentScanTitle = if (freshSession) generateDefaultScanTitle(_state.value.language) else _state.value.currentScanTitle,
                toastMessage = firstError?.let { friendlyError(it) } ?: _state.value.toastMessage
            )
        }
    }

    fun importGalleryUrisForScan(uris: List<Uri>) {
        importCapturedScans(uris.map { CapturedScanInput(uri = it, liveDetectedCorners = null, fromUprightCamera = false) })
    }

    fun updateScannedPageFilter(pageId: String, filter: ScanFilterMode) {
        _state.value = _state.value.copy(
            scannedPages = _state.value.scannedPages.map {
                if (it.id == pageId) it.copy(filter = filter) else it
            }
        )
    }

    fun applyFilterToAllScans(filter: ScanFilterMode) {
        _state.value = _state.value.copy(
            scannedPages = _state.value.scannedPages.map { it.copy(filter = filter) }
        )
    }

    fun rotateScannedPage(pageId: String) {
        _state.value = _state.value.copy(
            scannedPages = _state.value.scannedPages.map {
                if (it.id == pageId) it.copy(rotationDeg = (it.rotationDeg + 90) % 360) else it
            }
        )
    }

    fun updateScannedPageCorners(pageId: String, corners: List<NormalizedPoint>?) {
        _state.value = _state.value.copy(
            scannedPages = _state.value.scannedPages.map {
                if (it.id == pageId) it.copy(corners = corners) else it
            }
        )
    }

    fun deleteScannedPage(pageId: String) {
        val updated = _state.value.scannedPages.filterNot { it.id == pageId }
        _state.value = _state.value.copy(scannedPages = updated)
    }

    fun discardActiveScanSession() {
        // Only delete raw masters if NOT modifying an already-saved scan project
        if (_state.value.editingExistingScanPdfPath == null) {
            _state.value.scannedPages.forEach { p -> runCatching { File(p.rawFilePath).delete() } }
        }
        _state.value = _state.value.copy(
            scannedPages = emptyList(),
            editingExistingScanPdfPath = null,
            currentScanTitle = generateDefaultScanTitle(_state.value.language)
        )
    }

    fun cancelSavingScanPdf() {
        saveScanJob?.cancel()
        saveScanJob = null
        _state.value = _state.value.copy(isSavingScanPdf = false)
    }

    fun saveAllScansAsGalleryImages(onDone: (Int, String) -> Unit) {
        val pages = _state.value.scannedPages
        if (pages.isEmpty()) return
        val quality = _state.value.selectedScanQuality
        val ctx = getApplication<Application>()
        val safeTitle = MediaStoreHelper.sanitizeFileBaseName(_state.value.currentScanTitle, "OmerScan")

        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true)
            runCatching {
                withContext(Dispatchers.IO) {
                    pages.forEachIndexed { idx, page ->
                        val finalBmp = ScanImageEngine.renderFinalBitmap(page, quality)
                        try {
                            MediaStoreHelper.saveBitmapToGallery(
                                context = ctx,
                                bitmap = finalBmp,
                                baseName = "${safeTitle}_p${idx + 1}",
                                quality = quality,
                                subFolder = "OmerPDF Scans"
                            )
                        } finally {
                            finalBmp.recycle()
                        }
                    }
                }
                _state.value = _state.value.copy(isBusy = false)
                onDone(pages.size, "Pictures/OmerPDF Scans")
            }.onFailure { ex ->
                _state.value = _state.value.copy(isBusy = false, toastMessage = friendlyError(ex))
            }
        }
    }

    /**
     * Exact Adobe Scan "Save PDF" workflow (00:17 -> 00:20 in video):
     * Shows inline "Saving as PDF... [Cancel]" progress bar, saves PDF + persists Modify-Scan project
     * (keeping raw lossless camera masters so user can Modify Scan or Export Lossless PNG anytime from Home!),
     * clears the editor, and lands on Home with the new scan card right at the top!
     */
    fun saveScanSessionAndReturnHome(onSaved: (File) -> Unit) {
        // Guard: a double tap on "Save PDF" used to start TWO saves writing the same file at once
        if (_state.value.isSavingScanPdf || saveScanJob?.isActive == true) return
        val pages = _state.value.scannedPages
        if (pages.isEmpty()) return
        val quality = _state.value.selectedScanQuality
        val fitToImage = _state.value.fitScanPdfToImage
        val ctx = getApplication<Application>()
        val existingPath = _state.value.editingExistingScanPdfPath?.takeIf { File(it).parentFile?.exists() == true }

        // Strips the invisible \u200E mark of the Arabic default title + illegal characters
        val rawTitle = MediaStoreHelper.sanitizeFileBaseName(
            _state.value.currentScanTitle.trim().removeSuffix(".pdf").removeSuffix(".PDF"),
            fallback = MediaStoreHelper.sanitizeFileBaseName(generateDefaultScanTitle(_state.value.language), "OmerScan")
        )

        _state.value = _state.value.copy(isSavingScanPdf = true)
        saveScanJob = viewModelScope.launch {
            try {
                val (outPdf, copiedToDownloads) = withContext(Dispatchers.IO) {
                    val target = if (existingPath != null) {
                        // Modify-Scan: keep the same file, but honour a rename done in the editor
                        val existing = File(existingPath)
                        if (rawTitle != existing.nameWithoutExtension) {
                            repo.renamePdfFile(existing.absolutePath, rawTitle) ?: existing
                        } else existing
                    } else {
                        var candidate = File(repo.workingPdfsDir, "$rawTitle.pdf")
                        var suffix = 1
                        while (candidate.exists()) {
                            candidate = File(repo.workingPdfsDir, "$rawTitle ($suffix).pdf")
                            suffix++
                        }
                        candidate
                    }

                    val job = coroutineContext[Job]
                    val providers = pages.map { page ->
                        {
                            // Honour the "Cancel" button between pages (blocking work ignores cancel otherwise)
                            if (job?.isActive == false) throw kotlinx.coroutines.CancellationException("cancelled")
                            ScanImageEngine.renderFinalBitmap(page, quality)
                        }
                    }
                    // Atomic: written to a temp file and swapped in only when complete
                    PdfEngine.createPdfFromBitmaps(
                        bitmapsProvider = providers,
                        fitToImage = fitToImage,
                        marginPt = if (fitToImage) 0f else 14f,
                        quality = quality,
                        destFile = target
                    )
                    // Persist Modify-Scan project so user can re-edit or export Lossless PNGs from Home later!
                    if (job?.isActive == false) throw kotlinx.coroutines.CancellationException("cancelled")
                    repo.saveScanProject(target.absolutePath, pages)
                    repo.getThumbnailFile(target.absolutePath).delete()
                    repo.upsertRecent(target.absolutePath, target.name, pages.size, 0)
                    target to MediaStoreHelper.tryExportPdfToDownloads(ctx, target, target.name)
                }
                _state.value = _state.value.copy(
                    isSavingScanPdf = false,
                    scannedPages = emptyList(),
                    editingExistingScanPdfPath = null,
                    currentScanTitle = generateDefaultScanTitle(_state.value.language),
                    recentFiles = repo.loadRecent(),
                    toastMessage = if (copiedToDownloads) UserErrors.savedTo(isArabic, outPdf.name)
                    else UserErrors.downloadsCopyFailed(isArabic)
                )
                onSaved(outPdf)
            } catch (ce: kotlinx.coroutines.CancellationException) {
                _state.value = _state.value.copy(isSavingScanPdf = false)
                throw ce
            } catch (t: Throwable) {
                // Pages stay in the editor -> nothing is lost, the user can change quality and retry
                _state.value = _state.value.copy(isSavingScanPdf = false, toastMessage = friendlyError(t))
            }
        }
    }
}
