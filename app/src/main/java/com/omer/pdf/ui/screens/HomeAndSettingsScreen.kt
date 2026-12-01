package com.omer.pdf.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omer.pdf.data.AppLanguage
import com.omer.pdf.data.AppThemeMode
import com.omer.pdf.data.ReadingMode
import com.omer.pdf.data.RecentPdfItem
import com.omer.pdf.data.ScanImageQuality
import com.omer.pdf.engine.MediaStoreHelper
import com.omer.pdf.engine.PdfCompressPreset
import com.omer.pdf.engine.PdfEngine
import com.omer.pdf.ui.AppUiState
import com.omer.pdf.ui.MainViewModel
import com.omer.pdf.ui.i18n.LocalAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: AppUiState,
    vm: MainViewModel,
    onPickPdf: () -> Unit,
    onOpenScanner: () -> Unit,
    onJumpToMergeTool: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filterQuery by remember { mutableStateOf("") }

    // Active sheets/dialogs for any selected document card (matching 00:20 - 00:33 of video!)
    var shareSheetItem by remember { mutableStateOf<RecentPdfItem?>(null) }
    var moreSheetItem by remember { mutableStateOf<RecentPdfItem?>(null) }
    var saveImagesItem by remember { mutableStateOf<RecentPdfItem?>(null) }
    var renameItem by remember { mutableStateOf<RecentPdfItem?>(null) }
    var compressItem by remember { mutableStateOf<RecentPdfItem?>(null) }
    var passwordItem by remember { mutableStateOf<RecentPdfItem?>(null) }
    var deleteConfirmItem by remember { mutableStateOf<RecentPdfItem?>(null) }

    val filtered = remember(uiState.recentFiles, filterQuery) {
        if (filterQuery.isBlank()) uiState.recentFiles
        else uiState.recentFiles.filter { it.name.contains(filterQuery.trim(), ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Top Action Row: Open External PDF + Search Filter
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPickPdf,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.openPdfBtn, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }

                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text(s.searchRecentHint, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenScanner() },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.DocumentScanner,
                            contentDescription = null,
                            tint = Color(0xFF1473E6),
                            modifier = Modifier.size(46.dp)
                        )
                        Text(s.noRecentFiles, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            itemsIndexed(filtered, key = { _, it -> it.path }) { index, item ->
                if (index == 0 && filterQuery.isBlank()) {
                    // ==================== TOP HERO SCAN/DOCUMENT CARD (Exact 00:20 Design!) ====================
                    AdobeHeroRecentCard(
                        item = item,
                        vm = vm,
                        onOpen = { vm.openLocalPdfPath(item.path) },
                        onShare = { shareSheetItem = item },
                        onSaveAsImages = { saveImagesItem = item },
                        onFillAndSign = { vm.openLocalPdfPath(item.path, signMode = true) },
                        onMore = { moreSheetItem = item }
                    )
                } else {
                    // ==================== COMPACT RECENT CARD (Exact 00:20 - 00:24 Design!) ====================
                    AdobeCompactRecentCard(
                        item = item,
                        vm = vm,
                        onOpen = { vm.openLocalPdfPath(item.path) },
                        onShare = { shareSheetItem = item },
                        onSaveAsImages = { saveImagesItem = item },
                        onMore = { moreSheetItem = item }
                    )
                }
            }
        }
    }

    // ==================== 1. Adobe Scan Share Sheet (00:22 - 00:23) ====================
    shareSheetItem?.let { item ->
        ModalBottomSheet(onDismissRequest = { shareSheetItem = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PdfThumbnailBox(path = item.path, vm = vm, widthDp = 46, heightDp = 60)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name.removeSuffix(".pdf"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${formatTimestamp(item.lastOpenedMillis, s.justNow)} • ${MediaStoreHelper.formatSize(item.sizeBytes)}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider()

                OutlinedButton(
                    onClick = {
                        val target = item
                        shareSheetItem = null
                        MediaStoreHelper.shareFile(context, File(target.path))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(s.shareOriginalCopy, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = {
                        val target = item
                        shareSheetItem = null
                        vm.shareCompressedCopy(target.path)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Compress, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(s.shareCompressedCopy, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = {
                        val target = item
                        shareSheetItem = null
                        saveImagesItem = target
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(s.shareAsImages, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // ==================== 2. Full Adobe Scan "More (⋮)" Bottom Sheet (00:25 - 00:33) ====================
    moreSheetItem?.let { item ->
        ModalBottomSheet(onDismissRequest = { moreSheetItem = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                // Document Header Row (00:25)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PdfThumbnailBox(path = item.path, vm = vm, widthDp = 44, heightDp = 58)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name.removeSuffix(".pdf"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatTimestamp(item.lastOpenedMillis, s.justNow)} • ${MediaStoreHelper.formatSize(item.sizeBytes)}",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                // 1. Copy to device (Downloads)
                MoreActionRow(Icons.Default.SaveAlt, s.actionCopyToDevice) {
                    moreSheetItem = null
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                MediaStoreHelper.exportPdfToDownloads(context, File(item.path), item.name)
                            }
                            vm.showToast(s.copiedToDownloadsMsg)
                        }.onFailure { vm.reportError(it) }
                    }
                }

                // 2. Save pages as Max-Quality Images (Lossless PNG / JPG 100%)
                MoreActionRow(Icons.Default.Image, s.actionSavePagesAsImages, highlightTint = MaterialTheme.colorScheme.primary) {
                    val target = item
                    moreSheetItem = null
                    saveImagesItem = target
                }

                // 3. Modify Scan / Add & Reorder Pages (Available on EVERY document!)
                MoreActionRow(Icons.Default.DocumentScanner, s.actionModifyScan, highlightTint = Color(0xFF1473E6)) {
                    val path = item.path
                    moreSheetItem = null
                    vm.loadDocumentForScanModification(path)
                }

                // 4. Open in Reader
                MoreActionRow(Icons.Default.PictureAsPdf, s.actionOpenReader) {
                    val path = item.path
                    moreSheetItem = null
                    vm.openLocalPdfPath(path)
                }

                // 5. Fill & Sign
                MoreActionRow(Icons.Default.Draw, s.actionFillAndSign) {
                    val path = item.path
                    moreSheetItem = null
                    vm.openLocalPdfPath(path, signMode = true)
                }

                // 6. Combine files
                MoreActionRow(Icons.AutoMirrored.Filled.MergeType, s.actionCombineFiles) {
                    val path = item.path
                    moreSheetItem = null
                    onJumpToMergeTool(path)
                }

                // 7. Set password
                MoreActionRow(Icons.Default.Lock, s.actionSetPassword) {
                    val target = item
                    moreSheetItem = null
                    passwordItem = target
                }

                // 8. Compress PDF
                MoreActionRow(Icons.Default.Compress, s.actionCompressPdf) {
                    val target = item
                    moreSheetItem = null
                    compressItem = target
                }

                // 9. Extract & Copy Text
                MoreActionRow(Icons.Default.ContentCopy, s.actionExtractText) {
                    val path = item.path
                    moreSheetItem = null
                    scope.launch {
                        val txt = withContext(Dispatchers.IO) {
                            runCatching { PdfEngine.extractPageText(File(path), null, 0) }.getOrDefault("")
                        }
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Omer PDF", txt))
                        vm.showToast(s.textCopied)
                    }
                }

                // 10. Rename
                MoreActionRow(Icons.Default.DriveFileRenameOutline, s.actionRename) {
                    val target = item
                    moreSheetItem = null
                    renameItem = target
                }

                // 11. Pin / Unpin
                MoreActionRow(Icons.Default.PushPin, if (item.pinned) s.unpin else s.pin) {
                    val path = item.path
                    moreSheetItem = null
                    vm.togglePinRecent(path)
                }

                // 12. Print
                MoreActionRow(Icons.Default.Print, s.actionPrint) {
                    val f = File(item.path)
                    moreSheetItem = null
                    PdfEngine.printPdf(context, f, f.name)
                }

                // 13. Delete
                MoreActionRow(Icons.Default.Delete, s.actionDeleteFile, highlightTint = MaterialTheme.colorScheme.error) {
                    val target = item
                    moreSheetItem = null
                    deleteConfirmItem = target
                }
            }
        }
    }

    // ==================== 3. Save Pages as Max-Quality Images Modal ====================
    saveImagesItem?.let { item ->
        var chosenQuality by remember { mutableStateOf(uiState.selectedScanQuality) }
        AlertDialog(
            onDismissRequest = { saveImagesItem = null },
            title = { Text(s.qualitySectionTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        ScanImageQuality.LOSSLESS_PNG_100 to s.qualityLosslessPng,
                        ScanImageQuality.ULTRA_JPEG_100 to s.qualityUltraJpeg100,
                        ScanImageQuality.HIGH_JPEG_95 to s.qualityHighJpeg95,
                        ScanImageQuality.BALANCED_JPEG_85 to s.qualityBalancedJpeg85
                    ).forEach { (q, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { chosenQuality = q }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = chosenQuality == q, onClick = { chosenQuality = q })
                            Text(label, fontSize = 13.5.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val target = item
                    saveImagesItem = null
                    vm.exportDocumentPagesAsMaxQualityImages(target.path, chosenQuality) { count, folder ->
                        vm.showToast(s.imagesSavedSuccess(count, folder))
                    }
                }) {
                    Text(s.saveImagesToGalleryBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { saveImagesItem = null }) { Text(s.cancel) }
            }
        )
    }

    // ==================== 4. Rename Dialog ====================
    renameItem?.let { item ->
        var newName by remember(item) { mutableStateOf(item.name.removeSuffix(".pdf")) }
        AlertDialog(
            onDismissRequest = { renameItem = null },
            title = { Text(s.renameDialogTitle) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(s.newNameLabel) }
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.renamePdf(item.path, newName)
                    renameItem = null
                }) { Text(s.ok) }
            },
            dismissButton = {
                TextButton(onClick = { renameItem = null }) { Text(s.cancel) }
            }
        )
    }

    // ==================== 5. Quick Compress Dialog ====================
    compressItem?.let { item ->
        var preset by remember { mutableStateOf(PdfCompressPreset.MEDIUM) }
        AlertDialog(
            onDismissRequest = { compressItem = null },
            title = { Text(s.actionCompressPdf) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        PdfCompressPreset.LOW to s.compressLow,
                        PdfCompressPreset.MEDIUM to s.compressMedium,
                        PdfCompressPreset.HIGH to s.compressHigh
                    ).forEach { (p, lbl) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { preset = p },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = preset == p, onClick = { preset = p })
                            Text(lbl)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val path = item.path
                    compressItem = null
                    vm.quickCompressFromHome(path, preset) { msg -> vm.showToast(msg) }
                }) { Text(s.executeBtn) }
            },
            dismissButton = {
                TextButton(onClick = { compressItem = null }) { Text(s.cancel) }
            }
        )
    }

    // ==================== 6. Quick Set Password Dialog ====================
    passwordItem?.let { item ->
        var pwd by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { passwordItem = null },
            title = { Text(s.actionSetPassword) },
            text = {
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(s.passwordLabel) }
                )
            },
            confirmButton = {
                Button(
                    enabled = pwd.isNotEmpty(),
                    onClick = {
                        val path = item.path
                        passwordItem = null
                        vm.quickEncryptFromHome(path, pwd) { vm.showToast(s.pdfCreatedSuccess) }
                    }
                ) { Text(s.ok) }
            },
            dismissButton = {
                TextButton(onClick = { passwordItem = null }) { Text(s.cancel) }
            }
        )
    }

    // ==================== 7. Delete Confirmation Dialog ====================
    deleteConfirmItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteConfirmItem = null },
            title = { Text(s.actionDeleteFile) },
            text = { Text(s.deleteConfirmMsg(item.name)) },
            confirmButton = {
                Button(onClick = {
                    vm.deleteFilePermanently(item.path)
                    deleteConfirmItem = null
                }) { Text(s.actionDelete) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmItem = null }) { Text(s.cancel) }
            }
        )
    }
}

