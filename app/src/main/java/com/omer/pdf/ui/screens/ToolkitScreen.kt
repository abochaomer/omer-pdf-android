package com.omer.pdf.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omer.pdf.data.ReadingMode
import com.omer.pdf.data.ScanImageQuality
import com.omer.pdf.engine.MediaStoreHelper
import com.omer.pdf.engine.OrganizeSpec
import com.omer.pdf.engine.PdfCompressPreset
import com.omer.pdf.engine.PdfEngine
import com.omer.pdf.engine.PdfRenderSession
import com.omer.pdf.engine.ScanImageEngine
import com.omer.pdf.ui.MainViewModel
import com.omer.pdf.ui.i18n.LocalAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class ToolkitMode {
    MENU, MERGE, SPLIT, ORGANIZE, IMAGES_TO_PDF, PDF_TO_IMAGES, COMPRESS, SECURITY
}

@Composable
fun ToolkitScreen(vm: MainViewModel) {
    val s = LocalAppStrings.current
    val uiState by vm.state.collectAsState()
    var mode by remember {
        mutableStateOf(if (uiState.preselectedMergeFilePath != null) ToolkitMode.MERGE else ToolkitMode.MENU)
    }

    LaunchedEffect(uiState.preselectedMergeFilePath) {
        if (uiState.preselectedMergeFilePath != null) mode = ToolkitMode.MERGE
    }

    if (mode != ToolkitMode.MENU) {
        BackHandler { mode = ToolkitMode.MENU }
    }

    when (mode) {
        ToolkitMode.MENU -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(s.toolsHeader, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

                val items = listOf(
                    Triple(ToolkitMode.MERGE, Icons.AutoMirrored.Filled.MergeType, s.toolMerge to s.toolMergeDesc),
                    Triple(ToolkitMode.SPLIT, Icons.AutoMirrored.Filled.CallSplit, s.toolSplit to s.toolSplitDesc),
                    Triple(ToolkitMode.ORGANIZE, Icons.Default.GridView, s.toolOrganize to s.toolOrganizeDesc),
                    Triple(ToolkitMode.IMAGES_TO_PDF, Icons.Default.PhotoLibrary, s.toolImagesToPdf to s.toolImagesToPdfDesc),
                    Triple(ToolkitMode.PDF_TO_IMAGES, Icons.Default.Image, s.toolPdfToImages to s.toolPdfToImagesDesc),
                    Triple(ToolkitMode.COMPRESS, Icons.Default.Compress, s.toolCompress to s.toolCompressDesc),
                    Triple(ToolkitMode.SECURITY, Icons.Default.Lock, s.toolSecurity to s.toolSecurityDesc)
                )

                items.forEach { (target, icon, texts) ->
                    ToolMenuCard(
                        icon = icon,
                        title = texts.first,
                        desc = texts.second,
                        onClick = { mode = target }
                    )
                }
            }
        }

        ToolkitMode.MERGE -> MergeToolPanel(vm = vm, onBack = { mode = ToolkitMode.MENU })
        ToolkitMode.SPLIT -> SplitToolPanel(vm = vm, onBack = { mode = ToolkitMode.MENU })
        ToolkitMode.ORGANIZE -> OrganizeToolPanel(vm = vm, onBack = { mode = ToolkitMode.MENU })
        ToolkitMode.IMAGES_TO_PDF -> ImagesToPdfPanel(vm = vm, onBack = { mode = ToolkitMode.MENU })
        ToolkitMode.PDF_TO_IMAGES -> PdfToImagesPanel(vm = vm, onBack = { mode = ToolkitMode.MENU })
        ToolkitMode.COMPRESS -> CompressToolPanel(vm = vm, onBack = { mode = ToolkitMode.MENU })
        ToolkitMode.SECURITY -> SecurityToolPanel(vm = vm, onBack = { mode = ToolkitMode.MENU })
    }
}

@Composable
private fun ToolMenuCard(icon: ImageVector, title: String, desc: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                Text(desc, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp)
            }
        }
    }
}

