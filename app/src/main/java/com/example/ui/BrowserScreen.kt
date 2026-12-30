package com.example.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.view.ViewGroup
import android.webkit.MimeTypeMap
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import com.example.ui.theme.RoseDanger
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontWeight
import com.example.data.SearchEngine
import com.example.ui.components.GlassSearchPill
import com.example.ui.components.IconBadge
import com.example.ui.components.MobcobAmbientBackdrop
import com.example.ui.components.SearchEngineLogo
import com.example.ui.components.SpringIconButton
import com.example.ui.components.bouncePress
import com.example.ui.theme.PrivateAccent
import com.example.ui.theme.contrastOn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.withTimeoutOrNull
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ActiveOverlay
import com.example.data.BrowserEngine
import com.example.data.JsPolicy
import com.example.data.MOBCOB_HOME_URL
import com.example.data.MOBCOB_PYTHON_URL
import com.example.data.PageErrorKind
import com.example.data.TabAutoDelete
import com.example.data.ToolbarPosition
import com.example.engine.UrlHelper
import com.example.ui.components.AboutMobcobDialog
import com.example.ui.components.AccountWashOverlay
import com.example.ui.components.AccountsSheet
import com.example.ui.components.AnimatedErrorPage
import com.example.ui.components.BookmarksSheet
import com.example.ui.components.BrowserAddressBar
import com.example.ui.components.BrowserBottomNavBar
import com.example.ui.components.BrowserMenuSheet
import com.example.ui.components.ContextActionSheet
import com.example.ui.components.DesktopTabStrip
import com.example.ui.components.DevToolsSheet
import com.example.ui.components.DiagnosticsSheet
import com.example.ui.components.DocsSheet
import com.example.ui.components.DownloadsOfflineSheet
import com.example.ui.components.FindInPageBar
import com.example.ui.components.HistorySheet
import com.example.ui.components.LicensesSheet
import com.example.ui.components.PageAudioBar
import com.example.ui.components.PasswordsSheet
import com.example.ui.components.PrivateTransitionOverlay
import com.example.ui.components.PythonLabScreen
import com.example.ui.components.ReaderModeSheet
import com.example.ui.components.SettingsSheet
import com.example.ui.components.SiteInfoSheet
import androidx.compose.material.icons.outlined.WarningAmber
import com.example.engine.ExternalAppRouter
import com.example.engine.RiskLevel
import com.example.engine.SecurityScanner
import com.example.ui.theme.WarningAmber
import com.example.ui.components.SplitToolDock
import com.example.ui.components.StartPage
import com.example.ui.components.AppleJsDialogSheet
import com.example.ui.components.ApplePromptDialog
import com.example.ui.components.TabSwitcherSheet
import com.example.ui.components.WallpaperCropDialog
import com.example.ui.theme.Space
import com.example.viewmodel.BrowserViewModel