/**
 * Featured Top Card matching Adobe Scan's top scan card (00:20 - 00:21):
 * Thumbnail on one side + Quick vertical actions (Share, Save as Images, Fill & Sign, More) on the other side!
 */
@Composable
private fun AdobeHeroRecentCard(
    item: RecentPdfItem,
    vm: MainViewModel,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onSaveAsImages: () -> Unit,
    onFillAndSign: () -> Unit,
    onMore: () -> Unit
) {
    val s = LocalAppStrings.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (item.pinned) {
                    Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = item.name.removeSuffix(".pdf"),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${formatTimestamp(item.lastOpenedMillis, s.justNow)} • ${s.pageProgress(item.lastPage + 1, item.pageCount)} • ${MediaStoreHelper.formatSize(item.sizeBytes)}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Page 1 Live Thumbnail Preview (tap to open in Reader)
                Box(modifier = Modifier.clickable { onOpen() }) {
                    PdfThumbnailBox(path = item.path, vm = vm, widthDp = 126, heightDp = 168)
                }

                // Right Vertical Quick Action List (Share | Save Images | Modify/Add Pages | More)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HeroQuickActionButton(Icons.Default.Share, s.share, onClick = onShare)
                    HeroQuickActionButton(Icons.Default.Image, s.heroSaveImagesShort, tint = MaterialTheme.colorScheme.primary, onClick = onSaveAsImages)
                    HeroQuickActionButton(
                        Icons.Default.DocumentScanner,
                        s.actionAddPages,
                        tint = Color(0xFF1473E6),
                        onClick = { vm.loadDocumentForScanModification(item.path) }
                    )
                    HeroQuickActionButton(Icons.Default.MoreHoriz, s.moreActions, onClick = onMore)
                }
            }
        }
    }
}

