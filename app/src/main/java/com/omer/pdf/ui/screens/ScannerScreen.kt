package com.omer.pdf.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.view.Surface
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PhotoFilter
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.omer.pdf.data.ScanImageQuality
import com.omer.pdf.engine.DocumentEdgeDetector
import com.omer.pdf.engine.MediaStoreHelper
import com.omer.pdf.engine.NormalizedPoint
import com.omer.pdf.engine.ScanFilterMode
import com.omer.pdf.engine.ScanImageEngine
import com.omer.pdf.engine.ScannedPageModel
import com.omer.pdf.ui.AppUiState
import com.omer.pdf.ui.CapturedScanInput
import com.omer.pdf.ui.MainViewModel
import com.omer.pdf.ui.i18n.LocalAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.hypot
import kotlin.math.roundToInt

private val AdobeBlue = Color(0xFF1473E6)
private val AdobeCyan = Color(0xFF2680EB)
private val AdobeCyanFill = Color(0x332680EB)
private val StudioDarkChrome = Color(0xFF0E1013)
private val StudioCanvasGray = Color(0xFF2A2D32)

/**
 * Full-Screen Adobe Scan Post-Capture Studio (matching 00:09 -> 00:19 of reference video):
 * - Top bar: Home button | Editable Title + Pencil icon | Page badge
 * - Center: Crisp page preview with blue Adobe Scan crop border & handles (tap to adjust with Magnifier)
 * - Collapsible Filter Tray (pops up above tool strip when Filters is active, highlighted in blue pill)
 * - Horizontal Scrollable Tool Strip: Retake | Crop | Rotate | Filters | Save Image | Delete
 * - Bottom Bar: [Camera+ Add Page] [Quick Share]  .......  [ Save PDF | ^ ]
 * - Inline "Saving as PDF... [Cancel]" progress bar -> automatically returns to Home!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdobeScanPostCaptureStudio(
    uiState: AppUiState,
    vm: MainViewModel,
    onReturnHome: () -> Unit,
    onRequestAddPageCamera: () -> Unit,
    onRequestAddPageGallery: () -> Unit,
    onRequestRetakePageCamera: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val pages = uiState.scannedPages
    if (pages.isEmpty()) return

    val pagerState = rememberPagerState(
        initialPage = (pages.size - 1).coerceAtLeast(0),
        pageCount = { pages.size }
    )
    val currentIdx = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val activePage = pages[currentIdx]

    var showFiltersTray by remember { mutableStateOf(false) }
    var croppingPage by remember { mutableStateOf<ScannedPageModel?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showAddPagesChoiceSheet by remember { mutableStateOf(false) }
    var showReorderPagesModal by remember { mutableStateOf(false) }
    var showCropFrameOverlay by remember { mutableStateOf(true) }
    // If saving failed (or was cancelled) bring the frame back instead of leaving the editor half-hidden
    LaunchedEffect(uiState.isSavingScanPdf) {
        if (!uiState.isSavingScanPdf) showCropFrameOverlay = true
    }

    BackHandler {
        if (showFiltersTray) {
            showFiltersTray = false
        } else {
            vm.discardActiveScanSession()
            onReturnHome()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioDarkChrome)
    ) {
        // ==================== 1. Adobe Scan Top Bar (00:12) ====================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = {
                vm.discardActiveScanSession()
                onReturnHome()
            }) {
                Icon(Icons.Default.Home, contentDescription = null, tint = Color.White)
            }

            // Editable Scan Title + Rename Pencil Icon
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showRenameDialog = true }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = uiState.currentScanTitle,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Default.Edit,
                    contentDescription = s.actionRename,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(17.dp)
                )
            }

            // Page Count Pill
            Surface(
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "\u200E${currentIdx + 1}/${pages.size}",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // ==================== 2. Center Studio Document Canvas (00:12 - 00:16) ====================
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(StudioCanvasGray),
                contentAlignment = Alignment.Center
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { idx ->
                    val page = pages[idx]
                    var previewBmp by remember(page) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(page) {
                        previewBmp = withContext(Dispatchers.IO) {
                            runCatching { ScanImageEngine.renderPreview(page, 1440) }.getOrNull()
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = previewBmp
                        if (bmp == null) {
                            CircularProgressIndicator(color = AdobeCyan)
                        } else {
                            val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                            Box(
                                modifier = Modifier
                                    .aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 0.75f)
                                    .clickable { croppingPage = page }
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.FillBounds
                                )

                                // Iconic Adobe Scan Blue Frame with 4 Corner Circles + 4 Mid-Edge Pills (00:12 - 00:15)
                                if (showCropFrameOverlay && !uiState.isSavingScanPdf) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val w = size.width
                                        val h = size.height
                                        drawRect(
                                            color = AdobeCyan,
                                            topLeft = Offset.Zero,
                                            size = Size(w, h),
                                            style = Stroke(width = 4.5f)
                                        )
                                        // 4 Corners
                                        val corners = listOf(
                                            Offset(0f, 0f),
                                            Offset(w, 0f),
                                            Offset(w, h),
                                            Offset(0f, h)
                                        )
                                        corners.forEach { pt ->
                                            drawCircle(Color.White, radius = 15f, center = pt)
                                            drawCircle(AdobeCyan, radius = 11f, center = pt)
                                        }
                                        // 4 Mid-edge pills
                                        drawRoundRect(AdobeCyan, topLeft = Offset(w / 2f - 18f, -5f), size = Size(36f, 10f))
                                        drawRoundRect(AdobeCyan, topLeft = Offset(w / 2f - 18f, h - 5f), size = Size(36f, 10f))
                                        drawRoundRect(AdobeCyan, topLeft = Offset(-5f, h / 2f - 18f), size = Size(10f, 36f))
                                        drawRoundRect(AdobeCyan, topLeft = Offset(w - 5f, h / 2f - 18f), size = Size(10f, 36f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Subtle Resolution Badge at bottom-left of canvas
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = activePage.megapixelsLabel,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Quick Page Strip if multiple pages exist
        if (pages.size > 1 && !uiState.isSavingScanPdf) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioDarkChrome)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(pages) { idx, _ ->
                    val isSel = idx == currentIdx
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .border(
                                width = if (isSel) 2.dp else 1.dp,
                                color = if (isSel) AdobeCyan else Color.DarkGray,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { scope.launch { pagerState.animateScrollToPage(idx) } },
                        color = if (isSel) AdobeBlue.copy(alpha = 0.28f) else Color(0xFF1B1E23)
                    ) {
                        Text(
                            text = "${idx + 1}",
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // ==================== 3. Pop-up Filter Thumbnail Tray (00:14 - 00:16) ====================
        AnimatedVisibility(visible = showFiltersTray && !uiState.isSavingScanPdf) {
            LiveFilterThumbnailStrip(
                activePage = activePage,
                pageCount = pages.size,
                onSelectFilter = { mode -> vm.updateScannedPageFilter(activePage.id, mode) },
                onApplyToAll = { vm.applyFilterToAllScans(activePage.filter) }
            )
        }

        // ==================== 4. Horizontal Scrollable Tool Strip (00:12 - 00:16) ====================
        if (!uiState.isSavingScanPdf) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioDarkChrome)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioToolButton(
                    icon = Icons.Default.AddAPhoto,
                    label = s.actionAddPages,
                    active = false,
                    tint = AdobeCyan,
                    onClick = { showAddPagesChoiceSheet = true }
                )
                StudioToolButton(
                    icon = Icons.Default.GridView,
                    label = s.actionReorder,
                    active = false,
                    onClick = { showReorderPagesModal = true }
                )
                StudioToolButton(
                    icon = Icons.Default.Replay,
                    label = s.actionRetake,
                    active = false,
                    onClick = { onRequestRetakePageCamera(activePage.id) }
                )
                StudioToolButton(
                    icon = Icons.Default.Crop,
                    label = s.actionCrop,
                    active = false,
                    onClick = { croppingPage = activePage }
                )
                StudioToolButton(
                    icon = Icons.AutoMirrored.Filled.RotateRight,
                    label = s.actionRotate,
                    active = false,
                    onClick = { vm.rotateScannedPage(activePage.id) }
                )
                StudioToolButton(
                    icon = Icons.Default.PhotoFilter,
                    label = s.actionFilter,
                    active = showFiltersTray,
                    onClick = { showFiltersTray = !showFiltersTray }
                )
                StudioToolButton(
                    icon = Icons.Default.SaveAlt,
                    label = if (uiState.selectedScanQuality.isLosslessPng) "PNG 100%" else "JPG 100%",
                    active = false,
                    onClick = {
                        vm.saveAllScansAsGalleryImages { count, folder ->
                            vm.showToast(s.imagesSavedSuccess(count, folder))
                        }
                    }
                )
                StudioToolButton(
                    icon = Icons.Default.Delete,
                    label = s.actionDelete,
                    active = false,
                    tint = Color(0xFFFF6B6B),
                    onClick = {
                        if (pages.size <= 1) {
                            vm.discardActiveScanSession()
                            onReturnHome()
                        } else {
                            vm.deleteScannedPage(activePage.id)
                        }
                    }
                )
            }
        }

        // ==================== 5. Bottom Action Row OR "Saving as PDF..." Bar (00:12 - 00:19) ====================
        if (uiState.isSavingScanPdf) {
            // Exact Adobe Scan inline "Saving as PDF... [Cancel]" bar (00:17 - 00:19)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF171A1F))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = AdobeCyan,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = s.savingAsPdfProgress,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.5.sp
                    )
                }

                OutlinedButton(
                    onClick = { vm.cancelSavingScanPdf() },
                    shape = RoundedCornerShape(24.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))
                ) {
                    Text(s.cancel, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioDarkChrome)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left Circular Icon Buttons: [Camera+ Add Page (Camera or Gallery!)]  [Share]
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(
                        onClick = { showAddPagesChoiceSheet = true },
                        modifier = Modifier
                            .size(46.dp)
                            .border(1.2.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = s.addMoreScansBtn, tint = Color.White, modifier = Modifier.size(21.dp))
                    }

                    IconButton(
                        onClick = {
                            showCropFrameOverlay = false
                            vm.saveScanSessionAndReturnHome { savedFile ->
                                onReturnHome()
                                MediaStoreHelper.shareFile(context, savedFile)
                            }
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .border(1.2.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = s.share, tint = Color.White, modifier = Modifier.size(21.dp))
                    }
                }

                // Right Split Pill Button: [ Save PDF | ^ ] (Exact Adobe Scan design at 00:12!)
                Surface(
                    color = AdobeBlue,
                    shape = RoundedCornerShape(26.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier
                                .clickable {
                                    showCropFrameOverlay = false
                                    vm.saveScanSessionAndReturnHome {
                                        onReturnHome()
                                    }
                                }
                                .padding(start = 22.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.savePdfPrimaryBtn,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(24.dp)
                                .background(Color.White.copy(alpha = 0.35f))
                        )

                        Box(
                            modifier = Modifier
                                .clickable { showQualitySheet = true }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.KeyboardArrowUp,
                                contentDescription = s.qualitySectionTitle,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // ==================== Rename Dialog ====================
    if (showRenameDialog) {
        var draftTitle by remember(uiState.currentScanTitle) { mutableStateOf(uiState.currentScanTitle) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(s.renameDialogTitle) },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(s.newNameLabel) }
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (draftTitle.isNotBlank()) vm.updateCurrentScanTitle(draftTitle.trim())
                    showRenameDialog = false
                }) { Text(s.ok) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text(s.cancel) }
            }
        )
    }

    // ==================== Save Quality & Direct Lossless Image Export Sheet (^ Split Menu) ====================
    if (showQualitySheet) {
        ModalBottomSheet(onDismissRequest = { showQualitySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(s.qualitySectionTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp)

                val options = listOf(
                    Triple(ScanImageQuality.LOSSLESS_PNG_100, s.qualityLosslessPng, s.qualityLosslessPngSub),
                    Triple(ScanImageQuality.ULTRA_JPEG_100, s.qualityUltraJpeg100, s.qualityUltraJpeg100Sub),
                    Triple(ScanImageQuality.HIGH_JPEG_95, s.qualityHighJpeg95, ""),
                    Triple(ScanImageQuality.BALANCED_JPEG_85, s.qualityBalancedJpeg85, "")
                )

                options.forEach { (preset, title, sub) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { vm.setScanQuality(preset) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = uiState.selectedScanQuality == preset,
                            onClick = { vm.setScanQuality(preset) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            if (sub.isNotBlank()) {
                                Text(sub, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        showQualitySheet = false
                        vm.saveAllScansAsGalleryImages { count, folder ->
                            vm.showToast(s.imagesSavedSuccess(count, folder))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.SaveAlt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(s.saveImagesToGalleryBtn, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // ==================== 4-Corner Magnifier Crop Dialog ====================
    croppingPage?.let { page ->
        AdobeMagnifierCropDialog(
            page = page,
            onApply = { newCorners ->
                vm.updateScannedPageCorners(page.id, newCorners)
                croppingPage = null
            },
            onDismiss = { croppingPage = null }
        )
    }

    // ==================== Add Pages Choice Sheet (Camera Scan OR Gallery/Studio) ====================
    if (showAddPagesChoiceSheet) {
        ModalBottomSheet(onDismissRequest = { showAddPagesChoiceSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(s.addPageSheetTitle, fontWeight = FontWeight.Bold, fontSize = 18.sp)

                Button(
                    onClick = {
                        showAddPagesChoiceSheet = false
                        onRequestAddPageCamera()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AdobeBlue),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(10.dp))
                    Text(s.addPageViaCamera, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }

                OutlinedButton(
                    onClick = {
                        showAddPagesChoiceSheet = false
                        onRequestAddPageGallery()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text(s.addPageFromGallery, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // ==================== Visual Page Reorder & Manage Modal ====================
    if (showReorderPagesModal) {
        AdobeReorderPagesDialog(
            pages = pages,
            onMovePage = { from, to -> vm.moveScannedPage(from, to) },
            onRotatePage = { id -> vm.rotateScannedPage(id) },
            onDeletePage = { id ->
                if (pages.size > 1) vm.deleteScannedPage(id)
            },
            onAddViaCamera = {
                showReorderPagesModal = false
                onRequestAddPageCamera()
            },
            onAddFromGallery = {
                showReorderPagesModal = false
                onRequestAddPageGallery()
            },
            onDismiss = { showReorderPagesModal = false }
        )
    }
}

/**
 * Full-Screen Visual Page Reorder & Add Pages Grid:
 * Lets the user visually reorder pages, rotate or delete any page, AND add more pages via Camera or Gallery!
 */