@Composable
fun BrowserScreen(viewModel: BrowserViewModel) {
    val context = LocalContext.current
    val view = LocalView.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val overlay by viewModel.activeOverlay.collectAsStateWithLifecycle()
    val selectedFolder by viewModel.selectedTabFolder.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val pinnedBookmarks by viewModel.pinnedBookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val archives by viewModel.offlineArchives.collectAsStateWithLifecycle()
    val sitePermissions by viewModel.sitePermissions.collectAsStateWithLifecycle()
    val isOmniboxEditing by viewModel.isOmniboxEditing.collectAsStateWithLifecycle()
    val omniboxText by viewModel.omniboxText.collectAsStateWithLifecycle()
    val liveSuggestions by viewModel.liveSearchSuggestions.collectAsStateWithLifecycle()
    val contextTarget by viewModel.contextTarget.collectAsStateWithLifecycle()
    val isFindActive by viewModel.isFindActive.collectAsStateWithLifecycle()
    val findQuery by viewModel.findQuery.collectAsStateWithLifecycle()
    val findMatchIndex by viewModel.findMatchIndex.collectAsStateWithLifecycle()
    val findMatchTotal by viewModel.findMatchTotal.collectAsStateWithLifecycle()
    val fullscreenView by viewModel.fullscreenView.collectAsStateWithLifecycle()
    val pendingPrompt by viewModel.pendingPermissionPrompt.collectAsStateWithLifecycle()
    val runtimePermReq by viewModel.runtimePermissionRequest.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val diagnosticsReport by viewModel.diagnosticsReport.collectAsStateWithLifecycle()
    val isRunningDiagnostics by viewModel.isRunningDiagnostics.collectAsStateWithLifecycle()
    val pythonCode by viewModel.pythonCode.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val passwords by viewModel.passwords.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val readerArticle by viewModel.readerArticle.collectAsStateWithLifecycle()
    val isReaderLoading by viewModel.isReaderLoading.collectAsStateWithLifecycle()
    val showPrivateTransition by viewModel.showPrivateTransition.collectAsStateWithLifecycle()
    val washOverlay by viewModel.washOverlay.collectAsStateWithLifecycle()
    val pageAudio by viewModel.pageAudio.collectAsStateWithLifecycle()
    val consoleLogs by viewModel.consoleLogs.collectAsStateWithLifecycle()
    val domNodes by viewModel.domNodes.collectAsStateWithLifecycle()
    val storageItems by viewModel.storageItems.collectAsStateWithLifecycle()
    val perfSnapshot by viewModel.perfSnapshot.collectAsStateWithLifecycle()
    val isDevToolsLoading by viewModel.isDevToolsLoading.collectAsStateWithLifecycle()
    val pendingDownloadWarning by viewModel.pendingDownloadWarning.collectAsStateWithLifecycle()
    val dismissedRiskKeys by viewModel.dismissedRiskKeys.collectAsStateWithLifecycle()
    val jsDialog by viewModel.jsDialog.collectAsStateWithLifecycle()
    val isBatterySaverActive by viewModel.isBatterySaverActive.collectAsStateWithLifecycle()
    val isOsPowerSaveMode by viewModel.isOsPowerSaveMode.collectAsStateWithLifecycle()
    val isDefaultBrowser by viewModel.isDefaultBrowser.collectAsStateWithLifecycle()
    val memoryTelemetry by viewModel.memoryTelemetry.collectAsStateWithLifecycle()
    val defaultBrowserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDefaultBrowserState()
    }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val activeAccount = remember(accounts, settings.activeAccountId) {
        accounts.firstOrNull { it.id == settings.activeAccountId } ?: accounts.firstOrNull()
    }
    val activeAccountName = activeAccount?.displayName ?: "Personal"
    val activeAccountInitial = activeAccountName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P"
    val activeAccountColorHex = activeAccount?.avatarColorHex ?: 0xFF1D4ED8L
    val isBookmarked = remember(bookmarks, activeTab.url) {
        bookmarks.any { it.url == activeTab.url }
    }
    val totalBlocked = remember(tabs) { tabs.sumOf { it.blockedCount } }
    val autoDeleteLabel = remember(settings.tabAutoDeleteId) {
        (TabAutoDelete.entries.firstOrNull { it.id == settings.tabAutoDeleteId } ?: TabAutoDelete.NEVER).label
    }

    var startBookmarksWithAdd by remember { mutableStateOf(false) }
    var showWallpaperCropDialog by remember { mutableStateOf(false) }
    var clipboardCandidate by remember { mutableStateOf<String?>(null) }
    var isSplitFullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(overlay) {
        if (overlay == ActiveOverlay.None) isSplitFullscreen = false
    }

    LaunchedEffect(activeTab.url) {
        if (activeTab.url == MOBCOB_HOME_URL) {
            clipboardCandidate = runCatching {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val text = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                text?.takeIf { it.length in 3..160 && !it.contains('\n') }
            }.getOrNull()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.snackbar.collect { event ->
            val result = withTimeoutOrNull(event.durationMillis.coerceIn(3000L, 5000L)) {
                snackbarHostState.showSnackbar(
                    message = event.message,
                    actionLabel = event.actionLabel,
                    duration = SnackbarDuration.Indefinite
                )
            }
            if (result == SnackbarResult.ActionPerformed) {
                event.onAction?.invoke()
            } else if (result == null) {
                snackbarHostState.currentSnackbarData?.dismiss()
            }
        }
    }

    var pendingCameraCaptureUri by remember { mutableStateOf<Uri?>(null) }
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        val captureUri = pendingCameraCaptureUri
        pendingCameraCaptureUri = null
        val uris: Array<Uri>? = if (activityResult.resultCode == Activity.RESULT_OK) {
            val data = activityResult.data
            val clip = data?.clipData
            when {
                clip != null && clip.itemCount > 0 -> Array(clip.itemCount) { i -> clip.getItemAt(i).uri }
                data?.data != null -> arrayOf(data.data!!)
                captureUri != null -> arrayOf(captureUri)
                else -> null
            }
        } else {
            null
        }
        viewModel.onFileChooserResult(uris)
    }
    LaunchedEffect(Unit) {
        viewModel.fileChooserTrigger.collect { req ->
            val mimeMap = MimeTypeMap.getSingleton()
            val normalizedMimes = req.acceptTypes
                .flatMap { it.split(',') }
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .mapNotNull { token ->
                    when {
                        token.contains('/') -> token
                        token.startsWith('.') -> mimeMap.getMimeTypeFromExtension(token.removePrefix("."))
                        else -> mimeMap.getMimeTypeFromExtension(token)
                    }
                }
                .distinct()
            val primaryMime = if (normalizedMimes.size == 1) normalizedMimes.first() else "*/*"
            val wantsImage = normalizedMimes.isEmpty() || normalizedMimes.any { it.startsWith("image/") }
            val wantsVideo = normalizedMimes.isEmpty() || normalizedMimes.any { it.startsWith("video/") }

            fun launchChooser(allowCameraCapture: Boolean) {
                val extraIntents = mutableListOf<Intent>()
                var captureUri: Uri? = null
                if (allowCameraCapture && (wantsImage || wantsVideo)) {
                    val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
                    if (wantsVideo && !wantsImage) {
                        val vidFile = File(cameraDir, "capture_${System.currentTimeMillis()}.mp4")
                        captureUri = runCatching {
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", vidFile)
                        }.getOrNull()
                        if (captureUri != null) {
                            extraIntents += Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
                                putExtra(MediaStore.EXTRA_OUTPUT, captureUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                            }
                        }
                    } else {
                        val imgFile = File(cameraDir, "capture_${System.currentTimeMillis()}.jpg")
                        captureUri = runCatching {
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imgFile)
                        }.getOrNull()
                        if (captureUri != null) {
                            extraIntents += Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                                putExtra(MediaStore.EXTRA_OUTPUT, captureUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                            }
                        }
                    }
                }
                pendingCameraCaptureUri = captureUri
                val contentIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = primaryMime
                    if (normalizedMimes.size > 1) {
                        putExtra(Intent.EXTRA_MIME_TYPES, normalizedMimes.toTypedArray())
                    }
                    if (req.allowMultiple) {
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                }
                val chooser = Intent.createChooser(contentIntent, "Select or capture file").apply {
                    if (extraIntents.isNotEmpty()) {
                        putExtra(Intent.EXTRA_INITIAL_INTENTS, extraIntents.toTypedArray())
                    }
                }
                val launched = runCatching { fileChooserLauncher.launch(chooser); true }.getOrDefault(false)
                if (!launched) {
                    pendingCameraCaptureUri = null
                    viewModel.onFileChooserResult(null)
                    viewModel.emitSnackbar("No file picker app available")
                }
            }

            if (req.captureEnabled && (wantsImage || wantsVideo)) {
                val hasCamera = ContextCompat.checkSelfPermission(
                    context, android.Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasCamera) {
                    launchChooser(allowCameraCapture = true)
                } else {
                    viewModel.requestRuntimePermissionsIfNeeded(
                        arrayOf(android.Manifest.permission.CAMERA)
                    ) { resMap ->
                        launchChooser(allowCameraCapture = resMap[android.Manifest.permission.CAMERA] == true)
                    }
                }
            } else {
                val hasCamera = ContextCompat.checkSelfPermission(
                    context, android.Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                launchChooser(allowCameraCapture = hasCamera)
            }
        }
    }

    val runtimePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        viewModel.consumeRuntimePermissionResult(results)
    }
    LaunchedEffect(runtimePermReq) {
        runtimePermReq?.let { runtimePermLauncher.launch(it.permissions) }
    }

    val wallpaperImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomWallpaper(uri, isVideo = false) {
                showWallpaperCropDialog = true
            }
        }
    }

    val wallpaperVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomWallpaper(uri, isVideo = true) {
                showWallpaperCropDialog = true
            }
        }
    }

    DisposableEffect(fullscreenView) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            if (fullscreenView != null) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }

    BackHandler(enabled = fullscreenView != null || isOmniboxEditing || isFindActive || activeTab.canGoBack || activeTab.url != MOBCOB_HOME_URL) {
        when {
            fullscreenView != null -> viewModel.hideFullscreenView()
            isOmniboxEditing -> viewModel.closeOmnibox()
            isFindActive -> viewModel.closeFindInPage()
            else -> viewModel.goBack()
        }
    }

    fun sanitizeIfUrl(text: String): String {
        val trimmed = text.trim()
        return if (settings.stripTrackingOnCopy && (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true))) {
            UrlHelper.stripTrackingParams(trimmed)
        } else {
            text
        }
    }

    fun copyText(text: String, msg: String) {
        val clean = sanitizeIfUrl(text)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Mobcob", clean))
        val suffix = if (clean != text.trim()) " (cleaned)" else ""
        viewModel.emitSnackbar("$msg$suffix")
    }

    fun shareText(text: String, title: String = activeTab.title) {
        val clean = sanitizeIfUrl(text)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, clean)
        }
        context.startActivity(Intent.createChooser(intent, "Share"))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 840.dp
            val useTopToolbar = isExpanded || settings.toolbarPosition == ToolbarPosition.TOP.id
            val showTabStrip = isExpanded || settings.showTabStripOnCompact

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
            ) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        NavigationRailItem(
                            selected = overlay == ActiveOverlay.None && activeTab.url == MOBCOB_HOME_URL,
                            onClick = { viewModel.navigateToUrl(MOBCOB_HOME_URL) },
                            icon = { Icon(Icons.Outlined.Home, contentDescription = "Home") },
                            label = { Text("Home") }
                        )
                        NavigationRailItem(
                            selected = overlay == ActiveOverlay.Bookmarks,
                            onClick = { viewModel.setOverlay(ActiveOverlay.Bookmarks) },
                            icon = { Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Bookmarks") },
                            label = { Text("Marks") }
                        )
                        NavigationRailItem(
                            selected = overlay == ActiveOverlay.History,
                            onClick = { viewModel.setOverlay(ActiveOverlay.History) },
                            icon = { Icon(Icons.Outlined.History, contentDescription = "History") },
                            label = { Text("History") }
                        )
                        NavigationRailItem(
                            selected = overlay == ActiveOverlay.DownloadsOffline,
                            onClick = { viewModel.setOverlay(ActiveOverlay.DownloadsOffline) },
                            icon = { Icon(Icons.Outlined.CloudDownload, contentDescription = "Downloads") },
                            label = { Text("Files") }
                        )
                        NavigationRailItem(
                            selected = overlay == ActiveOverlay.Docs,
                            onClick = { viewModel.setOverlay(ActiveOverlay.Docs) },
                            icon = { Icon(Icons.Outlined.MenuBook, contentDescription = "Docs") },
                            label = { Text("Docs") }
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        NavigationRailItem(
                            selected = overlay == ActiveOverlay.Settings,
                            onClick = { viewModel.setOverlay(ActiveOverlay.Settings) },
                            icon = { Icon(Icons.Outlined.Settings, contentDescription = "Settings") },
                            label = { Text("Settings") }
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Top safe area & optional tab strip / top URL bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        if (showTabStrip) {
                            DesktopTabStrip(
                                tabs = tabs,
                                activeTabId = activeTab.id,
                                onSelectTab = viewModel::switchTab,
                                onCloseTab = viewModel::closeTab,
                                onNewTab = { viewModel.createNewTab() }
                            )
                        }
                        if (useTopToolbar) {
                            BrowserAddressBar(
                                tab = activeTab,
                                isBookmarked = isBookmarked,
                                showCompactNavIcons = true,
                                compactDensity = settings.compactToolbar,
                                onOmniboxClick = viewModel::openOmnibox,
                                onSiteInfoClick = { viewModel.setOverlay(ActiveOverlay.SiteInfo) },
                                onBack = viewModel::goBack,
                                onForward = viewModel::goForward,
                                onReloadOrStop = viewModel::reloadOrStop,
                                onToggleBookmark = viewModel::toggleBookmarkCurrentPage,
                                onOpenTabs = { viewModel.setOverlay(ActiveOverlay.Tabs) },
                                onOpenMenu = { viewModel.setOverlay(ActiveOverlay.Menu) },
                                tabCount = tabs.size,
                                onSwipeTab = viewModel::switchAdjacentTab,
                                onToggleMute = viewModel::toggleActivePageMute
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }

                    AnimatedVisibility(
                        visible = isFindActive,
                        enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        FindInPageBar(
                            query = findQuery,
                            matchIndex = findMatchIndex,
                            matchTotal = findMatchTotal,
                            onQueryChange = viewModel::updateFindQuery,
                            onPrev = { viewModel.findNext(false) },
                            onNext = { viewModel.findNext(true) },
                            onClose = viewModel::closeFindInPage
                        )
                    }

                    // Main Viewport with resizable Split-Pane Tool Dock
                    val splitOverlayActive = overlay in setOf(
                        ActiveOverlay.DevTools,
                        ActiveOverlay.Bookmarks,
                        ActiveOverlay.History,
                        ActiveOverlay.DownloadsOffline,
                        ActiveOverlay.Settings,
                        ActiveOverlay.Docs,
                        ActiveOverlay.Diagnostics,
                        ActiveOverlay.Passwords,
                        ActiveOverlay.Accounts,
                        ActiveOverlay.Reader,
                        ActiveOverlay.Licenses,
                        ActiveOverlay.PythonLab
                    )
                    val density = LocalDensity.current

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clipToBounds()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        val totalDimPx = with(density) {
                            (if (isExpanded) maxWidth else maxHeight).toPx().coerceAtLeast(1f)
                        }

                        val activeTabIdState = rememberUpdatedState(activeTab.id)
                        val activeTabPrivateState = rememberUpdatedState(activeTab.isPrivate)
                        val activeTabDesktopState = rememberUpdatedState(activeTab.isDesktopMode)
                        val activeTabUrlState = rememberUpdatedState(activeTab.url)
                        val activeEngineState = rememberUpdatedState(settings.browserEngine)
                        val liveWebViewPane = remember {
                            movableContentOf<Modifier> { webViewMod ->
                                val tabId = activeTabIdState.value
                                val tabPrivate = activeTabPrivateState.value
                                val tabDesktop = activeTabDesktopState.value
                                val tabUrl = activeTabUrlState.value
                                val useGecko = activeEngineState.value == BrowserEngine.GECKOVIEW.id
                                key(tabId, useGecko) {
                                    if (useGecko) {
                                        AndroidView(
                                            factory = { ctx ->
                                                org.mozilla.geckoview.GeckoView(ctx).apply {
                                                    layoutParams = FrameLayout.LayoutParams(
                                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                                        ViewGroup.LayoutParams.MATCH_PARENT
                                                    )
                                                    viewModel.geckoPool.attachToView(
                                                        geckoView = this,
                                                        context = ctx,
                                                        tabId = tabId,
                                                        isPrivate = tabPrivate,
                                                        isDesktop = tabDesktop,
                                                        targetUrl = tabUrl,
                                                        settingsProvider = { viewModel.settings.value },
                                                        callbacks = viewModel.geckoCallbacks
                                                    )
                                                }
                                            },
                                            update = { gv ->
                                                if (gv.layoutParams?.width != ViewGroup.LayoutParams.MATCH_PARENT ||
                                                    gv.layoutParams?.height != ViewGroup.LayoutParams.MATCH_PARENT
                                                ) {
                                                    gv.layoutParams = FrameLayout.LayoutParams(
                                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                                        ViewGroup.LayoutParams.MATCH_PARENT
                                                    )
                                                }
                                                viewModel.geckoPool.attachToView(
                                                    geckoView = gv,
                                                    context = gv.context,
                                                    tabId = tabId,
                                                    isPrivate = tabPrivate,
                                                    isDesktop = tabDesktop,
                                                    targetUrl = tabUrl,
                                                    settingsProvider = { viewModel.settings.value },
                                                    callbacks = viewModel.geckoCallbacks
                                                )
                                            },
                                            onRelease = { gv ->
                                                viewModel.geckoPool.detachFromView(gv)
                                            },
                                            modifier = webViewMod
                                        )
                                    } else {
                                        AndroidView(
                                            factory = { ctx ->
                                                val wv = viewModel.webViewPool.getOrCreate(
                                                    context = ctx,
                                                    tabId = tabId,
                                                    isPrivate = tabPrivate,
                                                    isDesktop = tabDesktop,
                                                    settingsProvider = { viewModel.settings.value },
                                                    callbacks = viewModel.webCallbacks
                                                )
                                                (wv.parent as? ViewGroup)?.removeView(wv)
                                                wv.layoutParams = FrameLayout.LayoutParams(
                                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                                    ViewGroup.LayoutParams.MATCH_PARENT
                                                )
                                                if (wv.url.isNullOrBlank() && tabUrl != MOBCOB_HOME_URL) {
                                                    wv.loadUrl(tabUrl)
                                                }
                                                wv
                                            },
                                            update = { wv ->
                                                if (wv.layoutParams?.width != ViewGroup.LayoutParams.MATCH_PARENT ||
                                                    wv.layoutParams?.height != ViewGroup.LayoutParams.MATCH_PARENT
                                                ) {
                                                    wv.layoutParams = FrameLayout.LayoutParams(
                                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                                        ViewGroup.LayoutParams.MATCH_PARENT
                                                    )
                                                }
                                                if (wv.url.isNullOrBlank() && tabUrl != MOBCOB_HOME_URL) {
                                                    wv.loadUrl(tabUrl)
                                                }
                                            },
                                            modifier = webViewMod
                                        )
                                    }
                                }
                            }
                        }

                        val renderWebPane: @Composable (Modifier) -> Unit = { webMod ->
                            Box(modifier = webMod.clipToBounds().background(MaterialTheme.colorScheme.background)) {
                        val paneKey = Pair(
                            activeTab.id,
                            when (activeTab.url) {
                                MOBCOB_HOME_URL -> 0
                                MOBCOB_PYTHON_URL -> 1
                                else -> 2
                            }
                        )
                        AnimatedContent(
                            targetState = paneKey,
                            transitionSpec = {
                                (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                                    scaleIn(initialScale = 0.985f, animationSpec = tween(220, easing = FastOutSlowInEasing)))
                                    .togetherWith(fadeOut(tween(140)))
                            },
                            modifier = Modifier.fillMaxSize(),
                            label = "browser_pane_transition"
                        ) { (_, mode) ->
                            when (mode) {
                                0 -> {
                                    StartPage(
                                        settings = settings,
                                        isPrivate = activeTab.isPrivate,
                                        isOnline = isOnline,
                                        totalBlockedTrackers = totalBlocked,
                                        pinnedBookmarks = pinnedBookmarks,
                                        recentHistory = history,
                                        clipboardCandidate = clipboardCandidate,
                                        activeAccountInitial = activeAccountInitial,
                                        activeAccountColorHex = activeAccountColorHex,
                                        onOpenAccounts = { viewModel.setOverlay(ActiveOverlay.Accounts) },
                                        onOpenWallpapers = { viewModel.setOverlay(ActiveOverlay.Settings) },
                                        onSearchClick = viewModel::openOmnibox,
                                        onOpenUrl = { urlOrQuery ->
                                            clipboardCandidate = null
                                            viewModel.navigateToInput(urlOrQuery)
                                        },
                                        onOpenInNewTab = { url -> viewModel.createNewTab(url = url, isPrivate = activeTab.isPrivate) },
                                        onDeleteShortcut = viewModel::removeShortcutWithUndo,
                                        onRenameShortcut = { bm, newTitle -> viewModel.renameBookmark(bm.id, newTitle) },
                                        onToggleLockShortcut = viewModel::toggleLockBookmark,
                                        onReorderShortcuts = viewModel::reorderPinnedBookmarks,
                                        onOpenBookmarks = {
                                            startBookmarksWithAdd = false
                                            viewModel.setOverlay(ActiveOverlay.Bookmarks)
                                        },
                                        onOpenHistory = { viewModel.setOverlay(ActiveOverlay.History) },
                                        onOpenDownloads = { viewModel.setOverlay(ActiveOverlay.DownloadsOffline) },
                                        onOpenOffline = { viewModel.setOverlay(ActiveOverlay.DownloadsOffline) },
                                        onAddShortcut = {
                                            startBookmarksWithAdd = true
                                            viewModel.setOverlay(ActiveOverlay.Bookmarks)
                                        },
                                        isBatterySaverActive = isBatterySaverActive
                                    )
                                }

                                1 -> {
                                    PythonLabScreen(
                                        code = pythonCode,
                                        onCodeChange = viewModel::updatePythonCode,
                                        onDismiss = { viewModel.navigateToUrl(MOBCOB_HOME_URL) },
                                        embeddedInTab = true
                                    )
                                }

                                else -> {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        liveWebViewPane(Modifier.fillMaxSize())
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = activeTab.errorState.kind != PageErrorKind.NONE,
                                            enter = fadeIn(tween(180)),
                                            exit = fadeOut(tween(160))
                                        ) {
                                            AnimatedErrorPage(
                                                error = activeTab.errorState,
                                                onRetry = viewModel::reloadOrStop,
                                                onGoHome = { viewModel.navigateToUrl(MOBCOB_HOME_URL) },
                                                onOpenOffline = { viewModel.setOverlay(ActiveOverlay.DownloadsOffline) },
                                                onUpgradeHttps = { upgraded -> viewModel.navigateToUrl(upgraded) },
                                                onAllowHttpOnce = { viewModel.allowHttpOnceAndLoad(it) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Optional safety banner for suspicious HTTP links / phishing heuristics (off by default)
                        val urlAssessment = remember(activeTab.url, activeTab.blockedCount) {
                            SecurityScanner.scanUrl(activeTab.url, activeTab.blockedCount)
                        }
                        val activeHost = remember(activeTab.url) { UrlHelper.displayHost(activeTab.url) }
                        val showRiskAlert = settings.safetyAlertsEnabled &&
                            !UrlHelper.isInternalUrl(activeTab.url) &&
                            activeTab.errorState.kind == PageErrorKind.NONE &&
                            urlAssessment.level != RiskLevel.SAFE &&
                            activeTab.url !in dismissedRiskKeys &&
                            activeHost !in dismissedRiskKeys
                        val riskBannerColor = if (urlAssessment.level == RiskLevel.DANGER) RoseDanger else WarningAmber

                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp, start = 12.dp, end = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AnimatedVisibility(
                                visible = showRiskAlert,
                                enter = slideInVertically { -it } + fadeIn(),
                                exit = slideOutVertically { -it } + fadeOut()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .border(1.dp, riskBannerColor.copy(alpha = 0.55f), RoundedCornerShape(99.dp))
                                        .clickable { viewModel.setOverlay(ActiveOverlay.SiteInfo) }
                                        .testTag("suspicious_link_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.WarningAmber,
                                            contentDescription = "Safety alert",
                                            tint = riskBannerColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = urlAssessment.summary,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = riskBannerColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        IconButton(onClick = { viewModel.dismissSecurityBannerFor(activeTab.url) }) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Dismiss safety alert",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Helpful pill when On-Request JS policy pauses scripts on a webpage
                            AnimatedVisibility(
                                visible = !UrlHelper.isInternalUrl(activeTab.url) &&
                                    activeTab.errorState.kind == PageErrorKind.NONE &&
                                    settings.jsPolicy == JsPolicy.ON_REQUEST.id &&
                                    !viewModel.effectiveJsForTab(activeTab),
                                enter = slideInVertically { -it } + fadeIn(tween(180)),
                                exit = slideOutVertically { -it } + fadeOut(tween(140))
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shadowElevation = 4.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Scripts paused on this site",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        TextButton(onClick = { viewModel.toggleTabSiteJs(true) }) {
                                            Text("Allow JS")
                                        }
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(bottom = Space.xs),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AnimatedVisibility(
                                visible = pageAudio.isVisible,
                                enter = slideInVertically(
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                ) { it / 2 } + fadeIn(),
                                exit = slideOutVertically { it / 2 } + fadeOut()
                            ) {
                                PageAudioBar(
                                    state = pageAudio,
                                    onTogglePlay = viewModel::togglePageAudioPlay,
                                    onChangeSpeed = viewModel::setPageAudioSpeed,
                                    onDownloadAudio = viewModel::downloadPageAudio,
                                    onClose = viewModel::closePageAudio
                                )
                            }
                        }
                            }
                        }

                        val renderSplitDock: @Composable () -> Unit = {
                            val (dockTitle, dockIcon, dockAccent) = when (overlay) {
                                ActiveOverlay.DevTools -> Triple("DevTools", Icons.Outlined.Code, Color(0xFF0284C7))
                                ActiveOverlay.Diagnostics -> Triple("Web APIs (${diagnosticsReport.totalWindowProps})", Icons.Outlined.Terminal, Color(0xFF0F766E))
                                ActiveOverlay.Bookmarks -> Triple("Bookmarks", Icons.Outlined.BookmarkBorder, Color(0xFFD97706))
                                ActiveOverlay.History -> Triple("History", Icons.Outlined.History, Color(0xFF0369A1))
                                ActiveOverlay.DownloadsOffline -> Triple("Downloads & Offline", Icons.Outlined.CloudDownload, Color(0xFF059669))
                                ActiveOverlay.Settings -> Triple("Settings", Icons.Outlined.Palette, MaterialTheme.colorScheme.primary)
                                ActiveOverlay.Docs -> Triple("Docs", Icons.Outlined.MenuBook, Color(0xFF0F766E))
                                ActiveOverlay.Licenses -> Triple("Licenses", Icons.Outlined.Gavel, Color(0xFFB45309))
                                ActiveOverlay.Passwords -> Triple("Passwords", Icons.Outlined.Lock, Color(0xFF7C3AED))
                                ActiveOverlay.Accounts -> Triple("Profiles", Icons.Outlined.PersonOutline, MaterialTheme.colorScheme.primary)
                                ActiveOverlay.Reader -> Triple("Reader", Icons.Outlined.MenuBook, Color(0xFF0F766E))
                                ActiveOverlay.PythonLab -> Triple("mobcob://python", Icons.Outlined.Code, Color(0xFF4338CA))
                                else -> Triple("", Icons.Outlined.Public, MaterialTheme.colorScheme.primary)
                            }
                            SplitToolDock(
                                title = dockTitle,
                                icon = dockIcon,
                                accent = dockAccent,
                                isExpandedScreen = isExpanded,
                                totalDimensionPx = totalDimPx,
                                isFullscreen = isSplitFullscreen,
                                onToggleFullscreen = { isSplitFullscreen = !isSplitFullscreen },
                                onClose = viewModel::closeOverlay,
                                canGoBack = activeTab.canGoBack || !UrlHelper.isInternalUrl(activeTab.url),
                                canGoForward = activeTab.canGoForward,
                                onBack = viewModel::goBack,
                                onForward = viewModel::goForward,
                                modifier = Modifier
                                    .consumeWindowInsets(WindowInsets.statusBars)
                                    .consumeWindowInsets(WindowInsets.navigationBars)
                            ) {
                                AnimatedContent(
                                    targetState = overlay,
                                    transitionSpec = {
                                        (fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                                            slideInHorizontally(tween(200)) { it / 16 })
                                            .togetherWith(
                                                fadeOut(tween(130)) +
                                                    slideOutHorizontally(tween(150)) { -it / 16 }
                                            )
                                    },
                                    label = "split_dock_content_transition"
                                ) { currentDockOverlay ->
                                when (currentDockOverlay) {
                                    ActiveOverlay.Bookmarks -> BookmarksSheet(
                                        bookmarks = bookmarks,
                                        startWithAddDialog = startBookmarksWithAdd,
                                        onOpenUrl = { url -> startBookmarksWithAdd = false; viewModel.navigateToUrl(url) },
                                        onAddBookmark = viewModel::addBookmark,
                                        onUpdateBookmark = viewModel::updateBookmark,
                                        onDeleteBookmark = viewModel::deleteBookmark,
                                        onDismiss = { startBookmarksWithAdd = false; viewModel.closeOverlay() }
                                    )
                                    ActiveOverlay.History -> HistorySheet(
                                        history = history,
                                        historyLockEnabled = settings.historyLockEnabled,
                                        isVaultUnlocked = isVaultUnlocked,
                                        isEncryptedAtRest = settings.encryptHistoryAtRest,
                                        onUnlockAttempt = viewModel::unlockHistoryVault,
                                        onLockVault = viewModel::lockHistoryVault,
                                        onSetupVaultPin = viewModel::setupHistoryPin,
                                        onResetVault = viewModel::resetHistoryVault,
                                        onOpenUrl = { viewModel.navigateToUrl(it) },
                                        onDeleteItem = viewModel::deleteHistoryItem,
                                        onClearHistory = viewModel::clearHistory,
                                        onDismiss = viewModel::closeOverlay
                                    )
                                    ActiveOverlay.DownloadsOffline -> DownloadsOfflineSheet(
                                        downloads = downloads,
                                        archives = archives,
                                        onOpenArchive = viewModel::openOfflineArchive,
                                        onDeleteArchive = viewModel::deleteOfflineArchive,
                                        onDeleteDownload = viewModel::deleteDownload,
                                        onOpenDownloadUrl = { viewModel.navigateToUrl(it) },
                                        onDismiss = viewModel::closeOverlay
                                    )
                                    ActiveOverlay.PythonLab -> PythonLabScreen(
                                        code = pythonCode,
                                        onCodeChange = viewModel::updatePythonCode,
                                        onDismiss = viewModel::closeOverlay,
                                        embeddedInTab = true
                                    )
                                    ActiveOverlay.Diagnostics -> DiagnosticsSheet(
                                        items = diagnostics,
                                        isRunning = isRunningDiagnostics,
                                        onRefresh = viewModel::runWebApiDiagnostics,
                                        onDismiss = viewModel::closeOverlay,
                                        report = diagnosticsReport,
                                        isGeckoEngine = settings.browserEngine == BrowserEngine.GECKOVIEW.id
                                    )
                                    ActiveOverlay.Docs -> DocsSheet(
                                        activeWorkers = viewModel.activeWorkerCount(),
                                        maxWorkers = settings.maxLiveWorkers,
                                        onOpenDiagnostics = { viewModel.setOverlay(ActiveOverlay.Diagnostics) },
                                        onOpenLicenses = { viewModel.setOverlay(ActiveOverlay.Licenses) },
                                        onOpenPythonLab = { viewModel.navigateToUrl(MOBCOB_PYTHON_URL) },
                                        onDismiss = viewModel::closeOverlay
                                    )
                                    ActiveOverlay.Licenses -> LicensesSheet(onDismiss = viewModel::closeOverlay)
                                    ActiveOverlay.Settings -> SettingsSheet(
                                        settings = settings,
                                        activeAccountName = activeAccountName,
                                        activeAccountColorHex = activeAccountColorHex,
                                        activeWorkers = viewModel.activeWorkerCount(),
                                        sitePermissions = sitePermissions,
                                        onUpdateSettings = viewModel::updateSettings,
                                        onSwitchEngine = viewModel::switchEngine,
                                        onPickWallpaperImage = {
                                            wallpaperImagePicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onPickWallpaperVideo = {
                                            wallpaperVideoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                            )
                                        },
                                        onOpenWallpaperCrop = { showWallpaperCropDialog = true },
                                        onOpenAccounts = { viewModel.setOverlay(ActiveOverlay.Accounts) },
                                        onOpenPasswords = { viewModel.setOverlay(ActiveOverlay.Passwords) },
                                        onSetupHistoryPin = viewModel::setupHistoryPin,
                                        onDisableHistoryLock = viewModel::disableHistoryLock,
                                        onDeleteSitePermission = viewModel::deleteSitePermission,
                                        onWipeCookiesNow = { viewModel.wipeCookiesNow(showToast = true) },
                                        onClearBrowsingData = viewModel::clearBrowsingData,
                                        onOpenDocs = { viewModel.setOverlay(ActiveOverlay.Docs) },
                                        onOpenLicenses = { viewModel.setOverlay(ActiveOverlay.Licenses) },
                                        onOpenDownloads = { viewModel.setOverlay(ActiveOverlay.DownloadsOffline) },
                                        onOpenAbout = { viewModel.setOverlay(ActiveOverlay.About) },
                                        onOpenDevTools = viewModel::openDevTools,
                                        onDismiss = viewModel::closeOverlay,
                                        isDefaultBrowser = isDefaultBrowser,
                                        onRequestDefaultBrowser = {
                                            runCatching {
                                                defaultBrowserLauncher.launch(ExternalAppRouter.buildDefaultBrowserRoleIntent(context))
                                            }
                                        },
                                        isOsPowerSaveMode = isOsPowerSaveMode,
                                        isBatterySaverActive = isBatterySaverActive,
                                        memoryTelemetry = memoryTelemetry,
                                        onUpdateGradient = viewModel::updateWallpaperGradient
                                    )
                                    ActiveOverlay.Passwords -> PasswordsSheet(
                                        passwords = passwords,
                                        currentSiteHost = UrlHelper.displayHost(activeTab.url),
                                        currentSiteUrl = activeTab.url,
                                        onSavePassword = viewModel::savePassword,
                                        onDecrypt = viewModel::decryptPassword,
                                        onCopy = { label, value -> copyText(value, "$label copied") },
                                        onDelete = viewModel::deletePassword,
                                        onDismiss = viewModel::closeOverlay
                                    )
                                    ActiveOverlay.Accounts -> AccountsSheet(
                                        accounts = accounts,
                                        activeAccountId = settings.activeAccountId,
                                        onSwitchAccount = viewModel::switchAccount,
                                        onAddAccount = viewModel::addAccount,
                                        onDeleteAccount = viewModel::deleteAccount,
                                        onOpenPasswords = { viewModel.setOverlay(ActiveOverlay.Passwords) },
                                        onDismiss = viewModel::closeOverlay
                                    )
                                    ActiveOverlay.Reader -> ReaderModeSheet(
                                        article = readerArticle,
                                        isLoading = isReaderLoading,
                                        onDownloadAudio = viewModel::downloadArticleAudio,
                                        onDismiss = viewModel::closeOverlay
                                    )
                                    ActiveOverlay.DevTools -> DevToolsSheet(
                                        tab = activeTab,
                                        consoleLogs = consoleLogs,
                                        domNodes = domNodes,
                                        storageItems = storageItems,
                                        perfSnapshot = perfSnapshot,
                                        isLoading = isDevToolsLoading,
                                        onRefresh = viewModel::refreshDevTools,
                                        onRunJs = viewModel::runDevToolsConsoleJs,
                                        onClearConsole = viewModel::clearConsoleLogs,
                                        onHighlightSelector = viewModel::highlightDomSelector,
                                        onSaveStorage = viewModel::upsertStorageEntry,
                                        onDeleteStorage = viewModel::deleteStorageEntry,
                                        onCopyText = { value, msg -> copyText(value, msg) },
                                        onDismiss = viewModel::closeOverlay
                                    )
                                    else -> Unit
                                }
                                }
                            }
                        }

                        if (!splitOverlayActive) {
                            renderWebPane(Modifier.fillMaxSize())
                        } else if (isExpanded) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                renderWebPane(Modifier.weight(1f).fillMaxHeight())
                                renderSplitDock()
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (!isSplitFullscreen) {
                                    renderWebPane(Modifier.weight(1f).fillMaxWidth())
                                }
                                renderSplitDock()
                            }
                        }
                    }

                    if (!useTopToolbar) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            BrowserAddressBar(
                                tab = activeTab,
                                isBookmarked = isBookmarked,
                                showCompactNavIcons = false,
                                compactDensity = settings.compactToolbar,
                                onOmniboxClick = viewModel::openOmnibox,
                                onSiteInfoClick = { viewModel.setOverlay(ActiveOverlay.SiteInfo) },
                                onBack = viewModel::goBack,
                                onForward = viewModel::goForward,
                                onReloadOrStop = viewModel::reloadOrStop,
                                onToggleBookmark = viewModel::toggleBookmarkCurrentPage,
                                onOpenTabs = { viewModel.setOverlay(ActiveOverlay.Tabs) },
                                onOpenMenu = { viewModel.setOverlay(ActiveOverlay.Menu) },
                                tabCount = tabs.size,
                                onSwipeTab = viewModel::switchAdjacentTab,
                                onToggleMute = viewModel::toggleActivePageMute
                            )
                            BrowserBottomNavBar(
                                tab = activeTab,
                                tabCount = tabs.size,
                                compactDensity = settings.compactToolbar,
                                onBack = viewModel::goBack,
                                onForward = viewModel::goForward,
                                onHome = { viewModel.navigateToUrl(MOBCOB_HOME_URL) },
                                onOpenTabs = { viewModel.setOverlay(ActiveOverlay.Tabs) },
                                onOpenMenu = { viewModel.setOverlay(ActiveOverlay.Menu) }
                            )
                        }
                    } else {
                        // Balanced bottom safe inset when URL bar is at the top so the WebView
                        // never bleeds behind Android system navigation buttons or gesture sensors
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .windowInsetsPadding(
                                    WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom)
                                )
                        )
                    }
                }
            }
        }

        // Omnibox editing overlay with clean glass design & smooth slide/fade transition
        AnimatedVisibility(
            visible = isOmniboxEditing,
            enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) + slideInVertically(tween(210, easing = FastOutSlowInEasing)) { -it / 10 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(150)) { -it / 12 }
        ) {
            val activeEngine = SearchEngine.entries.firstOrNull { it.id == settings.searchEngine } ?: SearchEngine.DUCKDUCKGO
            OmniboxOverlay(
                query = omniboxText,
                searchEngine = activeEngine,
                customSearchName = settings.customSearchName,
                isTabPrivate = activeTab.isPrivate,
                clipboardCandidate = clipboardCandidate,
                onQueryChange = viewModel::onOmniboxTextChange,
                suggestions = viewModel.buildSuggestions(omniboxText, liveSuggestions),
                onFillQuery = { viewModel.onOmniboxTextChange(it) },
                onSubmit = { viewModel.navigateToInput(it) },
                onPrivateSubmit = { viewModel.openPrivateSearch(it) },
                onDismiss = viewModel::closeOmnibox
            )
        }

        // Full modal overlays (Tabs, 3-dots Menu, SiteInfo, About) — all other tools dock in SplitToolDock!
        AnimatedVisibility(
            visible = overlay == ActiveOverlay.Tabs,
            enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)) +
                slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 14 },
            exit = fadeOut(tween(140)) +
                scaleOut(targetScale = 0.95f, animationSpec = tween(140)) +
                slideOutVertically(tween(140)) { it / 16 }
        ) {
            TabSwitcherSheet(
                tabs = tabs,
                activeTabId = activeTab.id,
                selectedFolder = selectedFolder,
                autoDeleteLabel = autoDeleteLabel,
                canReopenClosed = viewModel.canReopenClosedTab(),
                onSelectFolder = viewModel::setSelectedTabFolder,
                onSelectTab = viewModel::switchTab,
                onCloseTab = viewModel::closeTab,
                onPinTab = viewModel::togglePinTab,
                onDuplicateTab = viewModel::duplicateTab,
                onMoveTabToFolder = viewModel::moveTabToGroup,
                onMergeTabsIntoFolder = viewModel::mergeTabsIntoFolder,
                onNewTab = { isPriv, folder -> viewModel.createNewTab(isPrivate = isPriv, groupName = folder) },
                onReopenClosed = viewModel::reopenLastClosedTab,
                onCloseAll = viewModel::closeAllTabs,
                onDismiss = viewModel::closeOverlay
            )
        }

        when (overlay) {

            ActiveOverlay.Menu -> BrowserMenuSheet(
                tab = activeTab,
                isBookmarked = isBookmarked,
                activeAccountName = activeAccountName,
                activeAccountColorHex = activeAccountColorHex,
                onDismiss = viewModel::closeOverlay,
                onNewTab = { viewModel.createNewTab(isPrivate = false) },
                onNewPrivateTab = { viewModel.createNewTab(isPrivate = true) },
                onToggleBookmark = viewModel::toggleBookmarkCurrentPage,
                onSaveOffline = viewModel::saveCurrentPageOffline,
                onOpenReader = viewModel::openReaderMode,
                onOpenPageAudio = viewModel::openPageAudio,
                onFindInPage = viewModel::openFindInPage,
                onToggleDesktop = viewModel::toggleDesktopMode,
                onOpenSiteInfo = { viewModel.setOverlay(ActiveOverlay.SiteInfo) },
                onShare = { shareText(activeTab.url) },
                onCopyUrl = { copyText(activeTab.url, "Address copied") },
                onOpenBookmarks = { viewModel.setOverlay(ActiveOverlay.Bookmarks) },
                onOpenHistory = { viewModel.setOverlay(ActiveOverlay.History) },
                onOpenDownloads = { viewModel.setOverlay(ActiveOverlay.DownloadsOffline) },
                onOpenPasswords = { viewModel.setOverlay(ActiveOverlay.Passwords) },
                onOpenAccounts = { viewModel.setOverlay(ActiveOverlay.Accounts) },
                onBurnSession = viewModel::burnSession,
                onOpenDocs = { viewModel.setOverlay(ActiveOverlay.Docs) },
                onOpenLicenses = { viewModel.setOverlay(ActiveOverlay.Licenses) },
                onOpenSettings = { viewModel.setOverlay(ActiveOverlay.Settings) },
                onOpenAbout = { viewModel.setOverlay(ActiveOverlay.About) },
                oledDarkMode = settings.oledDarkMode,
                grayscaleMode = settings.grayscaleMode,
                canReopenClosed = viewModel.canReopenClosedTab(),
                onToggleOledDark = viewModel::toggleOledDarkMode,
                onToggleGrayscale = viewModel::toggleGrayscaleMode,
                onTranslatePage = { viewModel.translateUrl(activeTab.url) },
                onPrintPage = { viewModel.printCurrentPage(context) },
                onReopenClosed = viewModel::reopenLastClosedTab,
                onOpenDevTools = viewModel::openDevTools,
                textZoomPercent = settings.textZoomPercent,
                onZoomIn = { viewModel.adjustPageZoom(10) },
                onZoomOut = { viewModel.adjustPageZoom(-10) },
                onZoomReset = viewModel::resetPageZoom,
                onToggleMute = viewModel::toggleActivePageMute,
                onScrollTop = { viewModel.scrollPage(toBottom = false) },
                onScrollBottom = { viewModel.scrollPage(toBottom = true) }
            )

            ActiveOverlay.SiteInfo -> SiteInfoSheet(
                tab = activeTab,
                certInfo = viewModel.getActiveCertificateInfo(),
                effectiveJsEnabled = viewModel.effectiveJsForTab(activeTab),
                effectiveCookiesEnabled = activeTab.siteCookiesAllowed ?: settings.acceptCookies,
                effectiveAdBlockEnabled = activeTab.siteAdBlockEnabled ?: settings.adBlockerEnabled,
                onToggleSiteJs = viewModel::toggleTabSiteJs,
                onToggleSiteCookies = viewModel::toggleTabSiteCookies,
                onToggleSiteAdBlock = viewModel::toggleTabSiteAdBlock,
                onToggleDesktop = viewModel::toggleDesktopMode,
                onClearSiteData = viewModel::clearActiveSiteData,
                onCopyUrl = { copyText(activeTab.url, "Address copied") },
                onShare = { shareText(activeTab.url) },
                onSaveOffline = viewModel::saveCurrentPageOffline,
                onDismiss = viewModel::closeOverlay,
                onToggleMute = viewModel::toggleActivePageMute,
                onOpenInExternalBrowser = {
                    if (!ExternalAppRouter.openInExternalBrowser(context, activeTab.url)) {
                        viewModel.emitSnackbar("No other browser installed to open this page")
                    }
                }
            )

            ActiveOverlay.About -> AboutMobcobDialog(onDismiss = viewModel::closeOverlay)
            else -> Unit
        }

        // Clean Brave/Chrome-style Link / Image / Media Action Panel
        contextTarget?.let { target ->
            ContextActionSheet(
                target = target,
                onOpenPage = { url -> viewModel.navigateToUrl(url) },
                onOpenNewTab = { url -> viewModel.createNewTab(url = url, isPrivate = false, switchTo = true) },
                onOpenBackgroundTab = { url -> viewModel.openInBackgroundTab(url, isPrivate = activeTab.isPrivate) },
                onOpenPrivateTab = { url -> viewModel.createNewTab(url = url, isPrivate = true, switchTo = true) },
                onOpenExternal = { url ->
                    if (!ExternalAppRouter.openExplicitlyInExternalApp(context, url)) {
                        viewModel.emitSnackbar("No external app found for this link")
                    }
                },
                onDownload = { url -> viewModel.requestDownload(url) },
                onBookmarkUrl = { title, url -> viewModel.bookmarkUrl(title, url, isPinned = false) },
                onCopyText = { text, msg -> copyText(text, msg) },
                onShare = { url -> shareText(url) },
                onSearchText = { q -> viewModel.searchWebFor(q, inNewTab = true) },
                onReverseImageSearch = viewModel::reverseImageSearch,
                onDismiss = viewModel::dismissContextPanel
            )
        }

        // Native HTML5 fullscreen video container (system video player controls only)
        fullscreenView?.let { fsView ->
            BackHandler(onBack = viewModel::hideFullscreenView)
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        addView(
                            fsView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            )
        }

        // Frosted web JS dialogs
        jsDialog?.let { dlg ->
            AppleJsDialogSheet(
                state = dlg,
                onConfirm = { promptVal -> viewModel.confirmJsDialog(promptVal) },
                onCancel = { viewModel.cancelPendingJsDialog() }
            )
        }

        // Download safety scanner Apple-style warning modal
        pendingDownloadWarning?.let { warning ->
            val accent = if (warning.assessment.level == RiskLevel.DANGER) Color(0xFFDC2626) else WarningAmber
            ApplePromptDialog(
                icon = Icons.Outlined.WarningAmber,
                accent = accent,
                title = warning.assessment.summary,
                badgeText = if (warning.assessment.level == RiskLevel.DANGER) "HIGH RISK" else "SAFETY CHECK",
                confirmLabel = "Download anyway",
                dismissLabel = "Cancel (Safe)",
                confirmIsPrimary = false,
                onConfirm = viewModel::confirmPendingDownload,
                onDismiss = viewModel::dismissPendingDownload
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = warning.fileName,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        warning.assessment.reasons.forEach { reason ->
                            Text(
                                text = "• $reason",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "Checked locally with on-device safety heuristics.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Per-site WebRTC / Geolocation Apple-style permission modal
        pendingPrompt?.let { prompt ->
            var rememberChoice by remember { mutableStateOf(true) }
            ApplePromptDialog(
                icon = Icons.Outlined.Lock,
                accent = MaterialTheme.colorScheme.primary,
                title = "Permission Request",
                badgeText = prompt.host,
                confirmLabel = stringResource(R.string.permission_allow),
                dismissLabel = stringResource(R.string.permission_deny),
                confirmIsPrimary = true,
                onConfirm = { prompt.onDecision(true, rememberChoice) },
                onDismiss = { prompt.onDecision(false, rememberChoice) }
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(Space.sm),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "This site wants to ${prompt.label}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { rememberChoice = !rememberChoice }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Checkbox(checked = rememberChoice, onCheckedChange = { rememberChoice = it })
                            Text(
                                stringResource(R.string.permission_remember),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Cinematic Private Browsing shatter-and-shield transition
        if (showPrivateTransition) {
            PrivateTransitionOverlay(
                onFinished = viewModel::dismissPrivateTransition
            )
        }

        // Smooth Account Switch / Burn Session Wash sweep overlay
        washOverlay?.let { wash ->
            AccountWashOverlay(
                title = wash.title,
                subtitle = wash.subtitle,
                accentColor = Color(wash.accentColorHex),
                onFinished = viewModel::dismissWashOverlay
            )
        }

        // Custom photo/video wallpaper crop & framing studio
        if (showWallpaperCropDialog) {
            WallpaperCropDialog(
                settings = settings,
                onSave = { scale, offsetX, offsetY, dimAlpha, autoplay ->
                    viewModel.updateWallpaperFraming(scale, offsetX, offsetY, dimAlpha, autoplay)
                    showWallpaperCropDialog = false
                },
                onDismiss = { showWallpaperCropDialog = false }
            )
        }

        // Top-level Undo Snackbar always visible above StartPage, HistorySheet, and BookmarksSheet
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = Space.md, vertical = 12.dp)
        )
    }
}

@Composable
private fun OmniboxOverlay(
    query: String,
    searchEngine: SearchEngine,
    customSearchName: String,
    isTabPrivate: Boolean,
    clipboardCandidate: String?,
    onQueryChange: (String) -> Unit,
    suggestions: List<com.example.data.OmniboxSuggestion>,
    onFillQuery: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onPrivateSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    var privateSearchMode by remember(isTabPrivate) { mutableStateOf(isTabPrivate) }
    val cappedSuggestions = remember(suggestions) { suggestions.take(15) }
    val engineLabel = if (searchEngine == SearchEngine.CUSTOM) customSearchName else searchEngine.label

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val activeSubmit: (String) -> Unit = { input ->
        if (privateSearchMode) onPrivateSubmit(input) else onSubmit(input)
    }

    MobcobAmbientBackdrop(
        isPrivate = privateSearchMode,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact, crisp mobile search header
            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SpringIconButton(
                    onClick = onDismiss,
                    kickTranslationX = -8f,
                    kickRotation = -10f,
                    modifier = Modifier.testTag("omnibox_back_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(
                                width = 0.9.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                GlassSearchPill(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = if (privateSearchMode) "Private search · $engineLabel" else "Search $engineLabel or enter URL",
                    leading = {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .bouncePress(pressedScale = 0.84f, enableHaptic = true) {
                                    if (query.isNotBlank()) activeSubmit(query)
                                }
                        ) {
                            SearchEngineLogo(engine = searchEngine, size = 22.dp)
                        }
                    },
                    trailing = {
                        AnimatedVisibility(
                            visible = query.isNotEmpty(),
                            enter = scaleIn(spring(dampingRatio = 0.52f, stiffness = 500f)) + fadeIn(tween(140)),
                            exit = scaleOut(tween(110)) + fadeOut(tween(110))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SpringIconButton(
                                    onClick = { onQueryChange("") },
                                    kickRotation = 90f,
                                    modifier = Modifier.testTag("omnibox_clear_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                val goAccent = if (privateSearchMode) PrivateAccent else MaterialTheme.colorScheme.primary
                                SpringIconButton(
                                    onClick = { if (query.isNotBlank()) activeSubmit(query) },
                                    kickTranslationX = 8f,
                                    modifier = Modifier.testTag("omnibox_go_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(goAccent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = "Go",
                                            tint = contrastOn(goAccent),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    focusRequester = focusRequester,
                    imeAction = ImeAction.Go,
                    onImeAction = { if (query.isNotBlank()) activeSubmit(query) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("omnibox_text_input")
                )
            }

            // Compact action pill strip: Private Search toggle + quick Paste pill
            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val privBg by animateColorAsState(
                    targetValue = if (privateSearchMode) PrivateAccent else MaterialTheme.colorScheme.surface,
                    animationSpec = tween(220),
                    label = "omnibox_priv_bg"
                )
                val privFg by animateColorAsState(
                    targetValue = if (privateSearchMode) contrastOn(PrivateAccent) else MaterialTheme.colorScheme.onSurface,
                    animationSpec = tween(220),
                    label = "omnibox_priv_fg"
                )
                val privBorder by animateColorAsState(
                    targetValue = if (privateSearchMode) PrivateAccent else PrivateAccent.copy(alpha = 0.35f),
                    animationSpec = tween(220),
                    label = "omnibox_priv_border"
                )
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = privBg,
                    shadowElevation = if (privateSearchMode) 3.dp else 1.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .border(
                            width = 0.9.dp,
                            color = privBorder,
                            shape = RoundedCornerShape(99.dp)
                        )
                        .clip(RoundedCornerShape(99.dp))
                        .bouncePress(pressedScale = 0.92f, enableHaptic = true) { privateSearchMode = !privateSearchMode }
                        .testTag("omnibox_private_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        AnimatedContent(
                            targetState = privateSearchMode,
                            transitionSpec = {
                                (scaleIn(spring(dampingRatio = 0.52f)) + fadeIn(tween(150)))
                                    .togetherWith(scaleOut(tween(100)) + fadeOut(tween(100)))
                            },
                            label = "omnibox_priv_icon"
                        ) { priv ->
                            Icon(
                                imageVector = if (priv) Icons.Outlined.Lock else Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                tint = if (priv) privFg else PrivateAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = if (privateSearchMode) "Private On" else "Private",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = privFg
                        )
                    }
                }

                if (query.isEmpty() && !clipboardCandidate.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(32.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .border(
                                width = 0.85.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(99.dp)
                            )
                            .bouncePress(pressedScale = 0.94f, enableHaptic = true) { activeSubmit(clipboardCandidate) }
                            .weight(1f, fill = false)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentPaste,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = clipboardCandidate,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Sleek single grouped frosted card with crisp compact suggestion rows
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (cappedSuggestions.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 0.9.dp,
                                    color = if (privateSearchMode) PrivateAccent.copy(alpha = 0.38f)
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(18.dp)
                                )
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                cappedSuggestions.forEachIndexed { idx, item ->
                                    val (icon, accent) = when (item.type) {
                                        "SEARCH", "LIVE" -> Icons.Rounded.Search to (if (privateSearchMode) PrivateAccent else MaterialTheme.colorScheme.primary)
                                        "BOOKMARK" -> Icons.Outlined.BookmarkBorder to Color(0xFFF59E0B)
                                        "HISTORY" -> Icons.Outlined.History to Color(0xFF0EA5E9)
                                        else -> Icons.Outlined.Public to Color(0xFF10B981)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { activeSubmit(item.url) }
                                            .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        IconBadge(icon, accent, badgeSize = 28.dp, iconSize = 15.dp, cornerRadius = 9.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.subtitle.isNotBlank()) {
                                                Text(
                                                    text = item.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (item.type == "LIVE" || item.type == "SEARCH") {
                                            SpringIconButton(
                                                onClick = { onFillQuery(item.title) },
                                                kickTranslationX = -6f,
                                                kickTranslationY = -6f
                                            ) {
                                                Icon(
                                                    Icons.Rounded.NorthWest,
                                                    contentDescription = "Insert suggestion",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.size(12.dp))
                                        }
                                    }
                                    if (idx < cappedSuggestions.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 48.dp, end = 12.dp),
                                            thickness = 0.65.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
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