@Composable
private fun ToolShell(
    title: String,
    onBack: () -> Unit,
    resultFile: File?,
    resultMessage: String?,
    vm: MainViewModel,
    content: @Composable () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        content()

        if (!resultMessage.isNullOrBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(resultMessage, fontWeight = FontWeight.SemiBold, color = Color(0xFF4CC38A))
                    if (resultFile != null && resultFile.exists()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { vm.openLocalPdfPath(resultFile.absolutePath) },
                                modifier = Modifier.weight(1f)
                            ) { Text(s.openResultBtn) }
                            OutlinedButton(
                                onClick = { MediaStoreHelper.shareFile(context, resultFile) },
                                modifier = Modifier.weight(1f)
                            ) { Text(s.shareResultBtn) }
                        }
                    }
                }
            }
        }
    }
}

// ==================== 1. Merge PDFs ====================
@Composable
private fun MergeToolPanel(vm: MainViewModel, onBack: () -> Unit) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val selectedFiles = remember {
        mutableStateListOf<File>().apply {
            vm.state.value.preselectedMergeFilePath?.let { p ->
                val f = File(p)
                if (f.exists()) add(f)
                vm.clearPreselectedMergeFile()
            }
        }
    }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var resultMsg by remember { mutableStateOf<String?>(null) }

    val multiPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                uris.mapNotNull { u -> runCatching { MediaStoreHelper.importPdfUriToLocal(context, u, vm.repo.workingPdfsDir).first }.getOrNull() }
            }
            selectedFiles.addAll(imported)
        }
    }

    ToolShell(s.toolMerge, onBack, resultFile, resultMsg, vm) {
        OutlinedButton(onClick = { multiPdfLauncher.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth()) {
            Text(s.addMoreFilesBtn)
        }
        selectedFiles.forEachIndexed { idx, file ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${idx + 1}. ${file.name}", modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(enabled = idx > 0, onClick = {
                        val f = selectedFiles.removeAt(idx); selectedFiles.add(idx - 1, f)
                    }) { Icon(Icons.Default.KeyboardArrowUp, null) }
                    IconButton(enabled = idx < selectedFiles.lastIndex, onClick = {
                        val f = selectedFiles.removeAt(idx); selectedFiles.add(idx + 1, f)
                    }) { Icon(Icons.Default.KeyboardArrowDown, null) }
                    IconButton(onClick = { selectedFiles.removeAt(idx) }) {
                        Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        Button(
            enabled = selectedFiles.size >= 2,
            onClick = {
                scope.launch {
                    runCatching {
                        val out = File(vm.repo.workingPdfsDir, "merged-${System.currentTimeMillis()}.pdf")
                        withContext(Dispatchers.IO) {
                            PdfEngine.mergePdfs(selectedFiles.map { it to null }, selectedFiles.map { "" }, out)
                            MediaStoreHelper.exportPdfToDownloads(context, out, out.name)
                        }
                        resultFile = out
                        resultMsg = s.pdfCreatedSuccess
                    }.onFailure { vm.reportError(it) }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(s.executeBtn) }
    }
}

// ==================== 2. Split & Extract Pages ====================
@Composable
private fun SplitToolPanel(vm: MainViewModel, onBack: () -> Unit) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceFile by remember { mutableStateOf<File?>(null) }
    var rangeText by remember { mutableStateOf("1-2") }
    var everyNText by remember { mutableStateOf("") }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var resultMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                sourceFile = withContext(Dispatchers.IO) {
                    runCatching { MediaStoreHelper.importPdfUriToLocal(context, uri, vm.repo.workingPdfsDir).first }.getOrNull()
                }
            }
        }
    }

    ToolShell(s.toolSplit, onBack, resultFile, resultMsg, vm) {
        OutlinedButton(onClick = { picker.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth()) {
            Text(sourceFile?.name ?: s.pickPdfBtn)
        }
        OutlinedTextField(
            value = rangeText,
            onValueChange = { rangeText = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(s.pageRangeLabel) },
            placeholder = { Text(s.pageRangeHint) }
        )
        OutlinedTextField(
            value = everyNText,
            onValueChange = { everyNText = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(s.splitEveryNLabel) }
        )
        Button(
            enabled = sourceFile != null,
            onClick = {
                val src = sourceFile ?: return@Button
                scope.launch {
                    runCatching {
                        val parts = withContext(Dispatchers.IO) {
                            val list = PdfEngine.splitPdf(
                                sourceFile = src,
                                password = null,
                                rangeSpec = rangeText,
                                everyN = everyNText.trim().toIntOrNull(),
                                outDir = vm.repo.workingPdfsDir,
                                baseName = src.nameWithoutExtension
                            )
                            list.forEach { MediaStoreHelper.exportPdfToDownloads(context, it, it.name) }
                            list
                        }
                        resultFile = parts.firstOrNull()
                        resultMsg = "${s.pdfCreatedSuccess} (${parts.size})"
                    }.onFailure { vm.reportError(it) }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(s.executeBtn) }
    }
}

// ==================== 3. Organize & Rotate Pages Grid ====================
@Composable
private fun OrganizeToolPanel(vm: MainViewModel, onBack: () -> Unit) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceFile by remember { mutableStateOf<File?>(null) }
    val specs = remember { mutableStateListOf<OrganizeSpec>() }
    var session by remember { mutableStateOf<PdfRenderSession?>(null) }

    DisposableEffect(sourceFile) {
        val opened = sourceFile?.let { f -> runCatching { PdfRenderSession.open(context, f, null) }.getOrNull() }
        session = opened
        specs.clear()
        if (opened != null) {
            for (i in 0 until opened.pageCount) specs.add(OrganizeSpec(i, 0))
        }
        onDispose { opened?.close() }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                sourceFile = withContext(Dispatchers.IO) {
                    runCatching { MediaStoreHelper.importPdfUriToLocal(context, uri, vm.repo.workingPdfsDir).first }.getOrNull()
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
            Text(s.toolOrganize, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = { picker.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth()) {
            Text(sourceFile?.name ?: s.pickPdfBtn)
        }

        val activeSession = session
        if (activeSession != null) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(specs) { idx, spec ->
                    var thumb by remember(activeSession, spec.sourcePageIndex) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(activeSession, spec.sourcePageIndex) {
                        thumb = withContext(Dispatchers.IO) {
                            runCatching { activeSession.renderPage(spec.sourcePageIndex, 320, ReadingMode.NORMAL) }.getOrNull()
                        }
                    }

                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .height(140.dp)
                                    .fillMaxWidth()
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                thumb?.let { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer(rotationZ = spec.rotationDeltaDeg.toFloat())
                                    )
                                }
                            }
                            Text("#${idx + 1} (P.${spec.sourcePageIndex + 1})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row {
                                IconButton(onClick = {
                                    specs[idx] = spec.copy(rotationDeltaDeg = (spec.rotationDeltaDeg + 90) % 360)
                                }) { Icon(Icons.AutoMirrored.Filled.RotateRight, null, Modifier.size(18.dp)) }
                                IconButton(onClick = {
                                    specs.add(idx + 1, spec.copy())
                                }) { Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp)) }
                                IconButton(
                                    enabled = specs.size > 1,
                                    onClick = { specs.removeAt(idx) }
                                ) { Icon(Icons.Default.Delete, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val src = sourceFile ?: return@Button
                    scope.launch {
                        runCatching {
                            val out = File(vm.repo.workingPdfsDir, "${src.nameWithoutExtension}-organized.pdf")
                            val copied = withContext(Dispatchers.IO) {
                                PdfEngine.organizePages(src, null, specs.toList(), out)
                                MediaStoreHelper.tryExportPdfToDownloads(context, out, out.name)
                            }
                            vm.showToast(if (copied) s.pdfCreatedSuccess else vm.downloadsCopyFailedMessage())
                            vm.openLocalPdfPath(out.absolutePath)
                        }.onFailure { vm.reportError(it) }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(s.executeBtn) }
        }
    }
}

// ==================== 4. Images to PDF (Lossless / Max Quality) ====================
@Composable
private fun ImagesToPdfPanel(vm: MainViewModel, onBack: () -> Unit) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickedUris = remember { mutableStateListOf<Uri>() }
    var fitImage by remember { mutableStateOf(true) }
    var quality by remember { mutableStateOf(ScanImageQuality.LOSSLESS_PNG_100) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var resultMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(50)) { uris ->
        pickedUris.addAll(uris)
    }

    ToolShell(s.toolImagesToPdf, onBack, resultFile, resultMsg, vm) {
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("${s.addImagesBtn} (${pickedUris.size})") }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = fitImage, onClick = { fitImage = true }, label = { Text(s.pageSizeFitImage) })
            FilterChip(selected = !fitImage, onClick = { fitImage = false }, label = { Text(s.pageSizeA4) })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = quality == ScanImageQuality.LOSSLESS_PNG_100,
                onClick = { quality = ScanImageQuality.LOSSLESS_PNG_100 },
                label = { Text("Lossless PNG 100%") }
            )
            FilterChip(
                selected = quality == ScanImageQuality.ULTRA_JPEG_100,
                onClick = { quality = ScanImageQuality.ULTRA_JPEG_100 },
                label = { Text("JPG 100%") }
            )
        }

        Button(
            enabled = pickedUris.isNotEmpty(),
            onClick = {
                scope.launch {
                    runCatching {
                        val out = File(vm.repo.workingPdfsDir, "images-${System.currentTimeMillis()}.pdf")
                        withContext(Dispatchers.IO) {
                            val pages = pickedUris.map { u ->
                                ScanImageEngine.importUriAtFullResolution(context, u, vm.repo.scansCacheDir)
                            }
                            PdfEngine.createPdfFromBitmaps(
                                bitmapsProvider = pages.map { p -> { ScanImageEngine.renderFinalBitmap(p, quality) } },
                                fitToImage = fitImage,
                                marginPt = if (fitImage) 0f else 14f,
                                quality = quality,
                                destFile = out
                            )
                            pages.forEach { File(it.rawFilePath).delete() }
                            MediaStoreHelper.exportPdfToDownloads(context, out, out.name)
                        }
                        resultFile = out
                        resultMsg = s.pdfCreatedSuccess
                    }.onFailure { vm.reportError(it) }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(s.executeBtn) }
    }
}