@Composable
private fun AdobeReorderPagesDialog(
    pages: List<ScannedPageModel>,
    onMovePage: (Int, Int) -> Unit,
    onRotatePage: (String) -> Unit,
    onDeletePage: (String) -> Unit,
    onAddViaCamera: () -> Unit,
    onAddFromGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioDarkChrome)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.reorderSheetTitle(pages.size),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text(
                        text = s.reorderHint,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = AdobeBlue),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.applyCrop, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            // Quick Add Row inside Reorder Modal (Camera OR Gallery)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAddViaCamera,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AdobeBlue.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = AdobeCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.navScanner, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                }

                OutlinedButton(
                    onClick = onAddFromGallery,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.importFromGalleryBtn, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    gridItemsIndexed(pages, key = { _, p -> p.id }) { idx, page ->
                        var thumb by remember(page) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(page) {
                            thumb = withContext(Dispatchers.IO) {
                                runCatching { ScanImageEngine.renderPreview(page, 360) }.getOrNull()
                            }
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1E24)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(165.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    thumb?.let { bmp ->
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Fit
                                        )
                                    }
                                    Surface(
                                        color = AdobeBlue,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.height(4.dp))

                                // Move Earlier (◀) | Rotate | Delete | Move Later (▶)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        enabled = idx > 0,
                                        onClick = { onMovePage(idx, idx - 1) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            contentDescription = null,
                                            tint = if (idx > 0) AdobeCyan else Color.DarkGray
                                        )
                                    }

                                    IconButton(
                                        onClick = { onRotatePage(page.id) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }

                                    if (pages.size > 1) {
                                        IconButton(
                                            onClick = { onDeletePage(page.id) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    IconButton(
                                        enabled = idx < pages.lastIndex,
                                        onClick = { onMovePage(idx, idx + 1) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = if (idx < pages.lastIndex) AdobeCyan else Color.DarkGray
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) AdobeBlue else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (active) Color.White else tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = if (active) Color.White else tint.copy(alpha = 0.9f),
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun LiveFilterThumbnailStrip(
    activePage: ScannedPageModel,
    pageCount: Int,
    onSelectFilter: (ScanFilterMode) -> Unit,
    onApplyToAll: () -> Unit
) {
    val s = LocalAppStrings.current
    var filterThumbs by remember(activePage.id, activePage.corners, activePage.rotationDeg) {
        mutableStateOf<Map<ScanFilterMode, Bitmap>>(emptyMap())
    }

    LaunchedEffect(activePage.id, activePage.corners, activePage.rotationDeg) {
        filterThumbs = withContext(Dispatchers.IO) {
            runCatching {
                val base = ScanImageEngine.renderBaseCroppedThumbnail(activePage, 190)
                val map = LinkedHashMap<ScanFilterMode, Bitmap>()
                ScanFilterMode.entries.forEach { mode ->
                    map[mode] = ScanImageEngine.renderFilterChipThumbnail(base, mode)
                }
                base.recycle()
                map
            }.getOrDefault(emptyMap())
        }
    }

    val filterList = listOf(
        ScanFilterMode.MAGIC_CLEAN to s.filterAutoClean,
        ScanFilterMode.SUPER_SHARP to s.filterSuperSharp,
        ScanFilterMode.VIVID_COLOR to s.filterVividColor,
        ScanFilterMode.RICH_COLOR to s.filterRichColor,
        ScanFilterMode.ORIGINAL to s.filterOriginal,
        ScanFilterMode.CRISP_BW to s.filterCrispBw,
        ScanFilterMode.GRAYSCALE_HD to s.filterGrayscale
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF171A1F))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            filterList.forEach { (mode, label) ->
                val isSelected = activePage.filter == mode
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectFilter(mode) }
                        .padding(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 62.dp, height = 78.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) AdobeCyan else Color.Gray.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(8.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        filterThumbs[mode]?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = label,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = label,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) AdobeCyan else Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        if (pageCount > 1) {
            TextButton(
                onClick = onApplyToAll,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = AdobeCyan, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(s.applyFilterToAll, color = AdobeCyan, fontSize = 12.sp)
            }
        }
    }
}

/**
 * Live Camera Scanner Dialog (kept rock-solid with auto-edge cyan overlay + full-sensor capture):
 * Now transitions AUTOMATICALLY into AdobeScanPostCaptureStudio right after capturing (like 00:08 -> 00:12 in video!),
 * with an optional Multi-Page toggle if the user wants to snap several pages in one burst!
 */
@Composable
fun AdobeScanLiveCameraDialog(
    scansDir: File,
    singleShotImmediateReturn: Boolean = true,
    onFinishBatch: (List<CapturedScanInput>) -> Unit,
    onPickGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val capturedBatch = remember { mutableStateListOf<CapturedScanInput>() }
    var torchEnabled by remember { mutableStateOf(false) }
    var autoCaptureEnabled by remember { mutableStateOf(true) }
    var autoReturnMode by remember { mutableStateOf(singleShotImmediateReturn) }
    var sensorResolutionText by remember { mutableStateOf("Max MP") }
    var isCapturing by remember { mutableStateOf(false) }
    var lastCapturedToast by remember { mutableStateOf<String?>(null) }

    var liveQuad by remember { mutableStateOf<List<NormalizedPoint>?>(null) }
    var steadyAnchorQuad by remember { mutableStateOf<List<NormalizedPoint>?>(null) }
    var steadySinceMs by remember { mutableLongStateOf(0L) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var cooldownUntilMs by remember { mutableLongStateOf(0L) }
    val quadTracker = remember { com.omer.pdf.engine.LiveQuadTracker() }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    val imageCapture = remember {
        val selector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
            .build()
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setJpegQuality(100)
            .setTargetRotation(Surface.ROTATION_0)
            .setResolutionSelector(selector)
            .build()
    }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FIT_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    var cameraControlRef by remember { mutableStateOf<androidx.camera.core.CameraControl?>(null) }

    fun triggerShutter(cornersSnapshot: List<NormalizedPoint>?) {
        if (isCapturing) return
        isCapturing = true
        holdProgress = 0f
        steadySinceMs = 0L

        val photoFile = File(scansDir, "cam_${System.nanoTime()}.jpg")
        val outOpts = ImageCapture.OutputFileOptions.Builder(photoFile).build()
        imageCapture.targetRotation = Surface.ROTATION_0
        imageCapture.takePicture(
            outOpts,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val item = CapturedScanInput(
                        uri = Uri.fromFile(photoFile),
                        liveDetectedCorners = cornersSnapshot,
                        fromUprightCamera = true
                    )
                    capturedBatch.add(item)
                    isCapturing = false

                    // Exact video flow (00:08 -> 00:09): jump immediately to Post-Capture Studio!
                    if (autoReturnMode) {
                        onFinishBatch(capturedBatch.toList())
                    } else {
                        lastCapturedToast = s.scanStatusCaptured(capturedBatch.size)
                        cooldownUntilMs = System.currentTimeMillis() + 1800L
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                }
            }
        )
    }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val mainExec = ContextCompat.getMainExecutor(context)

        future.addListener({
            runCatching {
                val provider = future.get()
                val previewSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()
                val preview = Preview.Builder()
                    .setTargetRotation(Surface.ROTATION_0)
                    .setResolutionSelector(previewSelector)
                    .build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }

                val analysisSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()
                val imageAnalysis = ImageAnalysis.Builder()
                    .setTargetRotation(Surface.ROTATION_0)
                    .setResolutionSelector(analysisSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                imageAnalysis.setAnalyzer(analysisExecutor) { proxy ->
                    try {
                        // Detection + temporal stabilization both run on the single analysis thread
                        val prior = quadTracker.current
                        val raw = DocumentEdgeDetector.detectFromImageProxy(
                            proxy,
                            prior = prior,
                            // Hysteresis: easier to keep an already-tracked page than to "find" a new one
                            minScore = if (prior != null) 0.98f else 1.22f
                        )
                        val stable = quadTracker.update(raw)
                        mainExec.execute {
                            val now = System.currentTimeMillis()
                            liveQuad = stable
                            if (stable != null) {
                                if (autoCaptureEnabled && !isCapturing && now > cooldownUntilMs) {
                                    val delta = DocumentEdgeDetector.maxCornerDelta(steadyAnchorQuad, stable)
                                    if (steadyAnchorQuad == null || delta > 0.02f) {
                                        steadyAnchorQuad = stable
                                        steadySinceMs = now
                                        holdProgress = 0.08f
                                    } else {
                                        val elapsed = (now - steadySinceMs).coerceAtLeast(0L)
                                        holdProgress = (elapsed / 1100f).coerceIn(0f, 1f)
                                        if (elapsed >= 1100L) {
                                            triggerShutter(stable)
                                        }
                                    }
                                } else {
                                    holdProgress = 0f
                                }
                            } else {
                                steadyAnchorQuad = null
                                steadySinceMs = 0L
                                holdProgress = 0f
                            }
                        }
                    } catch (_: Throwable) {
                        // Never let a bad frame kill the analyzer thread
                    } finally {
                        proxy.close()
                    }
                }

                provider.unbindAll()
                val cam = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageAnalysis,
                    imageCapture
                )
                cameraControlRef = cam.cameraControl
                imageCapture.resolutionInfo?.resolution?.let { sz ->
                    val mp = (sz.width.toLong() * sz.height.toLong()) / 1_000_000.0
                    sensorResolutionText = String.format(java.util.Locale.US, "\u200E%.1f MP", mp)
                }
            }
        }, mainExec)

        onDispose {
            runCatching { future.get().unbindAll() }
            analysisExecutor.shutdown()
        }
    }

    Dialog(
        onDismissRequest = {
            if (capturedBatch.isNotEmpty()) onFinishBatch(capturedBatch.toList()) else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B0D10)),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar: Home/Close | Sensor MP | Flash
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (capturedBatch.isNotEmpty()) onFinishBatch(capturedBatch.toList()) else onDismiss()
                    },
                    modifier = Modifier.background(Color.White.copy(alpha = 0.12f), CircleShape)
                ) {
                    Icon(Icons.Default.Home, contentDescription = null, tint = Color.White)
                }

                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = s.cameraMaxResBadge(sensorResolutionText),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                IconButton(
                    onClick = {
                        torchEnabled = !torchEnabled
                        cameraControlRef?.enableTorch(torchEnabled)
                    },
                    modifier = Modifier.background(Color.White.copy(alpha = 0.12f), CircleShape)
                ) {
                    Icon(
                        if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = null,
                        tint = if (torchEnabled) Color.Yellow else Color.White
                    )
                }
            }

            // Center 3:4 Viewfinder + Cyan Auto-Edge Polygon + Center Floating Pill (00:05 - 00:08)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(14.dp))
                            .pointerInput(Unit) {
                                detectTapGestures { tap ->
                                    val factory = previewView.meteringPointFactory
                                    val pt = factory.createPoint(tap.x, tap.y)
                                    cameraControlRef?.startFocusAndMetering(
                                        FocusMeteringAction.Builder(pt).build()
                                    )
                                }
                            }
                    ) {
                        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val quad = liveQuad
                            if (quad != null && quad.size == 4) {
                                val p0 = Offset(quad[0].x * size.width, quad[0].y * size.height)
                                val p1 = Offset(quad[1].x * size.width, quad[1].y * size.height)
                                val p2 = Offset(quad[2].x * size.width, quad[2].y * size.height)
                                val p3 = Offset(quad[3].x * size.width, quad[3].y * size.height)

                                val path = Path().apply {
                                    moveTo(p0.x, p0.y)
                                    lineTo(p1.x, p1.y)
                                    lineTo(p2.x, p2.y)
                                    lineTo(p3.x, p3.y)
                                    close()
                                }
                                drawPath(path, color = AdobeCyanFill)
                                drawPath(
                                    path,
                                    color = AdobeCyan,
                                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                listOf(p0, p1, p2, p3).forEach { pt ->
                                    drawCircle(Color.White, radius = 16f, center = pt)
                                    drawCircle(AdobeCyan, radius = 11.5f, center = pt)
                                }
                            }
                        }

                        // Center Translucent Status Pill ("Looking for document" / "Capturing... hold steady" like 00:05-00:08)
                        val statusText = when {
                            System.currentTimeMillis() < cooldownUntilMs && lastCapturedToast != null -> lastCapturedToast!!
                            liveQuad != null && autoCaptureEnabled -> s.scanStatusHoldSteady
                            else -> s.scanStatusLooking
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.68f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Text(
                                text = statusText,
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Camera Deck (00:04 - 00:08)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = if (autoCaptureEnabled) AdobeBlue else Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable {
                            autoCaptureEnabled = !autoCaptureEnabled
                            holdProgress = 0f
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Text(
                                text = if (autoCaptureEnabled) s.autoCaptureOn else s.autoCaptureManual,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        color = if (!autoReturnMode) AdobeBlue else Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable { autoReturnMode = !autoReturnMode }
                    ) {
                        Text(
                            text = if (autoReturnMode) s.singleAutoJumpToggle else s.batchModeToggle,
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPickGallery,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.White.copy(alpha = 0.14f), CircleShape)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White)
                    }

                    // Shutter Ring
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clickable(enabled = !isCapturing) { triggerShutter(liveQuad) },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(color = Color.White, style = Stroke(width = 6f))
                            if (holdProgress > 0.02f) {
                                drawArc(
                                    color = AdobeCyan,
                                    startAngle = -90f,
                                    sweepAngle = 360f * holdProgress,
                                    useCenter = false,
                                    style = Stroke(width = 8f, cap = StrokeCap.Round)
                                )
                            }
                            drawCircle(
                                color = if (liveQuad != null) AdobeCyan else Color.White.copy(alpha = 0.85f),
                                radius = size.minDimension * 0.36f
                            )
                        }
                    }

                    if (capturedBatch.isNotEmpty()) {
                        Button(
                            onClick = { onFinishBatch(capturedBatch.toList()) },
                            colors = ButtonDefaults.buttonColors(containerColor = AdobeBlue),
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = s.continueToReviewBtn(capturedBatch.size),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        }
                    } else {
                        Spacer(Modifier.width(48.dp))
                    }
                }
            }
        }
    }
}

