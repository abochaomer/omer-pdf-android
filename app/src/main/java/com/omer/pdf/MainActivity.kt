package com.omer.pdf

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.omer.pdf.data.AppLanguage
import com.omer.pdf.data.AppThemeMode
import com.omer.pdf.ui.MainViewModel
import com.omer.pdf.ui.i18n.LocalAppStrings
import com.omer.pdf.ui.i18n.stringsFor
import com.omer.pdf.ui.screens.AdobeScanLiveCameraDialog
import com.omer.pdf.ui.screens.AdobeScanPostCaptureStudio
import com.omer.pdf.ui.screens.HomeScreen
import com.omer.pdf.ui.screens.PdfReaderScreen
import com.omer.pdf.ui.screens.SettingsScreen
import com.omer.pdf.ui.screens.ToolkitScreen
import com.omer.pdf.ui.theme.OmerPdfTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingPdfIntent(intent)

        setContent {
            val context = LocalContext.current
            val uiState by viewModel.state.collectAsState()
            val strings = stringsFor(uiState.language)
            val layoutDirection = if (uiState.language == AppLanguage.ARABIC) {
                LayoutDirection.Rtl
            } else {
                LayoutDirection.Ltr
            }
            val isDark = uiState.themeMode == AppThemeMode.DARK

            var selectedTab by remember { mutableIntStateOf(0) }
            val snackbarHostState = remember { SnackbarHostState() }

            // Global Camera Scanner Modal State
            var showLiveCamera by remember { mutableStateOf(false) }
            var retakeTargetPageId by remember { mutableStateOf<String?>(null) }

            val cameraPermLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) showLiveCamera = true
            }

            fun launchScannerCamera(retakeId: String? = null) {
                retakeTargetPageId = retakeId
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    showLiveCamera = true
                } else {
                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                }
            }

            // Android 8-9 (API 26-28) need WRITE_EXTERNAL_STORAGE at runtime to save into Download/ & Pictures/.
            // It was declared in the manifest but never requested -> saving silently failed on those phones.
            val storagePermLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { }
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                ) {
                    storagePermLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }

            val galleryPickerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.PickMultipleVisualMedia(50)
            ) { uris ->
                if (uris.isNotEmpty()) viewModel.importGalleryUrisForScan(uris)
            }

            val openPdfLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) viewModel.openPdfUri(uri)
            }

            LaunchedEffect(uiState.toastMessage) {
                val msg = uiState.toastMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.showToast(null)
                }
            }

            CompositionLocalProvider(
                LocalAppStrings provides strings,
                LocalLayoutDirection provides layoutDirection
            ) {
                OmerPdfTheme(darkTheme = isDark) {
                    val activePdf = uiState.activePdfPath
                    when {
                        // 1. Full-screen PDF Reader / Signer
                        activePdf != null -> {
                            Scaffold(
                                snackbarHost = { SnackbarHost(snackbarHostState) }
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    PdfReaderScreen(
                                        filePath = activePdf,
                                        password = uiState.activePdfPassword,
                                        uiState = uiState,
                                        vm = viewModel
                                    )
                                }
                            }
                        }

                        // 2. Full-screen Adobe Scan Post-Capture Studio (00:12 - 00:19 in video!)
                        uiState.scannedPages.isNotEmpty() -> {
                            Scaffold(
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                containerColor = Color(0xFF0E1013)
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    AdobeScanPostCaptureStudio(
                                        uiState = uiState,
                                        vm = viewModel,
                                        onReturnHome = { selectedTab = 0 },
                                        onRequestAddPageCamera = { launchScannerCamera(retakeId = null) },
                                        onRequestAddPageGallery = {
                                            galleryPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        onRequestRetakePageCamera = { pageId -> launchScannerCamera(retakeId = pageId) }
                                    )
                                }
                            }
                        }

                        // 3. Main App Shell with Centered Floating Blue Camera Button (00:03 & 00:20 in video!)
                        else -> {
                            Scaffold(
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                topBar = {
                                    @OptIn(ExperimentalMaterial3Api::class)
                                    TopAppBar(
                                        title = {
                                            Text(
                                                text = strings.appName,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        actions = {
                                            TextButton(onClick = { viewModel.toggleLanguage() }) {
                                                Text(
                                                    text = strings.langToggleLabel,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(onClick = { viewModel.toggleTheme() }) {
                                                Icon(
                                                    imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                                                    contentDescription = null
                                                )
                                            }
                                        }
                                    )
                                },
                                bottomBar = {
                                    AdobeBottomBarWithCenterCamera(
                                        selectedTab = selectedTab,
                                        homeLabel = strings.navHome,
                                        filesLabel = strings.navFiles,
                                        toolsLabel = strings.navTools,
                                        settingsLabel = strings.navSettings,
                                        onSelectTab = { selectedTab = it },
                                        onPickPdfFile = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                                        onLaunchCamera = { launchScannerCamera(null) }
                                    )
                                }
                            ) { innerPadding ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                ) {
                                    when (selectedTab) {
                                        0 -> HomeScreen(
                                            uiState = uiState,
                                            vm = viewModel,
                                            onPickPdf = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                                            onOpenScanner = { launchScannerCamera(null) },
                                            onJumpToMergeTool = { pdfPath ->
                                                viewModel.setPreselectedMergeFile(pdfPath)
                                                selectedTab = 1
                                            }
                                        )
                                        1 -> ToolkitScreen(vm = viewModel)
                                        2 -> SettingsScreen(uiState = uiState, vm = viewModel)
                                    }

                                    if (uiState.isBusy) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color.Black.copy(alpha = 0.45f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator()
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Global Live Camera Scanner Dialog
                    if (showLiveCamera) {
                        AdobeScanLiveCameraDialog(
                            scansDir = viewModel.repo.scansCacheDir,
                            singleShotImmediateReturn = true,
                            onFinishBatch = { batch ->
                                val replaceId = retakeTargetPageId
                                showLiveCamera = false
                                retakeTargetPageId = null
                                if (batch.isNotEmpty()) {
                                    viewModel.importCapturedScans(batch, replacePageId = replaceId)
                                }
                            },
                            onPickGallery = {
                                showLiveCamera = false
                                retakeTargetPageId = null
                                galleryPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onDismiss = {
                                showLiveCamera = false
                                retakeTargetPageId = null
                            }
                        )
                    }

                    // Password Prompt for Encrypted PDFs
                    val pendingPwdFile = uiState.pendingPasswordFile
                    if (pendingPwdFile != null) {
                        var typedPwd by remember(pendingPwdFile, uiState.passwordErrorWrong) { mutableStateOf("") }
                        AlertDialog(
                            onDismissRequest = { viewModel.dismissPasswordPrompt() },
                            title = { Text(strings.passwordRequiredTitle) },
                            text = {
                                OutlinedTextField(
                                    value = typedPwd,
                                    onValueChange = { typedPwd = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    label = { Text(strings.passwordPrompt) },
                                    supportingText = {
                                        if (uiState.passwordErrorWrong) {
                                            Text(strings.wrongPassword, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = { viewModel.openLocalPdfPath(pendingPwdFile.absolutePath, typedPwd) }
                                ) { Text(strings.unlockBtn) }
                            },
                            dismissButton = {
                                TextButton(onClick = { viewModel.dismissPasswordPrompt() }) {
                                    Text(strings.cancel)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingPdfIntent(intent)
    }

    private fun handleIncomingPdfIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { uri -> viewModel.openPdfUri(uri) }
            }
            Intent.ACTION_SEND -> {
                val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                streamUri?.let { viewModel.openPdfUri(it) }
            }
        }
    }
}

/**
 * Perfectly Symmetric 5-Column Bottom Bar:
 * [ Home (20%) | Open PDF (20%) | Center Camera FAB (20%) | Tools (20%) | Settings (20%) ]
 * Guaranteed 100% mathematical symmetry with zero button overlap on any screen size or RTL/LTR!
 */
@Composable
private fun AdobeBottomBarWithCenterCamera(
    selectedTab: Int,
    homeLabel: String,
    filesLabel: String,
    toolsLabel: String,
    settingsLabel: String,
    onSelectTab: (Int) -> Unit,
    onPickPdfFile: () -> Unit,
    onLaunchCamera: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .align(Alignment.BottomCenter)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), thickness = 0.8.dp)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomNavTabItem(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Home,
                        label = homeLabel,
                        selected = selectedTab == 0,
                        onClick = { onSelectTab(0) }
                    )

                    BottomNavTabItem(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.FolderOpen,
                        label = filesLabel,
                        selected = false,
                        onClick = onPickPdfFile
                    )

                    // Exact center 20% column reserved exclusively for the floating Camera button
                    Spacer(Modifier.weight(1f))

                    BottomNavTabItem(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Build,
                        label = toolsLabel,
                        selected = selectedTab == 1,
                        onClick = { onSelectTab(1) }
                    )

                    BottomNavTabItem(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Settings,
                        label = settingsLabel,
                        selected = selectedTab == 2,
                        onClick = { onSelectTab(2) }
                    )
                }
            }
        }

        // Center Floating Blue Camera Button
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp)
                .size(60.dp)
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFF1473E6))
                .clickable { onLaunchCamera() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.CameraAlt,
                contentDescription = "Scan",
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun BottomNavTabItem(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val color = if (selected) Color(0xFF1473E6) else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = color,
            maxLines = 1,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