// ==================== 5. PDF to High-Res Images ====================
@Composable
private fun PdfToImagesPanel(vm: MainViewModel, onBack: () -> Unit) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceFile by remember { mutableStateOf<File?>(null) }
    var rangeText by remember { mutableStateOf("") }
    var dpi by remember { mutableStateOf(300) }
    var quality by remember { mutableStateOf(ScanImageQuality.LOSSLESS_PNG_100) }
    var resultMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                sourceFile = withContext(Dispatchers.IO) {
                    runCatching { MediaStoreHelper.importPdfUriToLocal(context, uri, vm.repo.workingPdfsDir).first }.getOrNull()
                }
            }
        }
    }

    ToolShell(s.toolPdfToImages, onBack, null, resultMsg, vm) {
        OutlinedButton(onClick = { picker.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth()) {
            Text(sourceFile?.name ?: s.pickPdfBtn)
        }
        OutlinedTextField(
            value = rangeText,
            onValueChange = { rangeText = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(s.pageRangeLabel) }
        )
        Text(s.dpiLabel, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(150, 300, 600).forEach { d ->
                FilterChip(selected = dpi == d, onClick = { dpi = d }, label = { Text("$d DPI") })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = quality == ScanImageQuality.LOSSLESS_PNG_100,
                onClick = { quality = ScanImageQuality.LOSSLESS_PNG_100 },
                label = { Text("Lossless PNG") }
            )
            FilterChip(
                selected = quality == ScanImageQuality.ULTRA_JPEG_100,
                onClick = { quality = ScanImageQuality.ULTRA_JPEG_100 },
                label = { Text("JPG 100%") }
            )
        }
        Button(
            enabled = sourceFile != null,
            onClick = {
                val src = sourceFile ?: return@Button
                scope.launch {
                    runCatching {
                        val count = withContext(Dispatchers.IO) {
                            PdfEngine.exportPdfPagesToGallery(context, src, null, rangeText, dpi, quality)
                        }
                        resultMsg = s.imagesSavedSuccess(count, "Pictures/OmerPDF Exports")
                    }.onFailure { vm.reportError(it) }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(s.executeBtn) }
    }
}

// ==================== 6. Compress PDF ====================
@Composable
private fun CompressToolPanel(vm: MainViewModel, onBack: () -> Unit) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceFile by remember { mutableStateOf<File?>(null) }
    var preset by remember { mutableStateOf(PdfCompressPreset.MEDIUM) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var resultMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                sourceFile = withContext(Dispatchers.IO) {
                    runCatching { MediaStoreHelper.importPdfUriToLocal(context, uri, vm.repo.workingPdfsDir).first }.getOrNull()
                }
            }
        }
    }

    ToolShell(s.toolCompress, onBack, resultFile, resultMsg, vm) {
        OutlinedButton(onClick = { picker.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth()) {
            Text(sourceFile?.name ?: s.pickPdfBtn)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = preset == PdfCompressPreset.LOW, onClick = { preset = PdfCompressPreset.LOW }, label = { Text(s.compressLow) })
            FilterChip(selected = preset == PdfCompressPreset.MEDIUM, onClick = { preset = PdfCompressPreset.MEDIUM }, label = { Text(s.compressMedium) })
            FilterChip(selected = preset == PdfCompressPreset.HIGH, onClick = { preset = PdfCompressPreset.HIGH }, label = { Text(s.compressHigh) })
        }
        Button(
            enabled = sourceFile != null,
            onClick = {
                val src = sourceFile ?: return@Button
                scope.launch {
                    runCatching {
                        val out = File(vm.repo.workingPdfsDir, "${src.nameWithoutExtension}-compressed.pdf")
                        val stats = withContext(Dispatchers.IO) {
                            val st = PdfEngine.compressPdf(src, null, preset, out)
                            MediaStoreHelper.exportPdfToDownloads(context, out, out.name)
                            st
                        }
                        resultFile = stats.outputFile
                        resultMsg = s.compressResultMsg(
                            MediaStoreHelper.formatSize(stats.beforeBytes),
                            MediaStoreHelper.formatSize(stats.afterBytes),
                            stats.savedPercent
                        )
                    }.onFailure { vm.reportError(it) }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(s.executeBtn) }
    }
}

// ==================== 7. Password Protect / Remove (AES-256) ====================
@Composable
private fun SecurityToolPanel(vm: MainViewModel, onBack: () -> Unit) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceFile by remember { mutableStateOf<File?>(null) }
    var protectMode by remember { mutableStateOf(true) }
    var password by remember { mutableStateOf("") }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var resultMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                sourceFile = withContext(Dispatchers.IO) {
                    runCatching { MediaStoreHelper.importPdfUriToLocal(context, uri, vm.repo.workingPdfsDir).first }.getOrNull()
                }
            }
        }
    }

    ToolShell(s.toolSecurity, onBack, resultFile, resultMsg, vm) {
        OutlinedButton(onClick = { picker.launch(arrayOf("application/pdf")) }, modifier = Modifier.fillMaxWidth()) {
            Text(sourceFile?.name ?: s.pickPdfBtn)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = protectMode, onClick = { protectMode = true }, label = { Text(s.protectWithPassword) })
            FilterChip(selected = !protectMode, onClick = { protectMode = false }, label = { Text(s.removePassword) })
        }
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            label = { Text(s.passwordLabel) }
        )
        Button(
            enabled = sourceFile != null && password.isNotEmpty(),
            onClick = {
                val src = sourceFile ?: return@Button
                scope.launch {
                    runCatching {
                        val suffix = if (protectMode) "protected" else "unlocked"
                        val out = File(vm.repo.workingPdfsDir, "${src.nameWithoutExtension}-$suffix.pdf")
                        withContext(Dispatchers.IO) {
                            if (protectMode) PdfEngine.encryptPdf(src, null, password, out)
                            else PdfEngine.decryptPdf(src, password, out)
                            MediaStoreHelper.exportPdfToDownloads(context, out, out.name)
                        }
                        resultFile = out
                        resultMsg = s.pdfCreatedSuccess
                    }.onFailure { vm.reportError(it) }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(s.executeBtn) }
    }
}