/**
 * 4-Corner Perspective Cropper WITH Live Magnifier Loupe.
 */
@Composable
private fun AdobeMagnifierCropDialog(
    page: ScannedPageModel,
    onApply: (List<NormalizedPoint>?) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    var rawBmp by remember(page.rawFilePath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(page.rawFilePath) {
        rawBmp = withContext(Dispatchers.IO) {
            val rawOnly = page.copy(corners = null, filter = ScanFilterMode.ORIGINAL, rotationDeg = 0)
            runCatching { ScanImageEngine.renderPreview(rawOnly, 1360) }.getOrNull()
        }
    }

    val corners = remember(page) {
        val initial = page.corners ?: listOf(
            NormalizedPoint(0.05f, 0.05f),
            NormalizedPoint(0.95f, 0.05f),
            NormalizedPoint(0.95f, 0.95f),
            NormalizedPoint(0.05f, 0.95f)
        )
        mutableStateListOf(initial[0], initial[1], initial[2], initial[3])
    }

    var activeCorner by remember { mutableIntStateOf(-1) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioDarkChrome)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(s.cropPerspective, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    rawBmp?.let { bmp ->
                        val ratio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                        var boxSize by remember { mutableStateOf(IntSize.Zero) }

                        Box(
                            modifier = Modifier
                                .aspectRatio(ratio, matchHeightConstraintsFirst = ratio < 0.75f)
                                .onSizeChanged { boxSize = it }
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            if (boxSize.width <= 0 || boxSize.height <= 0) return@detectDragGestures
                                            var bestIdx = -1
                                            var bestDist = Float.MAX_VALUE
                                            corners.forEachIndexed { idx, pt ->
                                                val px = pt.x * boxSize.width
                                                val py = pt.y * boxSize.height
                                                val d = hypot(px - offset.x, py - offset.y)
                                                if (d < bestDist) {
                                                    bestDist = d
                                                    bestIdx = idx
                                                }
                                            }
                                            activeCorner = if (bestDist < 160f) bestIdx else -1
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val idx = activeCorner
                                            if (idx in 0..3 && boxSize.width > 0 && boxSize.height > 0) {
                                                val cur = corners[idx]
                                                val nx = (cur.x + dragAmount.x / boxSize.width).coerceIn(0.005f, 0.995f)
                                                val ny = (cur.y + dragAmount.y / boxSize.height).coerceIn(0.005f, 0.995f)
                                                corners[idx] = NormalizedPoint(nx, ny)
                                            }
                                        },
                                        onDragEnd = { activeCorner = -1 }
                                    )
                                }
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.FillBounds
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val p0 = Offset(corners[0].x * size.width, corners[0].y * size.height)
                                val p1 = Offset(corners[1].x * size.width, corners[1].y * size.height)
                                val p2 = Offset(corners[2].x * size.width, corners[2].y * size.height)
                                val p3 = Offset(corners[3].x * size.width, corners[3].y * size.height)

                                val quad = Path().apply {
                                    moveTo(p0.x, p0.y)
                                    lineTo(p1.x, p1.y)
                                    lineTo(p2.x, p2.y)
                                    lineTo(p3.x, p3.y)
                                    close()
                                }
                                drawPath(quad, color = AdobeCyanFill)
                                drawPath(quad, color = AdobeCyan, style = Stroke(width = 5.5f))

                                listOf(p0, p1, p2, p3).forEachIndexed { i, pt ->
                                    drawCircle(Color.White, radius = if (i == activeCorner) 28f else 22f, center = pt)
                                    drawCircle(AdobeCyan, radius = if (i == activeCorner) 20f else 15f, center = pt)
                                }
                            }
                        }

                        if (activeCorner in 0..3) {
                            val pt = corners[activeCorner]
                            val placeRight = pt.x < 0.5f
                            Box(
                                modifier = Modifier
                                    .align(if (placeRight) Alignment.TopEnd else Alignment.TopStart)
                                    .padding(8.dp)
                                    .size(116.dp)
                                    .clip(CircleShape)
                                    .border(3.dp, AdobeCyan, CircleShape)
                                    .background(Color.Black)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val patchRadiusPx = (minOf(bmp.width, bmp.height) * 0.08f).roundToInt().coerceAtLeast(24)
                                    val cx = (pt.x * bmp.width).roundToInt()
                                    val cy = (pt.y * bmp.height).roundToInt()
                                    val srcLeft = (cx - patchRadiusPx).coerceIn(0, (bmp.width - 2 * patchRadiusPx).coerceAtLeast(0))
                                    val srcTop = (cy - patchRadiusPx).coerceIn(0, (bmp.height - 2 * patchRadiusPx).coerceAtLeast(0))
                                    val srcW = (2 * patchRadiusPx).coerceAtMost(bmp.width - srcLeft)
                                    val srcH = (2 * patchRadiusPx).coerceAtMost(bmp.height - srcTop)

                                    drawImage(
                                        image = bmp.asImageBitmap(),
                                        srcOffset = IntOffset(srcLeft, srcTop),
                                        srcSize = IntSize(srcW, srcH),
                                        dstOffset = IntOffset.Zero,
                                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                                    )
                                    val midX = size.width / 2f
                                    val midY = size.height / 2f
                                    drawLine(AdobeCyan, Offset(midX - 24f, midY), Offset(midX + 24f, midY), strokeWidth = 3.5f)
                                    drawLine(AdobeCyan, Offset(midX, midY - 24f), Offset(midX, midY + 24f), strokeWidth = 3.5f)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        rawBmp?.let { bmp ->
                            DocumentEdgeDetector.detectFromBitmap(bmp)?.let { detected ->
                                for (i in 0..3) corners[i] = detected[i]
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AdobeCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.autoDetectEdgesBtn, color = Color.White, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = { onApply(null) },
                    modifier = Modifier.weight(0.9f)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.fullImageNoCrop, color = Color.White, fontSize = 12.sp)
                }

                Button(
                    onClick = { onApply(DocumentEdgeDetector.orderCorners(corners.toList())) },
                    colors = ButtonDefaults.buttonColors(containerColor = AdobeBlue),
                    modifier = Modifier.weight(1.1f)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(4.dp))
                    Text(s.applyCrop, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
            }
        }
    }
}
