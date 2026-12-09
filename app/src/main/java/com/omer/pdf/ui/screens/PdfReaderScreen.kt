package com.omer.pdf.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.FloatExponentialDecaySpec
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SouthEast
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.omer.pdf.data.PageLayoutMode
import com.omer.pdf.data.ReadingMode
import com.omer.pdf.data.SavedSignatureItem
import com.omer.pdf.engine.MediaStoreHelper
import com.omer.pdf.engine.NormalizedPoint
import com.omer.pdf.engine.OutlineEntry
import com.omer.pdf.engine.PageAnnotation
import com.omer.pdf.engine.PdfAnnotKind
import com.omer.pdf.engine.PdfEngine
import com.omer.pdf.engine.PdfRenderSession
import com.omer.pdf.engine.PageTextLayout
import com.omer.pdf.engine.SearchHit
import com.omer.pdf.ui.AppUiState
import com.omer.pdf.ui.MainViewModel
import com.omer.pdf.ui.i18n.LocalAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ActiveAnnotTool {
    NONE, PEN, HIGHLIGHT, RECT, ARROW, TEXT, NOTE, SIGNATURE, ERASER
}

/** Text selected on one page: an inclusive glyph range in reading order. */
private data class TextSelection(
    val pageIndex: Int,
    val layout: PageTextLayout,
    val start: Int,
    val end: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    filePath: String,
    password: String?,
    uiState: AppUiState,
    vm: MainViewModel
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pdfFile = remember(filePath) { File(filePath) }

    var sessionVersion by remember { mutableIntStateOf(0) }
    var isSavingAnnotations by remember { mutableStateOf(false) }
    var session by remember { mutableStateOf<PdfRenderSession?>(null) }

    var openError by remember(filePath) { mutableStateOf<Throwable?>(null) }
    DisposableEffect(filePath, sessionVersion) {
        val opened = runCatching { PdfRenderSession.open(context, pdfFile, password) }
            .onFailure { openError = it }
            .getOrNull()
        session = opened
        onDispose { opened?.close() }
    }

    val activeSession = session
    if (activeSession == null) {
        // Corrupt / unreadable file: tell the user and go back instead of a frozen blank screen
        LaunchedEffect(openError) {
            openError?.let { err ->
                vm.reportError(err)
                vm.closeReaderWithoutSaving()
            }
        }
        BackHandler { vm.closeReaderWithoutSaving() }
        return
    }

    val initialPage = remember(filePath) {
        val recent = vm.repo.loadRecent().find { it.path == filePath }
        if (uiState.rememberLastPosition && recent != null) {
            recent.lastPage.coerceIn(0, (activeSession.pageCount - 1).coerceAtLeast(0))
        } else 0
    }

    var readingMode by remember { mutableStateOf(uiState.defaultReadingMode) }
    var layoutMode by remember { mutableStateOf(PageLayoutMode.CONTINUOUS) }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { activeSession.pageCount })

    val currentPage by remember {
        derivedStateOf {
            if (layoutMode == PageLayoutMode.CONTINUOUS) listState.firstVisibleItemIndex else pagerState.currentPage
        }
    }

    fun jumpToPage(page: Int) {
        val target = page.coerceIn(0, (activeSession.pageCount - 1).coerceAtLeast(0))
        scope.launch {
            if (layoutMode == PageLayoutMode.CONTINUOUS) listState.scrollToItem(target)
            else pagerState.scrollToPage(target)
        }
    }

    // Zoom & Pan State (100% to 500%). screen = content * zoomScale + panOffset
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var viewerSize by remember { mutableStateOf(IntSize.Zero) }
    val viewerCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }

    fun clampPan(o: Offset, sc: Float): Offset {
        val w = viewerSize.width.toFloat()
        val h = viewerSize.height.toFloat()
        return Offset(o.x.coerceIn(w - w * sc, 0f), o.y.coerceIn(h - h * sc, 0f))
    }

    var flingJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    // True once the current finger moved past touch slop: a drag must never turn into a long-press selection
    val fingerMoved = remember { booleanArrayOf(false) }

    /** Moves a zoomed page with the finger. Vertical movement past the zoom edges scrolls the list. */
    fun panBy(d: Offset) {
        val target = panOffset + d
        val clamped = clampPan(target, zoomScale)
        panOffset = clamped
        val leftoverY = target.y - clamped.y
        if (leftoverY != 0f && layoutMode == PageLayoutMode.CONTINUOUS) {
            // finger up (negative) -> scroll forward; list works in un-zoomed units
            listState.dispatchRawDelta(-leftoverY / zoomScale)
        }
    }

    /** Zooms by [factor] keeping the point [focus] (viewer coordinates) under the fingers. */
    fun zoomAround(focus: Offset, factor: Float, pan: Offset = Offset.Zero) {
        val old = zoomScale
        val new = (old * factor).coerceIn(1f, 5f)
        val real = new / old
        val o = (panOffset - focus) * real + focus + pan
        zoomScale = new
        panOffset = if (new <= 1.001f) Offset.Zero else clampPan(o, new)
    }

    // Text selection (long-press on a word, then drag the handles)
    var textSel by remember { mutableStateOf<TextSelection?>(null) }
    var handleDragActive by remember { mutableStateOf(false) }
    val textLayoutCache = remember(filePath, sessionVersion) { mutableMapOf<Int, PageTextLayout>() }
    val haptics = LocalHapticFeedback.current

    // Search State
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchHits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var searchIdx by remember { mutableIntStateOf(0) }

    // Outline & User Bookmarks Sheet
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var outlineEntries by remember { mutableStateOf<List<OutlineEntry>>(emptyList()) }
    var bookmarksRefreshTick by remember { mutableIntStateOf(0) }
    val userBookmarks = remember(filePath, bookmarksRefreshTick) {
        vm.repo.getBookmarks(filePath)
    }

    LaunchedEffect(filePath, sessionVersion) {
        outlineEntries = withContext(Dispatchers.IO) {
            runCatching { PdfEngine.readOutline(pdfFile, password) }.getOrDefault(emptyList())
        }
    }

    // Annotations + Undo/Redo Stacks
    val annotations = remember { mutableStateListOf<PageAnnotation>() }
    val undoStack = remember { mutableStateListOf<List<PageAnnotation>>() }
    val redoStack = remember { mutableStateListOf<List<PageAnnotation>>() }

    fun pushUndoCheckpoint() {
        undoStack.add(annotations.toList())
        if (undoStack.size > 40) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.add(annotations.toList())
        val prev = undoStack.removeAt(undoStack.lastIndex)
        annotations.clear()
        annotations.addAll(prev)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.add(annotations.toList())
        val next = redoStack.removeAt(redoStack.lastIndex)
        annotations.clear()
        annotations.addAll(next)
    }

    var showAnnotBar by remember(uiState.openReaderInSignMode) { mutableStateOf(uiState.openReaderInSignMode) }
    var activeTool by remember { mutableStateOf(ActiveAnnotTool.NONE) }
    var activeColor by remember { mutableIntStateOf(0xFFE53935.toInt()) }
    var pendingTextTap by remember { mutableStateOf<Pair<Int, NormalizedPoint>?>(null) }
    var pendingTextIsNote by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var selectedSignaturePath by remember { mutableStateOf<String?>(null) }

    var showReadingModeMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    BackHandler {
        vm.closeReader(currentPage, activeSession.pageCount)
    }

    LaunchedEffect(activeTool) {
        if (activeTool != ActiveAnnotTool.NONE) textSel = null
    }

    fun onLongPressText(pageIdx: Int, pt: NormalizedPoint) {
        if (fingerMoved[0]) return
        scope.launch {
            val layout = textLayoutCache[pageIdx] ?: withContext(Dispatchers.IO) {
                runCatching { PageTextLayout.extract(pdfFile, password, pageIdx) }.getOrNull()
            }?.also { textLayoutCache[pageIdx] = it }
            if (layout == null || layout.isEmpty) {
                vm.showToast(s.noSelectableText)
                return@launch
            }
            val idx = layout.nearestGlyph(pt.x, pt.y) ?: return@launch
            val (a, b) = layout.wordRange(idx)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            textSel = TextSelection(pageIdx, layout, a, b)
        }
    }

    fun copySelection() {
        val sel = textSel ?: return
        val txt = sel.layout.textOf(sel.start, sel.end)
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("PDF Text", txt))
        vm.showToast(s.textCopied)
        textSel = null
    }

    fun onDoubleTapZoom(pageCoords: LayoutCoordinates?, local: Offset) {
        if (zoomScale > 1.05f) {
            zoomScale = 1f
            panOffset = Offset.Zero
            return
        }
        val vc = viewerCoords[0]
        val focus = if (vc != null && pageCoords != null && vc.isAttached && pageCoords.isAttached) {
            runCatching { vc.localPositionOf(pageCoords, local) }.getOrNull()
        } else null
        zoomAround(focus ?: Offset(viewerSize.width / 2f, viewerSize.height / 2f), 2.5f)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // ==================== Reader Top Toolbar ====================
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { vm.closeReader(currentPage, activeSession.pageCount) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pdfFile.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = s.pageCounter(currentPage + 1, activeSession.pageCount),
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Reading Mode (Normal / Smart Dark / Sepia)
                Box {
                    IconButton(onClick = { showReadingModeMenu = true }) {
                        Icon(Icons.Default.DarkMode, contentDescription = s.readingModeTitle)
                    }
                    DropdownMenu(expanded = showReadingModeMenu, onDismissRequest = { showReadingModeMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(s.modeNormal) },
                            onClick = { readingMode = ReadingMode.NORMAL; showReadingModeMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text(s.modeSmartDark) },
                            onClick = { readingMode = ReadingMode.SMART_DARK; showReadingModeMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text(s.modeSepia) },
                            onClick = { readingMode = ReadingMode.SEPIA; showReadingModeMenu = false }
                        )
                    }
                }

                IconButton(onClick = { showSearch = !showSearch }) {
                    Icon(Icons.Default.Search, contentDescription = null)
                }

                IconButton(onClick = {
                    showAnnotBar = !showAnnotBar
                    if (!showAnnotBar) activeTool = ActiveAnnotTool.NONE
                }) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = s.annotateToggle,
                        tint = if (showAnnotBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(onClick = { showBookmarksSheet = true }) {
                    Icon(Icons.Default.Bookmarks, contentDescription = s.bookmarksAndOutline)
                }

                if (annotations.isNotEmpty()) {
                    IconButton(enabled = !isSavingAnnotations, onClick = {
                        if (isSavingAnnotations) return@IconButton
                        isSavingAnnotations = true
                        val snapshot = annotations.toList()
                        scope.launch {
                            try {
                                val copiedToDownloads = withContext(Dispatchers.IO) {
                                    // Written to a temp file then swapped in -> the open document is never corrupted
                                    PdfEngine.saveAnnotationsIntoPdf(pdfFile, password, snapshot, pdfFile)
                                    vm.repo.getThumbnailFile(pdfFile.absolutePath).delete()
                                    MediaStoreHelper.tryExportPdfToDownloads(context, pdfFile, pdfFile.name)
                                }
                                annotations.clear()
                                undoStack.clear()
                                redoStack.clear()
                                sessionVersion++
                                vm.showToast(if (copiedToDownloads) s.savedSuccessfully else vm.downloadsCopyFailedMessage())
                            } catch (t: Throwable) {
                                // Annotations are kept on screen so nothing is lost; user can retry
                                vm.reportError(t)
                            } finally {
                                isSavingAnnotations = false
                            }
                        }
                    }) {
                        Icon(Icons.Default.Save, contentDescription = s.saveChanges, tint = MaterialTheme.colorScheme.primary)
                    }
                }

                // More Menu (Layout, Copy Page Text, Print, Share)
                Box {
                    IconButton(onClick = { showMoreMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = null)
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    if (layoutMode == PageLayoutMode.CONTINUOUS) Icons.Default.ViewCarousel else Icons.Default.ViewAgenda,
                                    contentDescription = null
                                )
                            },
                            text = {
                                Text(if (layoutMode == PageLayoutMode.CONTINUOUS) s.layoutSinglePage else s.layoutContinuous)
                            },
                            onClick = {
                                showMoreMenu = false
                                val pg = currentPage
                                layoutMode = if (layoutMode == PageLayoutMode.CONTINUOUS) PageLayoutMode.SINGLE_PAGE else PageLayoutMode.CONTINUOUS
                                jumpToPage(pg)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                            text = { Text(s.copyPageText) },
                            onClick = {
                                showMoreMenu = false
                                scope.launch {
                                    val txt = withContext(Dispatchers.IO) {
                                        runCatching { PdfEngine.extractPageText(pdfFile, password, currentPage) }.getOrDefault("")
                                    }
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cb.setPrimaryClip(ClipData.newPlainText("PDF Text", txt))
                                    vm.showToast(s.textCopied)
                                }
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
                            text = { Text(s.printPdf) },
                            onClick = {
                                showMoreMenu = false
                                PdfEngine.printPdf(context, pdfFile, pdfFile.name)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            text = { Text(s.share) },
                            onClick = {
                                showMoreMenu = false
                                MediaStoreHelper.shareFile(context, pdfFile)
                            }
                        )
                    }
                }
            }
        }

        // ==================== Search Bar ====================
        if (showSearch) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { q ->
                            searchQuery = q
                            scope.launch {
                                val hits = withContext(Dispatchers.IO) {
                                    if (q.trim().length < 2) emptyList()
                                    else runCatching { PdfEngine.searchDocument(pdfFile, password, q) }.getOrDefault(emptyList())
                                }
                                searchHits = hits
                                searchIdx = 0
                                hits.firstOrNull()?.let { jumpToPage(it.pageIndex) }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text(s.searchInDocHint, fontSize = 13.sp) }
                    )
                    Text(
                        text = if (searchHits.isEmpty()) s.noMatches else s.searchMatches(searchIdx + 1, searchHits.size),
                        fontSize = 12.sp
                    )
                    IconButton(
                        enabled = searchHits.isNotEmpty(),
                        onClick = {
                            searchIdx = (searchIdx - 1 + searchHits.size) % searchHits.size
                            jumpToPage(searchHits[searchIdx].pageIndex)
                        }
                    ) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = null) }
                    IconButton(
                        enabled = searchHits.isNotEmpty(),
                        onClick = {
                            searchIdx = (searchIdx + 1) % searchHits.size
                            jumpToPage(searchHits[searchIdx].pageIndex)
                        }
                    ) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null) }
                    IconButton(onClick = { showSearch = false }) {
                        Icon(Icons.Default.Close, contentDescription = null)
                    }
                }
            }
        }

        // ==================== Annotation & Quick Signing Toolbar ====================
        if (showAnnotBar) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = activeTool == ActiveAnnotTool.PEN,
                            onClick = { activeTool = if (activeTool == ActiveAnnotTool.PEN) ActiveAnnotTool.NONE else ActiveAnnotTool.PEN },
                            leadingIcon = { Icon(Icons.Default.Brush, null, Modifier.size(16.dp)) },
                            label = { Text(s.toolPen) }
                        )
                        FilterChip(
                            selected = activeTool == ActiveAnnotTool.HIGHLIGHT,
                            onClick = {
                                activeColor = 0xFFFFD400.toInt()
                                activeTool = if (activeTool == ActiveAnnotTool.HIGHLIGHT) ActiveAnnotTool.NONE else ActiveAnnotTool.HIGHLIGHT
                            },
                            leadingIcon = { Icon(Icons.Default.Highlight, null, Modifier.size(16.dp)) },
                            label = { Text(s.toolHighlight) }
                        )
                        FilterChip(
                            selected = activeTool == ActiveAnnotTool.TEXT,
                            onClick = { activeTool = if (activeTool == ActiveAnnotTool.TEXT) ActiveAnnotTool.NONE else ActiveAnnotTool.TEXT },
                            leadingIcon = { Icon(Icons.Default.TextFields, null, Modifier.size(16.dp)) },
                            label = { Text(s.toolText) }
                        )
                        FilterChip(
                            selected = activeTool == ActiveAnnotTool.SIGNATURE,
                            onClick = { showSignatureDialog = true },
                            leadingIcon = { Icon(Icons.Default.Draw, null, Modifier.size(16.dp)) },
                            label = { Text(s.toolSignature) }
                        )
                        FilterChip(
                            selected = activeTool == ActiveAnnotTool.RECT,
                            onClick = { activeTool = if (activeTool == ActiveAnnotTool.RECT) ActiveAnnotTool.NONE else ActiveAnnotTool.RECT },
                            leadingIcon = { Icon(Icons.Default.CropSquare, null, Modifier.size(16.dp)) },
                            label = { Text(s.toolRect) }
                        )
                        FilterChip(
                            selected = activeTool == ActiveAnnotTool.ARROW,
                            onClick = { activeTool = if (activeTool == ActiveAnnotTool.ARROW) ActiveAnnotTool.NONE else ActiveAnnotTool.ARROW },
                            leadingIcon = { Icon(Icons.Default.SouthEast, null, Modifier.size(16.dp)) },
                            label = { Text(s.toolArrow) }
                        )
                        FilterChip(
                            selected = activeTool == ActiveAnnotTool.NOTE,
                            onClick = { activeTool = if (activeTool == ActiveAnnotTool.NOTE) ActiveAnnotTool.NONE else ActiveAnnotTool.NOTE },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, null, Modifier.size(16.dp)) },
                            label = { Text(s.toolNote) }
                        )
                        FilterChip(
                            selected = activeTool == ActiveAnnotTool.ERASER,
                            onClick = { activeTool = if (activeTool == ActiveAnnotTool.ERASER) ActiveAnnotTool.NONE else ActiveAnnotTool.ERASER },
                            leadingIcon = { Icon(Icons.Default.Delete, null, Modifier.size(16.dp)) },
                            label = { Text(s.toolEraser) }
                        )
                    }

                    // Color Palette + Undo / Redo + Save Button
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val palette = listOf(
                                0xFFE53935.toInt(),
                                0xFF1E88E5.toInt(),
                                0xFF2E7D32.toInt(),
                                0xFFFFD400.toInt(),
                                0xFF111111.toInt()
                            )
                            palette.forEach { c ->
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color(c))
                                        .border(
                                            width = if (activeColor == c) 2.5.dp else 1.dp,
                                            color = if (activeColor == c) Color.White else Color.Gray,
                                            shape = CircleShape
                                        )
                                        .clickable { activeColor = c }
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(enabled = undoStack.isNotEmpty(), onClick = { undo() }) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = s.undo)
                            }
                            IconButton(enabled = redoStack.isNotEmpty(), onClick = { redo() }) {
                                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = s.redo)
                            }
                        }
                    }
                }
            }
        }

        // ==================== PDF Document Canvas (Always LTR, Un-Mirrored!) ====================
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val viewerBg = when (readingMode) {
                ReadingMode.SMART_DARK -> Color(0xFF121417)
                ReadingMode.SEPIA -> Color(0xFFE6DCC8)
                ReadingMode.NORMAL -> Color(0xFF262A30)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(viewerBg)
                    .clipToBounds()
                    .onSizeChanged { viewerSize = it }
                    .onGloballyPositioned { viewerCoords[0] = it }
            ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Pinch-zoom is read BEFORE the list sees the fingers, so two-finger zoom never
                    // turns into a scroll, and the page zooms around the point between the fingers.
                    .pointerInput(layoutMode) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            flingJob?.cancel()
                            fingerMoved[0] = false
                            // One finger on a zoomed page moves the page freely (all directions);
                            // when the zoomed view reaches its top/bottom edge the list scrolls on.
                            var oneFingerTotal = Offset.Zero
                            var panning = false
                            var multiTouchSeen = false
                            val slop = viewConfiguration.touchSlop
                            val tracker = VelocityTracker()
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val pressed = event.changes.filter { it.pressed }
                                if (!fingerMoved[0]) {
                                    val c = event.changes.firstOrNull { it.id == firstDown.id }
                                    if (pressed.size >= 2 || (c != null && (c.position - firstDown.position).getDistance() > slop)) {
                                        fingerMoved[0] = true
                                    }
                                }
                                if (pressed.size >= 2) {
                                    multiTouchSeen = true
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    if (centroid.isSpecified && (zoom != 1f || pan != Offset.Zero)) {
                                        zoomAround(centroid, zoom, pan)
                                    }
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                } else if (pressed.size == 1 && zoomScale > 1.01f && !handleDragActive &&
                                    activeTool == ActiveAnnotTool.NONE
                                ) {
                                    val ch = pressed[0]
                                    val d = ch.positionChange()
                                    if (!panning) {
                                        oneFingerTotal += d
                                        // after a pinch the remaining finger pans right away
                                        if (multiTouchSeen || oneFingerTotal.getDistance() > slop) {
                                            panning = true
                                            tracker.resetTracking()
                                        }
                                    }
                                    if (panning) {
                                        tracker.addPosition(ch.uptimeMillis, ch.position)
                                        if (d != Offset.Zero) {
                                            panBy(d)
                                            ch.consume()
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })

                            if (panning && zoomScale > 1.01f) {
                                val v = tracker.calculateVelocity()
                                val vx = v.x
                                val vy = v.y
                                if (kotlin.math.abs(vx) + kotlin.math.abs(vy) > 300f) {
                                    flingJob = scope.launch {
                                        var last = 0f
                                        val speed = kotlin.math.hypot(vx, vy)
                                        val ux = vx / speed
                                        val uy = vy / speed
                                        animateDecay(0f, speed, FloatExponentialDecaySpec(frictionMultiplier = 1.6f)) { value, _ ->
                                            val step = value - last
                                            last = value
                                            panBy(Offset(ux * step, uy * step))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = panOffset.x
                        translationY = panOffset.y
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
            ) {
                if (layoutMode == PageLayoutMode.CONTINUOUS) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(activeSession.pageCount, key = { it }) { pageIdx ->
                            PdfPageItem(
                                session = activeSession,
                                pageIndex = pageIdx,
                                readingMode = readingMode,
                                zoomBoost = if (zoomScale > 1.4f) 2f else 1f,
                                uiScale = zoomScale,
                                selection = textSel?.takeIf { it.pageIndex == pageIdx },
                                onSelectionChange = { a, b -> textSel = textSel?.copy(start = a, end = b) },
                                onHandleDrag = { handleDragActive = it },
                                onLongPressText = { pt -> onLongPressText(pageIdx, pt) },
                                onTapPage = { textSel = null },
                                onDoubleTapAt = { coords, off -> onDoubleTapZoom(coords, off) },
                                pageAnnotations = annotations.filter { it.pageIndex == pageIdx },
                                activeTool = activeTool,
                                activeColor = activeColor,
                                selectedSignaturePath = selectedSignaturePath,
                                onAddAnnotation = { ann ->
                                    pushUndoCheckpoint()
                                    annotations.add(ann)
                                    if (ann.kind == PdfAnnotKind.SIGNATURE) activeTool = ActiveAnnotTool.NONE
                                },
                                onEraseAt = { pt ->
                                    val hit = annotations.lastOrNull { a ->
                                        a.pageIndex == pageIdx && isNearAnnotation(a, pt)
                                    }
                                    if (hit != null) {
                                        pushUndoCheckpoint()
                                        annotations.remove(hit)
                                    }
                                },
                                onRequestTextOrNote = { pt, isNote ->
                                    pendingTextTap = pageIdx to pt
                                    pendingTextIsNote = isNote
                                }
                            )
                        }
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = zoomScale <= 1.01f
                    ) { pageIdx ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            PdfPageItem(
                                session = activeSession,
                                pageIndex = pageIdx,
                                readingMode = readingMode,
                                zoomBoost = if (zoomScale > 1.4f) 2f else 1f,
                                uiScale = zoomScale,
                                selection = textSel?.takeIf { it.pageIndex == pageIdx },
                                onSelectionChange = { a, b -> textSel = textSel?.copy(start = a, end = b) },
                                onHandleDrag = { handleDragActive = it },
                                onLongPressText = { pt -> onLongPressText(pageIdx, pt) },
                                onTapPage = { textSel = null },
                                onDoubleTapAt = { coords, off -> onDoubleTapZoom(coords, off) },
                                pageAnnotations = annotations.filter { it.pageIndex == pageIdx },
                                activeTool = activeTool,
                                activeColor = activeColor,
                                selectedSignaturePath = selectedSignaturePath,
                                onAddAnnotation = { ann ->
                                    pushUndoCheckpoint()
                                    annotations.add(ann)
                                    if (ann.kind == PdfAnnotKind.SIGNATURE) activeTool = ActiveAnnotTool.NONE
                                },
                                onEraseAt = { pt ->
                                    val hit = annotations.lastOrNull { a ->
                                        a.pageIndex == pageIdx && isNearAnnotation(a, pt)
                                    }
                                    if (hit != null) {
                                        pushUndoCheckpoint()
                                        annotations.remove(hit)
                                    }
                                },
                                onRequestTextOrNote = { pt, isNote ->
                                    pendingTextTap = pageIdx to pt
                                    pendingTextIsNote = isNote
                                }
                            )
                        }
                    }
                }
            }

            // Floating bar for the selected text
            textSel?.let { sel ->
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp),
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { copySelection() }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.copyText)
                        }
                        TextButton(onClick = {
                            if (sel.layout.glyphs.isNotEmpty()) {
                                textSel = sel.copy(start = 0, end = sel.layout.glyphs.lastIndex)
                            }
                        }) {
                            Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.selectAllText)
                        }
                        IconButton(onClick = { textSel = null }) {
                            Icon(Icons.Default.Close, contentDescription = null)
                        }
                    }
                }
            }
            }
        }
    }

    // ==================== Text Box / Sticky Note Input Dialog ====================
    pendingTextTap?.let { (pageIdx, normPt) ->
        var inputText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingTextTap = null },
            title = { Text(if (pendingTextIsNote) s.addNoteDialogTitle else s.addTextDialogTitle) },
            text = {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(s.enterTextHint) },
                    minLines = 2
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (inputText.isNotBlank()) {
                        pushUndoCheckpoint()
                        annotations.add(
                            PageAnnotation(
                                pageIndex = pageIdx,
                                kind = if (pendingTextIsNote) PdfAnnotKind.NOTE else PdfAnnotKind.TEXT,
                                colorArgb = activeColor,
                                start = normPt,
                                end = NormalizedPoint((normPt.x + 0.42f).coerceAtMost(0.98f), (normPt.y + 0.08f).coerceAtMost(0.98f)),
                                text = inputText.trim()
                            )
                        )
                    }
                    pendingTextTap = null
                    activeTool = ActiveAnnotTool.NONE
                }) {
                    Text(s.ok)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextTap = null }) { Text(s.cancel) }
            }
        )
    }

    // ==================== Signature & Stamp Pad Dialog ====================
    if (showSignatureDialog) {
        SignatureManagerDialog(
            savedSignatures = uiState.signatures,
            onSaveNewPng = { bytes ->
                val saved = vm.saveSignaturePng(bytes)
                selectedSignaturePath = saved.pngPath
                activeTool = ActiveAnnotTool.SIGNATURE
                showSignatureDialog = false
            },
            onPickExisting = { item ->
                selectedSignaturePath = item.pngPath
                activeTool = ActiveAnnotTool.SIGNATURE
                showSignatureDialog = false
            },
            onDeleteExisting = { id -> vm.deleteSignature(id) },
            onDismiss = { showSignatureDialog = false }
        )
    }

    // ==================== Document Outline & User Bookmarks Bottom Sheet ====================
    if (showBookmarksSheet) {
        var tabIdx by remember { mutableIntStateOf(0) }
        var newBmTitle by remember(currentPage) { mutableStateOf("${s.pageProgress(currentPage + 1, activeSession.pageCount)}") }

        ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(s.bookmarksAndOutline, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                TabRow(selectedTabIndex = tabIdx) {
                    Tab(selected = tabIdx == 0, onClick = { tabIdx = 0 }, text = { Text(s.userBookmarksTab) })
                    Tab(selected = tabIdx == 1, onClick = { tabIdx = 1 }, text = { Text(s.docOutlineTab) })
                }

                if (tabIdx == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newBmTitle,
                            onValueChange = { newBmTitle = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text(s.bookmarkTitleHint) }
                        )
                        Button(onClick = {
                            vm.repo.addBookmark(filePath, currentPage, newBmTitle.ifBlank { "Page ${currentPage + 1}" })
                            bookmarksRefreshTick++
                        }) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                        }
                    }

                    if (userBookmarks.isEmpty()) {
                        Text(s.noBookmarks, modifier = Modifier.padding(vertical = 18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(modifier = Modifier.height(260.dp)) {
                            items(userBookmarks, key = { it.id }) { bm ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showBookmarksSheet = false
                                            jumpToPage(bm.pageIndex)
                                        }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.title, fontWeight = FontWeight.SemiBold)
                                        Text("P. ${bm.pageIndex + 1}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = {
                                        vm.repo.removeBookmark(bm.id)
                                        bookmarksRefreshTick++
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (outlineEntries.isEmpty()) {
                        Text(s.noOutline, modifier = Modifier.padding(vertical = 18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(modifier = Modifier.height(280.dp)) {
                            items(outlineEntries) { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = entry.pageIndex >= 0) {
                                            showBookmarksSheet = false
                                            jumpToPage(entry.pageIndex)
                                        }
                                        .padding(start = (entry.level * 14).dp, top = 10.dp, bottom = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(entry.title, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (entry.pageIndex >= 0) {
                                        Text("${entry.pageIndex + 1}", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PdfPageItem(
    session: PdfRenderSession,
    pageIndex: Int,
    readingMode: ReadingMode,
    zoomBoost: Float,
    uiScale: Float,
    selection: TextSelection?,
    onSelectionChange: (Int, Int) -> Unit,
    onHandleDrag: (Boolean) -> Unit,
    onLongPressText: (NormalizedPoint) -> Unit,
    onTapPage: () -> Unit,
    onDoubleTapAt: (LayoutCoordinates?, Offset) -> Unit,
    pageAnnotations: List<PageAnnotation>,
    activeTool: ActiveAnnotTool,
    activeColor: Int,
    selectedSignaturePath: String?,
    onAddAnnotation: (PageAnnotation) -> Unit,
    onEraseAt: (NormalizedPoint) -> Unit,
    onRequestTextOrNote: (NormalizedPoint, Boolean) -> Unit
) {
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val baseScreenWidthPx = with(density) { config.screenWidthDp.dp.roundToPx() }
    val targetWidthPx = (baseScreenWidthPx * zoomBoost).roundToInt().coerceIn(480, 3200)
    val aspect = session.getAspectRatio(pageIndex)

    // The old bitmap stays on screen while a sharper one renders (no white flash when zooming)
    var pageBitmap by remember(session, pageIndex, readingMode) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(session, pageIndex, readingMode, targetWidthPx) {
        val fresh = withContext(Dispatchers.IO) {
            runCatching { session.renderPage(pageIndex, targetWidthPx, readingMode) }.getOrNull()
        }
        if (fresh != null) pageBitmap = fresh
    }

    val pageCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val currentSelection by rememberUpdatedState(selection)
    val currentOnTap by rememberUpdatedState(onTapPage)
    val currentOnLongPress by rememberUpdatedState(onLongPressText)
    val currentOnDoubleTap by rememberUpdatedState(onDoubleTapAt)

    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val draftPoints = remember { mutableStateListOf<NormalizedPoint>() }
    var dragStart by remember { mutableStateOf<NormalizedPoint?>(null) }
    var dragCurrent by remember { mutableStateOf<NormalizedPoint?>(null) }

    val paperColor = when (readingMode) {
        ReadingMode.SMART_DARK -> Color(0xFF1E1E1E)
        ReadingMode.SEPIA -> Color(0xFFF8EED6)
        ReadingMode.NORMAL -> Color.White
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect),
        shape = RoundedCornerShape(4.dp),
        colors = CardDefaults.cardColors(containerColor = paperColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { boxSize = it }
                .onGloballyPositioned { pageCoords[0] = it }
                // Reading mode: long-press selects a word, double-tap zooms, tap clears the selection
                .pointerInput(activeTool) {
                    if (activeTool != ActiveAnnotTool.NONE) return@pointerInput
                    detectTapGestures(
                        onTap = { currentOnTap() },
                        onDoubleTap = { off -> currentOnDoubleTap(pageCoords[0], off) },
                        onLongPress = { off ->
                            if (boxSize.width > 0 && boxSize.height > 0) {
                                currentOnLongPress(
                                    NormalizedPoint(
                                        (off.x / boxSize.width).coerceIn(0f, 1f),
                                        (off.y / boxSize.height).coerceIn(0f, 1f)
                                    )
                                )
                            }
                        }
                    )
                }
                .pointerInput(activeTool, activeColor, selectedSignaturePath) {
                    if (activeTool == ActiveAnnotTool.NONE) return@pointerInput

                    if (activeTool == ActiveAnnotTool.TEXT || activeTool == ActiveAnnotTool.NOTE ||
                        activeTool == ActiveAnnotTool.SIGNATURE || activeTool == ActiveAnnotTool.ERASER
                    ) {
                        detectTapGestures { offset ->
                            if (boxSize.width <= 0 || boxSize.height <= 0) return@detectTapGestures
                            val norm = NormalizedPoint(
                                (offset.x / boxSize.width).coerceIn(0f, 1f),
                                (offset.y / boxSize.height).coerceIn(0f, 1f)
                            )
                            when (activeTool) {
                                ActiveAnnotTool.TEXT -> onRequestTextOrNote(norm, false)
                                ActiveAnnotTool.NOTE -> onRequestTextOrNote(norm, true)
                                ActiveAnnotTool.ERASER -> onEraseAt(norm)
                                ActiveAnnotTool.SIGNATURE -> {
                                    if (selectedSignaturePath != null) {
                                        onAddAnnotation(
                                            PageAnnotation(
                                                pageIndex = pageIndex,
                                                kind = PdfAnnotKind.SIGNATURE,
                                                start = NormalizedPoint((norm.x - 0.14f).coerceIn(0f, 0.72f), (norm.y - 0.05f).coerceIn(0f, 0.88f)),
                                                end = NormalizedPoint((norm.x + 0.14f).coerceIn(0.2f, 1f), (norm.y + 0.05f).coerceIn(0.1f, 1f)),
                                                signaturePngPath = selectedSignaturePath
                                            )
                                        )
                                    }
                                }
                                else -> {}
                            }
                        }
                    } else {
                        detectDragGestures(
                            onDragStart = { offset ->
                                if (boxSize.width <= 0 || boxSize.height <= 0) return@detectDragGestures
                                val p = NormalizedPoint(
                                    (offset.x / boxSize.width).coerceIn(0f, 1f),
                                    (offset.y / boxSize.height).coerceIn(0f, 1f)
                                )
                                draftPoints.clear()
                                draftPoints.add(p)
                                dragStart = p
                                dragCurrent = p
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (boxSize.width <= 0 || boxSize.height <= 0) return@detectDragGestures
                                val p = NormalizedPoint(
                                    (change.position.x / boxSize.width).coerceIn(0f, 1f),
                                    (change.position.y / boxSize.height).coerceIn(0f, 1f)
                                )
                                dragCurrent = p
                                if (activeTool == ActiveAnnotTool.PEN || activeTool == ActiveAnnotTool.HIGHLIGHT) {
                                    draftPoints.add(p)
                                }
                            },
                            onDragEnd = {
                                val sPt = dragStart
                                val ePt = dragCurrent
                                if (sPt != null && ePt != null) {
                                    when (activeTool) {
                                        ActiveAnnotTool.PEN -> if (draftPoints.size > 1) {
                                            onAddAnnotation(
                                                PageAnnotation(
                                                    pageIndex = pageIndex,
                                                    kind = PdfAnnotKind.PEN,
                                                    colorArgb = activeColor,
                                                    points = draftPoints.toList()
                                                )
                                            )
                                        }
                                        ActiveAnnotTool.HIGHLIGHT -> if (draftPoints.size > 1) {
                                            onAddAnnotation(
                                                PageAnnotation(
                                                    pageIndex = pageIndex,
                                                    kind = PdfAnnotKind.HIGHLIGHT,
                                                    colorArgb = activeColor,
                                                    points = draftPoints.toList()
                                                )
                                            )
                                        }
                                        ActiveAnnotTool.RECT -> {
                                            onAddAnnotation(
                                                PageAnnotation(
                                                    pageIndex = pageIndex,
                                                    kind = PdfAnnotKind.RECT,
                                                    colorArgb = activeColor,
                                                    start = sPt,
                                                    end = ePt
                                                )
                                            )
                                        }
                                        ActiveAnnotTool.ARROW -> {
                                            onAddAnnotation(
                                                PageAnnotation(
                                                    pageIndex = pageIndex,
                                                    kind = PdfAnnotKind.ARROW,
                                                    colorArgb = activeColor,
                                                    start = sPt,
                                                    end = ePt
                                                )
                                            )
                                        }
                                        else -> {}
                                    }
                                }
                                draftPoints.clear()
                                dragStart = null
                                dragCurrent = null
                            },
                            onDragCancel = {
                                draftPoints.clear()
                                dragStart = null
                                dragCurrent = null
                            }
                        )
                    }
                }
        ) {
            pageBitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds
                )
            }

            // Live Vector Overlay for Unsaved Annotations & Active Drawing Gesture
            Canvas(modifier = Modifier.fillMaxSize()) {
                fun drawAnnot(a: PageAnnotation) {
                    val col = Color(a.colorArgb)
                    when (a.kind) {
                        PdfAnnotKind.PEN, PdfAnnotKind.HIGHLIGHT -> {
                            if (a.points.size < 2) return
                            val path = Path().apply {
                                moveTo(a.points[0].x * size.width, a.points[0].y * size.height)
                                for (i in 1 until a.points.size) {
                                    lineTo(a.points[i].x * size.width, a.points[i].y * size.height)
                                }
                            }
                            drawPath(
                                path = path,
                                color = if (a.kind == PdfAnnotKind.HIGHLIGHT) col.copy(alpha = 0.38f) else col,
                                style = Stroke(
                                    width = if (a.kind == PdfAnnotKind.HIGHLIGHT) size.width * 0.028f else max(4f, size.width * a.strokeWidthNorm),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                        PdfAnnotKind.RECT -> {
                            val left = min(a.start.x, a.end.x) * size.width
                            val top = min(a.start.y, a.end.y) * size.height
                            val w = kotlin.math.abs(a.end.x - a.start.x) * size.width
                            val h = kotlin.math.abs(a.end.y - a.start.y) * size.height
                            drawRect(col, topLeft = Offset(left, top), size = Size(w, h), style = Stroke(width = 5f))
                        }
                        PdfAnnotKind.ARROW -> {
                            val sOff = Offset(a.start.x * size.width, a.start.y * size.height)
                            val eOff = Offset(a.end.x * size.width, a.end.y * size.height)
                            drawLine(col, sOff, eOff, strokeWidth = 5f, cap = StrokeCap.Round)
                            val ang = atan2((eOff.y - sOff.y).toDouble(), (eOff.x - sOff.x).toDouble())
                            val head = 24f
                            val p1 = Offset((eOff.x + head * cos(ang + Math.PI * 0.82)).toFloat(), (eOff.y + head * sin(ang + Math.PI * 0.82)).toFloat())
                            val p2 = Offset((eOff.x + head * cos(ang - Math.PI * 0.82)).toFloat(), (eOff.y + head * sin(ang - Math.PI * 0.82)).toFloat())
                            val tri = Path().apply { moveTo(eOff.x, eOff.y); lineTo(p1.x, p1.y); lineTo(p2.x, p2.y); close() }
                            drawPath(tri, col)
                        }
                        PdfAnnotKind.NOTE -> {
                            drawCircle(Color(0xFFFFC107), radius = 18f, center = Offset(a.start.x * size.width, a.start.y * size.height))
                        }
                        PdfAnnotKind.TEXT -> {
                            drawRect(
                                col.copy(alpha = 0.18f),
                                topLeft = Offset(a.start.x * size.width, a.start.y * size.height),
                                size = Size(size.width * 0.35f, 36f)
                            )
                        }
                        PdfAnnotKind.SIGNATURE -> {
                            a.signaturePngPath?.let { p ->
                                runCatching {
                                    val sbmp = BitmapFactory.decodeFile(p)
                                    if (sbmp != null) {
                                        val dstW = (kotlin.math.abs(a.end.x - a.start.x) * size.width).roundToInt().coerceAtLeast(60)
                                        val dstH = (dstW * sbmp.height.toFloat() / sbmp.width.coerceAtLeast(1)).roundToInt()
                                        drawImage(
                                            image = sbmp.asImageBitmap(),
                                            dstOffset = androidx.compose.ui.unit.IntOffset(
                                                (a.start.x * size.width).roundToInt(),
                                                (a.start.y * size.height).roundToInt()
                                            ),
                                            dstSize = IntSize(dstW, dstH)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                pageAnnotations.forEach { drawAnnot(it) }

                // Selected text: one soft rectangle per line
                selection?.let { sel ->
                    val glyphs = sel.layout.glyphs
                    if (glyphs.isNotEmpty()) {
                        val a = min(sel.start, sel.end).coerceIn(0, glyphs.lastIndex)
                        val b = max(sel.start, sel.end).coerceIn(0, glyphs.lastIndex)
                        var i = a
                        while (i <= b) {
                            val line = glyphs[i].line
                            var l = glyphs[i].left; var r = glyphs[i].right
                            var t = glyphs[i].top; var bt = glyphs[i].bottom
                            var j = i + 1
                            while (j <= b && glyphs[j].line == line) {
                                l = min(l, glyphs[j].left); r = max(r, glyphs[j].right)
                                t = min(t, glyphs[j].top); bt = max(bt, glyphs[j].bottom)
                                j++
                            }
                            drawRect(
                                color = Color(0x553D8BFD),
                                topLeft = Offset(l * size.width, t * size.height),
                                size = Size((r - l) * size.width, (bt - t) * size.height)
                            )
                            i = j
                        }
                    }
                }

                // In-progress gesture preview
                if (draftPoints.size > 1 && (activeTool == ActiveAnnotTool.PEN || activeTool == ActiveAnnotTool.HIGHLIGHT)) {
                    drawAnnot(
                        PageAnnotation(
                            pageIndex = pageIndex,
                            kind = if (activeTool == ActiveAnnotTool.HIGHLIGHT) PdfAnnotKind.HIGHLIGHT else PdfAnnotKind.PEN,
                            colorArgb = activeColor,
                            points = draftPoints
                        )
                    )
                } else if (dragStart != null && dragCurrent != null && (activeTool == ActiveAnnotTool.RECT || activeTool == ActiveAnnotTool.ARROW)) {
                    drawAnnot(
                        PageAnnotation(
                            pageIndex = pageIndex,
                            kind = if (activeTool == ActiveAnnotTool.RECT) PdfAnnotKind.RECT else PdfAnnotKind.ARROW,
                            colorArgb = activeColor,
                            start = dragStart!!,
                            end = dragCurrent!!
                        )
                    )
                }
            }

            // Text labels for unsaved text boxes
            pageAnnotations.filter { it.kind == PdfAnnotKind.TEXT }.forEach { a ->
                if (boxSize.width > 0 && boxSize.height > 0) {
                    val densityLocal = LocalDensity.current
                    val xDp = with(densityLocal) { (a.start.x * boxSize.width).toDp() }
                    val yDp = with(densityLocal) { (a.start.y * boxSize.height).toDp() }
                    Text(
                        text = a.text,
                        color = Color(a.colorArgb),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(start = xDp, top = yDp)
                    )
                }
            }

            // Selection handles (drag to grow / shrink the selection)
            if (selection != null && boxSize.width > 0 && boxSize.height > 0 && selection.layout.glyphs.isNotEmpty()) {
                val glyphs = selection.layout.glyphs
                val a = min(selection.start, selection.end).coerceIn(0, glyphs.lastIndex)
                val b = max(selection.start, selection.end).coerceIn(0, glyphs.lastIndex)
                val gs = glyphs[a]
                val ge = glyphs[b]
                val w = boxSize.width.toFloat()
                val h = boxSize.height.toFloat()
                val startPt = Offset((if (gs.rtl) gs.right else gs.left) * w, gs.bottom * h)
                val endPt = Offset((if (ge.rtl) ge.left else ge.right) * w, ge.bottom * h)
                val lineHpx = ((gs.bottom - gs.top) * h).coerceAtLeast(8f)
                SelectionHandle(
                    anchor = startPt,
                    lineHeightPx = lineHpx,
                    uiScale = uiScale,
                    boxSize = boxSize,
                    onDragActive = onHandleDrag,
                    onMovedTo = { pt ->
                        val sel = currentSelection ?: return@SelectionHandle
                        val idx = sel.layout.nearestGlyph(pt.x, pt.y) ?: return@SelectionHandle
                        val other = max(sel.start, sel.end)
                        onSelectionChange(min(idx, other), max(idx, other))
                    }
                )
                SelectionHandle(
                    anchor = endPt,
                    lineHeightPx = ((ge.bottom - ge.top) * h).coerceAtLeast(8f),
                    uiScale = uiScale,
                    boxSize = boxSize,
                    onDragActive = onHandleDrag,
                    onMovedTo = { pt ->
                        val sel = currentSelection ?: return@SelectionHandle
                        val idx = sel.layout.nearestGlyph(pt.x, pt.y) ?: return@SelectionHandle
                        val other = min(sel.start, sel.end)
                        onSelectionChange(min(idx, other), max(idx, other))
                    }
                )
            }
        }
    }
}

/**
 * A round handle hanging under the selection edge. Its size is divided by the zoom so it keeps
 * the same finger size on screen while the page is zoomed in.
 */
@Composable
private fun SelectionHandle(
    anchor: Offset,
    lineHeightPx: Float,
    uiScale: Float,
    boxSize: IntSize,
    onDragActive: (Boolean) -> Unit,
    onMovedTo: (NormalizedPoint) -> Unit
) {
    val density = LocalDensity.current
    val sc = uiScale.coerceAtLeast(1f)
    val sizeDp = 32.dp / sc
    val sizePx = with(density) { sizeDp.toPx() }
    val currentAnchor by rememberUpdatedState(anchor)
    val currentLineH by rememberUpdatedState(lineHeightPx)
    val currentOnMoved by rememberUpdatedState(onMovedTo)
    val currentOnActive by rememberUpdatedState(onDragActive)
    val currentBox by rememberUpdatedState(boxSize)
    val currentSizePx by rememberUpdatedState(sizePx)
    val handleColor = Color(0xFF3D8BFD)

    Box(
        modifier = Modifier
            .offset { IntOffset((anchor.x - sizePx / 2f).roundToInt(), anchor.y.roundToInt()) }
            .size(sizeDp)
            .pointerInput(Unit) {
                // The handle claims the finger on DOWN, before the zoom/pan handler or the list can
                // take the drag (that is why it could not be moved on a zoomed page).
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    currentOnActive(true)
                    down.consume()
                    fun topLeft() = Offset(currentAnchor.x - currentSizePx / 2f, currentAnchor.y)
                    val downPage = topLeft() + down.position
                    val startAnchor = currentAnchor
                    try {
                        drag(down.id) { change ->
                            change.consume()
                            val bs = currentBox
                            if (bs.width > 0 && bs.height > 0) {
                                val moved = (topLeft() + change.position) - downPage
                                // the handle hangs under the line: aim at the middle of that line
                                val target = startAnchor + moved - Offset(0f, currentLineH * 0.5f)
                                currentOnMoved(
                                    NormalizedPoint(
                                        (target.x / bs.width).coerceIn(0f, 1f),
                                        (target.y / bs.height).coerceIn(0f, 1f)
                                    )
                                )
                            }
                        }
                    } finally {
                        currentOnActive(false)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLine(
                color = handleColor,
                start = Offset(size.width / 2f, 0f),
                end = Offset(size.width / 2f, size.height * 0.4f),
                strokeWidth = size.width * 0.12f
            )
            drawCircle(
                color = handleColor,
                radius = size.width * 0.32f,
                center = Offset(size.width / 2f, size.height * 0.62f)
            )
        }
    }
}

private fun isNearAnnotation(a: PageAnnotation, pt: NormalizedPoint): Boolean {
    val tol = 0.055f
    return when (a.kind) {
        PdfAnnotKind.PEN, PdfAnnotKind.HIGHLIGHT ->
            a.points.any { hypot(it.x - pt.x, it.y - pt.y) < tol }
        else -> {
            val minX = min(a.start.x, a.end.x) - tol
            val maxX = max(a.start.x, a.end.x) + tol
            val minY = min(a.start.y, a.end.y) - tol
            val maxY = max(a.start.y, a.end.y) + tol
            pt.x in minX..maxX && pt.y in minY..maxY
        }
    }
}

@Composable
private fun SignatureManagerDialog(
    savedSignatures: List<SavedSignatureItem>,
    onSaveNewPng: (ByteArray) -> Unit,
    onPickExisting: (SavedSignatureItem) -> Unit,
    onDeleteExisting: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val currentStroke = remember { mutableStateListOf<Offset>() }
    var padSize by remember { mutableStateOf(IntSize.Zero) }

    val importPngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input)
                if (bmp != null) {
                    val baos = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
                    bmp.recycle()
                    onSaveNewPng(baos.toByteArray())
                }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(s.signatureDialogTitle, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(s.drawSignatureHint, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                        .border(1.dp, Color.LightGray, RoundedCornerShape(10.dp))
                        .onSizeChanged { padSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { p -> currentStroke.clear(); currentStroke.add(p) },
                                onDrag = { c, _ -> c.consume(); currentStroke.add(c.position) },
                                onDragEnd = {
                                    if (currentStroke.size > 1) strokes.add(currentStroke.toList())
                                    currentStroke.clear()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        (strokes + listOf(currentStroke.toList())).forEach { pts ->
                            if (pts.size > 1) {
                                val path = Path().apply {
                                    moveTo(pts[0].x, pts[0].y)
                                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                                }
                                drawPath(path, Color(0xFF10288C), style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { strokes.clear(); currentStroke.clear() }, modifier = Modifier.weight(1f)) {
                        Text(s.clearPadBtn)
                    }
                    Button(
                        enabled = strokes.isNotEmpty() && padSize.width > 0,
                        onClick = {
                            val bmp = Bitmap.createBitmap(padSize.width, padSize.height, Bitmap.Config.ARGB_8888)
                            val c = android.graphics.Canvas(bmp)
                            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.rgb(16, 40, 140)
                                style = android.graphics.Paint.Style.STROKE
                                strokeWidth = 8f
                                strokeCap = android.graphics.Paint.Cap.ROUND
                                strokeJoin = android.graphics.Paint.Join.ROUND
                            }
                            strokes.forEach { pts ->
                                val gp = android.graphics.Path()
                                gp.moveTo(pts[0].x, pts[0].y)
                                for (i in 1 until pts.size) gp.lineTo(pts[i].x, pts[i].y)
                                c.drawPath(gp, paint)
                            }
                            val baos = ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
                            bmp.recycle()
                            onSaveNewPng(baos.toByteArray())
                        },
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(s.saveSignatureBtn, fontSize = 12.sp)
                    }
                }

                OutlinedButton(
                    onClick = {
                        importPngLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.importPngSigBtn)
                }

                if (savedSignatures.isNotEmpty()) {
                    Text(s.savedSignaturesTitle, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        savedSignatures.forEach { item ->
                            val sigBmp = remember(item.pngPath) { BitmapFactory.decodeFile(item.pngPath) }
                            if (sigBmp != null) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 110.dp, height = 64.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White)
                                        .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp))
                                        .clickable { onPickExisting(item) }
                                        .padding(4.dp)
                                ) {
                                    Image(
                                        bitmap = sigBmp.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = null,
                                        tint = Color.Red,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .align(Alignment.TopEnd)
                                            .clickable { onDeleteExisting(item.id) }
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