@Composable
private fun HeroQuickActionButton(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, fontWeight = FontWeight.Medium, fontSize = 13.8.sp, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AdobeCompactRecentCard(
    item: RecentPdfItem,
    vm: MainViewModel,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onSaveAsImages: () -> Unit,
    onMore: () -> Unit
) {
    val s = LocalAppStrings.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PdfThumbnailBox(path = item.path, vm = vm, widthDp = 58, heightDp = 76)

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (item.pinned) {
                        Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                    }
                    Text(
                        text = item.name.removeSuffix(".pdf"),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${formatTimestamp(item.lastOpenedMillis, s.justNow)} • ${MediaStoreHelper.formatSize(item.sizeBytes)}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Share, contentDescription = s.share, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onSaveAsImages, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onMore, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = s.moreActions, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfThumbnailBox(
    path: String,
    vm: MainViewModel,
    widthDp: Int,
    heightDp: Int
) {
    var bmp by remember(path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path) {
        bmp = vm.loadOrCreatePdfThumbnail(path)
    }

    Box(
        modifier = Modifier
            .size(width = widthDp.dp, height = heightDp.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp!!.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                Icons.Default.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun MoreActionRow(
    icon: ImageVector,
    title: String,
    highlightTint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(icon, contentDescription = title, tint = highlightTint, modifier = Modifier.size(23.dp))
        Text(title, fontSize = 15.sp, color = highlightTint, fontWeight = FontWeight.Normal)
    }
}

private fun formatTimestamp(millis: Long, justNowLabel: String): String {
    val diff = System.currentTimeMillis() - millis
    if (diff < 90_000L) return justNowLabel
    return SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(millis))
}

@Composable
fun SettingsScreen(
    uiState: AppUiState,
    vm: MainViewModel
) {
    val s = LocalAppStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(s.settingsTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.languageLabel, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = uiState.language == AppLanguage.ARABIC,
                        onClick = { vm.setLanguage(AppLanguage.ARABIC) },
                        label = { Text("العربية (RTL)") }
                    )
                    FilterChip(
                        selected = uiState.language == AppLanguage.ENGLISH,
                        onClick = { vm.setLanguage(AppLanguage.ENGLISH) },
                        label = { Text("English (LTR)") }
                    )
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.themeLabel, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = uiState.themeMode == AppThemeMode.DARK,
                        onClick = { vm.setTheme(AppThemeMode.DARK) },
                        label = { Text(s.darkTheme) }
                    )
                    FilterChip(
                        selected = uiState.themeMode == AppThemeMode.LIGHT,
                        onClick = { vm.setTheme(AppThemeMode.LIGHT) },
                        label = { Text(s.lightTheme) }
                    )
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.defaultReadingModeLabel, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = uiState.defaultReadingMode == ReadingMode.NORMAL,
                        onClick = { vm.setDefaultReadingMode(ReadingMode.NORMAL) },
                        label = { Text(s.modeNormal) }
                    )
                    FilterChip(
                        selected = uiState.defaultReadingMode == ReadingMode.SMART_DARK,
                        onClick = { vm.setDefaultReadingMode(ReadingMode.SMART_DARK) },
                        label = { Text(s.modeSmartDark) }
                    )
                    FilterChip(
                        selected = uiState.defaultReadingMode == ReadingMode.SEPIA,
                        onClick = { vm.setDefaultReadingMode(ReadingMode.SEPIA) },
                        label = { Text(s.modeSepia) }
                    )
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(s.defaultScanQualityLabel, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = uiState.selectedScanQuality == ScanImageQuality.LOSSLESS_PNG_100,
                        onClick = { vm.setScanQuality(ScanImageQuality.LOSSLESS_PNG_100) },
                        label = { Text(s.qualityLosslessPng) }
                    )
                    FilterChip(
                        selected = uiState.selectedScanQuality == ScanImageQuality.ULTRA_JPEG_100,
                        onClick = { vm.setScanQuality(ScanImageQuality.ULTRA_JPEG_100) },
                        label = { Text(s.qualityUltraJpeg100) }
                    )
                    FilterChip(
                        selected = uiState.selectedScanQuality == ScanImageQuality.HIGH_JPEG_95,
                        onClick = { vm.setScanQuality(ScanImageQuality.HIGH_JPEG_95) },
                        label = { Text(s.qualityHighJpeg95) }
                    )
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.rememberPositionLabel, modifier = Modifier.weight(1f))
                    Switch(
                        checked = uiState.rememberLastPosition,
                        onCheckedChange = { vm.setRememberPosition(it) }
                    )
                }
                OutlinedButton(
                    onClick = { vm.clearUnpinnedRecent() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(s.clearRecentBtn)
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Text(
                text = s.aboutApp,
                modifier = Modifier.padding(14.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
        Spacer(Modifier.height(60.dp))
    }
}
