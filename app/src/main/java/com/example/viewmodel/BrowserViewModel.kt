package com.example.viewmodel

import android.app.Application
import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import android.util.Base64
import android.webkit.URLUtil
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveOverlay
import com.example.data.ApiDiagnosticItem
import com.example.data.BatterySaverMode
import com.example.data.MemoryTelemetrySnapshot
import com.example.data.WebApiDiagnosticsReport
import com.example.data.BookmarkEntity
import com.example.data.BrowserAccountEntity
import com.example.data.BrowserRepository
import com.example.data.BrowserSettings
import com.example.data.BrowserTab
import com.example.data.ConsoleLogEntry
import com.example.data.ContextPanelTarget
import com.example.data.DomNodeSnapshot
import com.example.data.DownloadEntity
import com.example.data.HistoryEntity
import com.example.data.JsPolicy
import com.example.data.MOBCOB_DIAGNOSTICS_URL
import com.example.data.MOBCOB_DOCS_URL
import com.example.data.MOBCOB_HOME_URL
import com.example.data.MOBCOB_PYTHON_URL
import com.example.data.MobcobDatabase
import com.example.data.OfflineArchiveEntity
import com.example.data.OmniboxSuggestion
import com.example.data.HomepageWallpaper
import com.example.data.PageAudioState
import com.example.data.PageErrorKind
import com.example.data.PageErrorState
import com.example.data.PagePerfSnapshot
import com.example.data.PendingDownloadWarning
import com.example.data.PendingPermissionPrompt
import com.example.data.PendingPopupPrompt
import com.example.data.PendingUnsafeUrlPrompt
import com.example.data.PendingAuthPrompt
import com.example.data.PendingChoicePrompt
import com.example.data.PendingColorPrompt
import com.example.data.PendingDateTimePrompt
import com.example.data.ChoicePromptOption
import com.example.data.UnsafeUrlDecision
import com.example.data.SecurityAuditEntity
import com.example.data.ReaderArticle
import com.example.data.SavedPasswordEntity
import com.example.data.SearchEngine
import com.example.data.SettingsStore
import com.example.data.SiteCertificateInfo
import com.example.data.SitePermissionEntity
import com.example.data.StorageItem
import com.example.data.TabAutoDelete
import com.example.data.ThemePalette
import com.example.data.WebJsDialogKind
import com.example.data.WebJsDialogState
import com.example.engine.BrowserWorkerPool
import com.example.engine.GeckoEngineInfo
import com.example.engine.GeckoSessionFactory
import com.example.engine.MobcobWebScripts
import com.example.engine.PageAudioEngine
import com.example.engine.PythonRuntimeHtml
import com.example.engine.RiskLevel
import com.example.engine.SecurityScanner
import com.example.engine.UrlHelper
import com.example.engine.VaultCrypto
import com.example.engine.WebViewPool
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class SnackbarEvent(
    val message: String,
    val actionLabel: String? = null,
    val durationMillis: Long = 4500L,
    val onAction: (() -> Unit)? = null
)

data class RuntimePermissionsRequest(
    val permissions: Array<String>,
    val onResult: (Map<String, Boolean>) -> Unit
)

data class WashOverlayState(
    val title: String,
    val subtitle: String,
    val accentColorHex: Long
)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val database = MobcobDatabase.getInstance(application)
    private val settingsStore = SettingsStore(application)
    private val repository = BrowserRepository(database, settingsStore)

    val webViewPool = WebViewPool(maxLiveViews = 4)

    fun activeWorkerCount(): Int = webViewPool.activeCount()

    val settings: StateFlow<BrowserSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, BrowserSettings())

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedBookmarks: StateFlow<List<BookmarkEntity>> = repository.pinnedBookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntity>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloads: StateFlow<List<DownloadEntity>> = repository.downloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineArchives: StateFlow<List<OfflineArchiveEntity>> = repository.offlineArchives
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sitePermissions: StateFlow<List<SitePermissionEntity>> = repository.sitePermissions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val passwords: StateFlow<List<SavedPasswordEntity>> = repository.passwords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accounts: StateFlow<List<BrowserAccountEntity>> = repository.accounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val securityAudits: StateFlow<List<SecurityAuditEntity>> = repository.securityAudits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val initialTab = BrowserTab(id = UUID.randomUUID().toString(), url = MOBCOB_HOME_URL, title = "Start Page")

    private val _tabs = MutableStateFlow(listOf(initialTab))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialTab.id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _activeOverlay = MutableStateFlow<ActiveOverlay>(ActiveOverlay.None)
    val activeOverlay: StateFlow<ActiveOverlay> = _activeOverlay.asStateFlow()

    private val _selectedTabFolder = MutableStateFlow("All")
    val selectedTabFolder: StateFlow<String> = _selectedTabFolder.asStateFlow()

    private val _isOmniboxEditing = MutableStateFlow(false)
    val isOmniboxEditing: StateFlow<Boolean> = _isOmniboxEditing.asStateFlow()

    private val _omniboxText = MutableStateFlow("")
    val omniboxText: StateFlow<String> = _omniboxText.asStateFlow()

    private val _liveSearchSuggestions = MutableStateFlow<List<String>>(emptyList())
    val liveSearchSuggestions: StateFlow<List<String>> = _liveSearchSuggestions.asStateFlow()
    private var suggestionsJob: Job? = null

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    private val _contextTarget = MutableStateFlow<ContextPanelTarget?>(null)
    val contextTarget: StateFlow<ContextPanelTarget?> = _contextTarget.asStateFlow()

    private val _isFindActive = MutableStateFlow(false)
    val isFindActive: StateFlow<Boolean> = _isFindActive.asStateFlow()

    private val _findQuery = MutableStateFlow("")
    val findQuery: StateFlow<String> = _findQuery.asStateFlow()

    private val _findMatchIndex = MutableStateFlow(0)
    val findMatchIndex: StateFlow<Int> = _findMatchIndex.asStateFlow()

    private val _findMatchTotal = MutableStateFlow(0)
    val findMatchTotal: StateFlow<Int> = _findMatchTotal.asStateFlow()

    private val _isFullscreen = MutableStateFlow(false)
    val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

    private val _pendingPermissionPrompt = MutableStateFlow<PendingPermissionPrompt?>(null)
    val pendingPermissionPrompt: StateFlow<PendingPermissionPrompt?> = _pendingPermissionPrompt.asStateFlow()

    private val _runtimePermissionRequest = MutableStateFlow<RuntimePermissionsRequest?>(null)
    val runtimePermissionRequest: StateFlow<RuntimePermissionsRequest?> = _runtimePermissionRequest.asStateFlow()

    private var pendingFileChooserCallback: ((Array<Uri>?) -> Unit)? = null
    private val _fileChooserTrigger = MutableSharedFlow<GeckoSessionFactory.FileChooserRequest>(extraBufferCapacity = 1)
    val fileChooserTrigger: SharedFlow<GeckoSessionFactory.FileChooserRequest> = _fileChooserTrigger.asSharedFlow()

    private val _pendingUnsafeUrlPrompt = MutableStateFlow<PendingUnsafeUrlPrompt?>(null)
    val pendingUnsafeUrlPrompt: StateFlow<PendingUnsafeUrlPrompt?> = _pendingUnsafeUrlPrompt.asStateFlow()

    private val _pendingPopupPrompt = MutableStateFlow<PendingPopupPrompt?>(null)
    val pendingPopupPrompt: StateFlow<PendingPopupPrompt?> = _pendingPopupPrompt.asStateFlow()

    private val _pendingChoicePrompt = MutableStateFlow<PendingChoicePrompt?>(null)
    val pendingChoicePrompt: StateFlow<PendingChoicePrompt?> = _pendingChoicePrompt.asStateFlow()

    private val _pendingDateTimePrompt = MutableStateFlow<PendingDateTimePrompt?>(null)
    val pendingDateTimePrompt: StateFlow<PendingDateTimePrompt?> = _pendingDateTimePrompt.asStateFlow()

    private val _pendingColorPrompt = MutableStateFlow<PendingColorPrompt?>(null)
    val pendingColorPrompt: StateFlow<PendingColorPrompt?> = _pendingColorPrompt.asStateFlow()

    private val _pendingAuthPrompt = MutableStateFlow<PendingAuthPrompt?>(null)
    val pendingAuthPrompt: StateFlow<PendingAuthPrompt?> = _pendingAuthPrompt.asStateFlow()

    private val sessionApprovedUnsafeUrls = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private val _diagnostics = MutableStateFlow<List<ApiDiagnosticItem>>(emptyList())
    val diagnostics: StateFlow<List<ApiDiagnosticItem>> = _diagnostics.asStateFlow()

    private val _diagnosticsReport = MutableStateFlow(WebApiDiagnosticsReport())
    val diagnosticsReport: StateFlow<WebApiDiagnosticsReport> = _diagnosticsReport.asStateFlow()

    private val _isRunningDiagnostics = MutableStateFlow(false)
    val isRunningDiagnostics: StateFlow<Boolean> = _isRunningDiagnostics.asStateFlow()

    private val _pythonCode = MutableStateFlow(PythonRuntimeHtml.templates.first().code)
    val pythonCode: StateFlow<String> = _pythonCode.asStateFlow()

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isOsPowerSaveMode = MutableStateFlow(false)
    val isOsPowerSaveMode: StateFlow<Boolean> = _isOsPowerSaveMode.asStateFlow()

    private val _isBatterySaverActive = MutableStateFlow(false)
    val isBatterySaverActive: StateFlow<Boolean> = _isBatterySaverActive.asStateFlow()

    private val _isDefaultBrowser = MutableStateFlow(false)
    val isDefaultBrowser: StateFlow<Boolean> = _isDefaultBrowser.asStateFlow()

    private val _memoryTelemetry = MutableStateFlow(MemoryTelemetrySnapshot())
    val memoryTelemetry: StateFlow<MemoryTelemetrySnapshot> = _memoryTelemetry.asStateFlow()

    private val _readerArticle = MutableStateFlow<ReaderArticle?>(null)
    val readerArticle: StateFlow<ReaderArticle?> = _readerArticle.asStateFlow()

    private val _isReaderLoading = MutableStateFlow(false)
    val isReaderLoading: StateFlow<Boolean> = _isReaderLoading.asStateFlow()

    private val _showPrivateTransition = MutableStateFlow(false)
    val showPrivateTransition: StateFlow<Boolean> = _showPrivateTransition.asStateFlow()

    private val _washOverlay = MutableStateFlow<WashOverlayState?>(null)
    val washOverlay: StateFlow<WashOverlayState?> = _washOverlay.asStateFlow()

    private val _pageAudio = MutableStateFlow(PageAudioState())
    val pageAudio: StateFlow<PageAudioState> = _pageAudio.asStateFlow()

    // Built-in Developer Tools state
    private val _consoleLogs = MutableStateFlow<List<ConsoleLogEntry>>(emptyList())
    val consoleLogs: StateFlow<List<ConsoleLogEntry>> = _consoleLogs.asStateFlow()

    private val _domNodes = MutableStateFlow<List<DomNodeSnapshot>>(emptyList())
    val domNodes: StateFlow<List<DomNodeSnapshot>> = _domNodes.asStateFlow()

    private val _storageItems = MutableStateFlow<List<StorageItem>>(emptyList())
    val storageItems: StateFlow<List<StorageItem>> = _storageItems.asStateFlow()

    private val _perfSnapshot = MutableStateFlow(PagePerfSnapshot())
    val perfSnapshot: StateFlow<PagePerfSnapshot> = _perfSnapshot.asStateFlow()

    private val _isDevToolsLoading = MutableStateFlow(false)
    val isDevToolsLoading: StateFlow<Boolean> = _isDevToolsLoading.asStateFlow()

    private val _pendingDownloadWarning = MutableStateFlow<PendingDownloadWarning?>(null)
    val pendingDownloadWarning: StateFlow<PendingDownloadWarning?> = _pendingDownloadWarning.asStateFlow()

    private val _dismissedRiskKeys = MutableStateFlow<Set<String>>(emptySet())
    val dismissedRiskKeys: StateFlow<Set<String>> = _dismissedRiskKeys.asStateFlow()

    // Frosted in-web UI state for JS dialogs
    private val _jsDialog = MutableStateFlow<WebJsDialogState?>(null)
    val jsDialog: StateFlow<WebJsDialogState?> = _jsDialog.asStateFlow()
    private var pendingJsDialogHandle: GeckoSessionFactory.JsDialogHandle? = null

    private val undoneArchiveIds: MutableSet<Long> = java.util.Collections.synchronizedSet(mutableSetOf())
    private val cacheBypassReloadTabs: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())
    private val loadHadErrorTabs = ConcurrentHashMap<String, Boolean>()
    private var pendingMediaPermissionHandle: GeckoSessionFactory.MediaPermissionHandle? = null
    private var pendingGeolocationHandle: GeckoSessionFactory.PermissionHandle? = null
    private var pendingContentPermissionHandle: GeckoSessionFactory.PermissionHandle? = null
    private var pendingHttpAuthHandle: GeckoSessionFactory.HttpAuthHandle? = null
    private var pendingChoiceDialogHandle: GeckoSessionFactory.ChoiceDialogHandle? = null
    private var pendingValueDialogHandle: GeckoSessionFactory.ValueDialogHandle? = null

    private val _snackbar = MutableSharedFlow<SnackbarEvent>(extraBufferCapacity = 4)
    val snackbar: SharedFlow<SnackbarEvent> = _snackbar.asSharedFlow()

    private var audioExportNotificationId: Int? = null

    private val pageAudioEngine = PageAudioEngine(
        context = application,
        onSpeakingChanged = { speaking ->
            _pageAudio.update { it.copy(isSpeaking = speaking) }
        },
        onSynthesisComplete = { ok, fileName, uriStr, sizeBytes ->
            mainHandler.post {
                val notifId = audioExportNotificationId
                audioExportNotificationId = null
                _pageAudio.update {
                    it.copy(
                        isSavingAudio = false,
                        statusNote = if (ok) "Saved to Downloads: $fileName" else "Audio export failed"
                    )
                }
                if (ok) {
                    viewModelScope.launch {
                        repository.addDownload(
                            DownloadEntity(
                                fileName = fileName,
                                url = uriStr,
                                mimeType = "audio/wav",
                                sizeBytes = sizeBytes,
                                status = "Complete"
                            )
                        )
                    }
                    if (settings.value.downloadNotifications) {
                        if (notifId != null) {
                            BrowserWorkerPool.postDownloadCompleteNotification(
                                getApplication(),
                                notifId,
                                "Audio saved: $fileName",
                                "Ready in Downloads (${UrlHelper.formatBytes(sizeBytes)})"
                            )
                        } else {
                            BrowserWorkerPool.postDownloadNotification(
                                getApplication(),
                                "Audio saved: $fileName",
                                "Ready in Downloads (${UrlHelper.formatBytes(sizeBytes)})"
                            )
                        }
                    }
                    emitSnackbar("Audio downloaded: $fileName")
                } else {
                    if (notifId != null && settings.value.downloadNotifications) {
                        BrowserWorkerPool.postDownloadCompleteNotification(
                            getApplication(),
                            notifId,
                            "Audio export failed",
                            "Could not render audio file",
                            isError = true
                        )
                    }
                    emitSnackbar("Could not synthesize audio on this device")
                }
            }
        }
    )

    private val recentlyClosedStack = ArrayDeque<BrowserTab>()
    private val httpOnceAllowlist = mutableSetOf<String>()
    private val noTabOverrides = Triple<Boolean?, Boolean?, Boolean?>(null, null, null)
    private val tabOverridesCache = java.util.concurrent.ConcurrentHashMap<String, Triple<Boolean?, Boolean?, Boolean?>>()
    private val consoleBuffer = ArrayDeque<ConsoleLogEntry>(150)
    private val pendingBlockedCounts = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger>()
    private val blockedFlushScheduled = java.util.concurrent.atomic.AtomicBoolean(false)
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    val archivesDir: File
        get() = File(getApplication<Application>().filesDir, "archives").also { it.mkdirs() }

    val webCallbacks: GeckoSessionFactory.WebCallbacks = object : GeckoSessionFactory.WebCallbacks {
        override fun onPageStarted(tabId: String, url: String) {
            loadHadErrorTabs[tabId] = false
            updateTab(tabId) {
                val prevHost = UrlHelper.displayHost(it.url)
                val nextHost = UrlHelper.displayHost(url)
                val resetBlocked = prevHost.isNotBlank() && nextHost.isNotBlank() && prevHost != nextHost
                val keepRetryingBanner = it.errorState.kind != PageErrorKind.NONE && it.errorState.isRetrying
                it.copy(
                    url = url,
                    isLoading = true,
                    progress = 10,
                    blockedCount = if (resetBlocked) 0 else it.blockedCount,
                    errorState = if (keepRetryingBanner) it.errorState else PageErrorState(),
                    isOfflineArchive = url.startsWith("file://") && (url.endsWith(".mht") || url.endsWith(".pdf"))
                )
            }
        }

        override fun onPageCommitVisible(tabId: String, url: String) {
            if (loadHadErrorTabs[tabId] != true && !url.startsWith("about:neterror", ignoreCase = true)) {
                updateTab(tabId) {
                    if (it.errorState.kind == PageErrorKind.NONE) it else it.copy(errorState = PageErrorState())
                }
            }
        }

        override fun onPageFinished(
            tabId: String,
            url: String,
            title: String,
            canBack: Boolean,
            canForward: Boolean
        ) {
            val hadError = loadHadErrorTabs[tabId] == true || url.startsWith("about:neterror", ignoreCase = true)
            val tab = _tabs.value.firstOrNull { it.id == tabId }
            val isErrorPage = hadError || (tab?.errorState?.kind != null && tab.errorState.kind != PageErrorKind.NONE && !tab.errorState.isRetrying)
            val displayUrl = if (url.startsWith("about:neterror", ignoreCase = true)) {
                tab?.errorState?.failedUrl?.ifBlank { tab.url } ?: tab?.url.orEmpty()
            } else {
                url
            }
            val safeTitle = if (url.startsWith("about:neterror", ignoreCase = true)) {
                tab?.title?.takeIf { it.isNotBlank() } ?: UrlHelper.displayHost(displayUrl)
            } else {
                title.ifBlank { UrlHelper.displayHost(displayUrl) }
            }
            updateTab(tabId) {
                it.copy(
                    url = displayUrl,
                    title = safeTitle,
                    isLoading = false,
                    progress = 100,
                    canGoBack = canBack,
                    canGoForward = canForward,
                    errorState = if (!isErrorPage) PageErrorState() else it.errorState.copy(isRetrying = false),
                    lastUpdated = System.currentTimeMillis()
                )
            }
            if (tab != null && !tab.isPrivate && !isErrorPage) {
                viewModelScope.launch {
                    repository.recordHistory(safeTitle, displayUrl, settings.value.encryptHistoryAtRest)
                }
            }
        }

        override fun onProgressChanged(tabId: String, progress: Int) {
            val loading = progress in 1..99
            updateTab(tabId) {
                if (it.progress == progress && it.isLoading == loading) it
                else it.copy(progress = progress, isLoading = loading)
            }
        }

        override fun onTitleChanged(tabId: String, title: String) {
            updateTab(tabId) { if (it.title == title) it else it.copy(title = title) }
        }

        override fun onNavStateChanged(tabId: String, canBack: Boolean, canForward: Boolean) {
            updateTab(tabId) {
                if (it.canGoBack == canBack && it.canGoForward == canForward) it
                else it.copy(canGoBack = canBack, canGoForward = canForward)
            }
        }

        override fun onScrollPositionChanged(tabId: String, isAtTop: Boolean) {
            updateTab(tabId) {
                if (it.isAtTop == isAtTop) it else it.copy(isAtTop = isAtTop)
            }
        }

        override fun isTabSandboxed(tabId: String): Boolean =
            _tabs.value.firstOrNull { it.id == tabId }?.isSandboxed == true

        override fun getTabContainerId(tabId: String): String =
            _tabs.value.firstOrNull { it.id == tabId }?.containerId ?: com.example.data.TabContainer.PERSONAL.id

        override fun onSandboxAction(tabId: String, url: String, action: String) {
            recordSandboxAction(tabId, url, action)
        }

        override fun onPopupRequest(tabId: String, url: String, onDecision: (allow: Boolean, inSandbox: Boolean) -> Unit) {
            val host = UrlHelper.displayHost(url).ifBlank { "External pop-up" }
            val assessment = SecurityScanner.scanUrl(url)
            _pendingPopupPrompt.value?.onDecision?.invoke(false, false)
            _pendingPopupPrompt.value = PendingPopupPrompt(
                url = url,
                host = host,
                assessment = assessment
            ) { allow, inSandbox ->
                _pendingPopupPrompt.value = null
                if (allow && inSandbox && url.isNotBlank()) {
                    openUrlInSandboxNewTab(url, assessment.reasons)
                    onDecision(false, true)
                } else {
                    onDecision(allow, false)
                }
            }
        }

        override fun onPageError(tabId: String, error: PageErrorState) {
            loadHadErrorTabs[tabId] = true
            updateTab(tabId) { it.copy(isLoading = false, errorState = error.copy(isRetrying = false)) }
        }

        override fun onTrackerBlocked(tabId: String) {
            pendingBlockedCounts
                .getOrPut(tabId) { java.util.concurrent.atomic.AtomicInteger(0) }
                .incrementAndGet()
            if (blockedFlushScheduled.compareAndSet(false, true)) {
                mainHandler.postDelayed({
                    blockedFlushScheduled.set(false)
                    val snapshot = mutableMapOf<String, Int>()
                    pendingBlockedCounts.keys.forEach { key ->
                        val delta = pendingBlockedCounts.remove(key)?.getAndSet(0) ?: 0
                        if (delta > 0) snapshot[key] = delta
                    }
                    if (snapshot.isNotEmpty()) {
                        _tabs.update { list ->
                            list.map { tab ->
                                val delta = snapshot[tab.id]
                                if (delta != null) tab.copy(blockedCount = tab.blockedCount + delta) else tab
                            }
                        }
                    }
                }, 400L)
            }
        }

        override fun onOpenNewTab(url: String, isPrivate: Boolean) {
            createNewTab(url = url, isPrivate = isPrivate, switchTo = true)
        }

        override fun onPopupBlocked(tabId: String) {
            emitSnackbar("Pop-up blocked")
        }

        override fun onContextLongPress(target: ContextPanelTarget) {
            _contextTarget.value = target
        }

        override fun onFullscreenChanged(tabId: String, fullscreen: Boolean) {
            _isFullscreen.value = fullscreen
        }

        override fun onFileChooser(
            request: GeckoSessionFactory.FileChooserRequest,
            onResult: (Array<Uri>?) -> Unit
        ) {
            pendingFileChooserCallback?.invoke(null)
            pendingFileChooserCallback = onResult
            _fileChooserTrigger.tryEmit(request)
        }

        override fun onDownload(
            url: String,
            userAgent: String,
            contentDisposition: String,
            mimeType: String,
            contentLength: Long
        ) {
            requestDownload(url, contentDisposition, mimeType, contentLength)
        }

        override fun onBlobDownloadData(dataUrl: String, fileName: String, mimeType: String) {
            handleBlobDownloadData(dataUrl, fileName, mimeType)
        }

        override fun onGeolocationRequest(origin: String, handle: GeckoSessionFactory.PermissionHandle) {
            handleGeolocationRequest(origin, handle)
        }

        override fun onContentPermissionRequest(
            origin: String,
            permissionType: String,
            handle: GeckoSessionFactory.PermissionHandle
        ) {
            handleContentPermissionRequest(origin, permissionType, handle)
        }

        override fun onMediaPermissionRequest(
            origin: String,
            wantsVideo: Boolean,
            wantsAudio: Boolean,
            handle: GeckoSessionFactory.MediaPermissionHandle
        ) {
            handleMediaPermissionRequest(origin, wantsVideo, wantsAudio, handle)
        }

        override fun onAndroidPermissionsRequest(
            permissions: Array<String>,
            onResult: (Boolean) -> Unit
        ) {
            requestRuntimePermissionsIfNeeded(permissions) { resMap ->
                onResult(resMap.values.all { it })
            }
        }

        override fun onRendererCrash(tabId: String) {
            webViewPool.remove(tabId)
            val crashedUrl = _tabs.value.firstOrNull { it.id == tabId }?.url.orEmpty()
            if (settings.value.autopilotMode && crashedUrl.startsWith("http", ignoreCase = true)) {
                updateTab(tabId) {
                    it.copy(
                        isLoading = true,
                        progress = 15,
                        errorState = PageErrorState()
                    )
                }
                emitSnackbar("Autopilot recovered this tab safely")
                return
            }
            updateTab(tabId) {
                it.copy(
                    isLoading = false,
                    errorState = PageErrorState(
                        kind = PageErrorKind.RENDERER_CRASH,
                        failedUrl = it.url
                    )
                )
            }
        }

        override fun onConsoleMessage(
            tabId: String,
            level: String,
            message: String,
            source: String,
            lineNumber: Int
        ) {
            if (message.isBlank()) return
            val entry = ConsoleLogEntry(
                level = level,
                message = message.take(600),
                source = source.substringAfterLast('/').take(48),
                lineNumber = lineNumber
            )
            synchronized(consoleBuffer) {
                consoleBuffer.addFirst(entry)
                while (consoleBuffer.size > 150) consoleBuffer.removeLast()
                if (_activeOverlay.value == ActiveOverlay.DevTools || level == "ERROR") {
                    _consoleLogs.value = consoleBuffer.toList()
                }
            }
        }

        override fun getTabOverrides(tabId: String): Triple<Boolean?, Boolean?, Boolean?> {
            return tabOverridesCache[tabId] ?: noTabOverrides
        }

        override fun isHttpOnceAllowed(url: String): Boolean {
            return url in httpOnceAllowlist
        }

        override fun onJsAlert(
            tabId: String,
            url: String,
            message: String,
            handle: GeckoSessionFactory.JsDialogHandle
        ) {
            cancelPendingJsDialog()
            pendingJsDialogHandle = handle
            _jsDialog.value = WebJsDialogState(
                tabId = tabId,
                kind = WebJsDialogKind.ALERT,
                originHost = UrlHelper.displayHost(url),
                message = message
            )
        }

        override fun onJsConfirm(
            tabId: String,
            url: String,
            message: String,
            handle: GeckoSessionFactory.JsDialogHandle
        ) {
            cancelPendingJsDialog()
            pendingJsDialogHandle = handle
            _jsDialog.value = WebJsDialogState(
                tabId = tabId,
                kind = WebJsDialogKind.CONFIRM,
                originHost = UrlHelper.displayHost(url),
                message = message
            )
        }

        override fun onJsPrompt(
            tabId: String,
            url: String,
            message: String,
            defaultValue: String,
            handle: GeckoSessionFactory.JsDialogHandle
        ) {
            cancelPendingJsDialog()
            pendingJsDialogHandle = handle
            _jsDialog.value = WebJsDialogState(
                tabId = tabId,
                kind = WebJsDialogKind.PROMPT,
                originHost = UrlHelper.displayHost(url),
                message = message,
                defaultValue = defaultValue
            )
        }

        override fun onJsBeforeUnload(
            tabId: String,
            url: String,
            message: String,
            handle: GeckoSessionFactory.JsDialogHandle
        ) {
            cancelPendingJsDialog()
            pendingJsDialogHandle = handle
            _jsDialog.value = WebJsDialogState(
                tabId = tabId,
                kind = WebJsDialogKind.BEFORE_UNLOAD,
                originHost = UrlHelper.displayHost(url),
                message = message.ifBlank { "Changes you made may not be saved." }
            )
        }

        override fun onChoicePrompt(
            tabId: String,
            title: String,
            options: List<ChoicePromptOption>,
            isMultiple: Boolean,
            handle: GeckoSessionFactory.ChoiceDialogHandle
        ) {
            pendingChoiceDialogHandle?.cancel()
            pendingChoiceDialogHandle = handle
            _pendingChoicePrompt.value = PendingChoicePrompt(
                title = title,
                message = "",
                multiple = isMultiple,
                options = options,
                onConfirm = { selected ->
                    val h = pendingChoiceDialogHandle
                    pendingChoiceDialogHandle = null
                    _pendingChoicePrompt.value = null
                    h?.confirm(selected)
                },
                onCancel = {
                    val h = pendingChoiceDialogHandle
                    pendingChoiceDialogHandle = null
                    _pendingChoicePrompt.value = null
                    h?.cancel()
                }
            )
        }

        override fun onDateTimePrompt(
            tabId: String,
            title: String,
            type: String,
            defaultValue: String,
            min: String,
            max: String,
            handle: GeckoSessionFactory.ValueDialogHandle
        ) {
            pendingValueDialogHandle?.cancel()
            pendingValueDialogHandle = handle
            val hint = when (type) {
                "time" -> "HH:mm"
                "month" -> "YYYY-MM"
                "week" -> "YYYY-Www"
                "datetime-local" -> "YYYY-MM-DDTHH:mm"
                else -> "YYYY-MM-DD"
            }
            _pendingDateTimePrompt.value = PendingDateTimePrompt(
                title = title,
                kindLabel = type.uppercase(),
                inputHint = hint,
                defaultValue = defaultValue,
                onConfirm = { v ->
                    val h = pendingValueDialogHandle
                    pendingValueDialogHandle = null
                    _pendingDateTimePrompt.value = null
                    h?.confirm(v)
                },
                onCancel = {
                    val h = pendingValueDialogHandle
                    pendingValueDialogHandle = null
                    _pendingDateTimePrompt.value = null
                    h?.cancel()
                }
            )
        }

        override fun onColorPrompt(
            tabId: String,
            title: String,
            defaultHex: String,
            handle: GeckoSessionFactory.ValueDialogHandle
        ) {
            pendingValueDialogHandle?.cancel()
            pendingValueDialogHandle = handle
            _pendingColorPrompt.value = PendingColorPrompt(
                title = title,
                defaultColorHex = defaultHex.ifBlank { "#1D4ED8" },
                predefined = listOf("#1D4ED8", "#059669", "#DC2626", "#D97706", "#7C3AED", "#0F172A"),
                onConfirm = { hex ->
                    val h = pendingValueDialogHandle
                    pendingValueDialogHandle = null
                    _pendingColorPrompt.value = null
                    h?.confirm(hex)
                },
                onCancel = {
                    val h = pendingValueDialogHandle
                    pendingValueDialogHandle = null
                    _pendingColorPrompt.value = null
                    h?.cancel()
                }
            )
        }

        override fun onHttpAuthRequest(
            tabId: String,
            host: String,
            realm: String,
            passwordOnly: Boolean,
            handle: GeckoSessionFactory.HttpAuthHandle
        ) {
            pendingHttpAuthHandle?.cancel()
            pendingHttpAuthHandle = handle
            val cleanHost = host.ifBlank { "Website" }
            _pendingAuthPrompt.value = PendingAuthPrompt(
                title = "Sign in to $cleanHost",
                message = realm.ifBlank { "$cleanHost requires your username and password." },
                passwordOnly = passwordOnly,
                onConfirm = { user, pass ->
                    val h = pendingHttpAuthHandle
                    pendingHttpAuthHandle = null
                    _pendingAuthPrompt.value = null
                    h?.proceed(user, pass)
                },
                onCancel = {
                    val h = pendingHttpAuthHandle
                    pendingHttpAuthHandle = null
                    _pendingAuthPrompt.value = null
                    h?.cancel()
                }
            )
        }

        override fun onCloseWindow(tabId: String) {
            if (_tabs.value.size > 1) {
                closeTab(tabId)
            } else {
                navigateToUrl(MOBCOB_HOME_URL, tabId)
            }
        }

        override fun onPrintPdfStream(tabId: String, stream: java.io.InputStream) {
            val title = _tabs.value.firstOrNull { it.id == tabId }?.title.orEmpty().ifBlank { "Mobcob Page" }
            webViewPool.printPdfStream(getApplication(), stream, title)
        }

        override fun onRecordingStatusChanged(tabId: String, cameraActive: Boolean, micActive: Boolean) {
            if (tabId == _activeTabId.value && (cameraActive || micActive)) {
                val active = buildList {
                    if (cameraActive) add("Camera")
                    if (micActive) add("Microphone")
                }.joinToString(" & ")
                emitSnackbar("$active is active on this page")
            }
        }

        override fun onWebShare(title: String, text: String, url: String, onResult: (Int) -> Unit) {
            val parts = listOfNotNull(
                text.takeIf { it.isNotBlank() },
                url.takeIf { it.isNotBlank() }
            ).joinToString("\n")
            if (parts.isBlank()) {
                onResult(org.mozilla.geckoview.GeckoSession.PromptDelegate.SharePrompt.Result.ABORT)
                return
            }
            val ok = runCatching {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    if (title.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, title)
                    putExtra(Intent.EXTRA_TEXT, parts)
                }
                val chooser = Intent.createChooser(sendIntent, title.ifBlank { "Share" }).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                getApplication<Application>().startActivity(chooser)
            }.isSuccess
            onResult(
                if (ok) org.mozilla.geckoview.GeckoSession.PromptDelegate.SharePrompt.Result.SUCCESS
                else org.mozilla.geckoview.GeckoSession.PromptDelegate.SharePrompt.Result.FAILURE
            )
        }

        override fun isBatterySaverActive(): Boolean = _isBatterySaverActive.value

        override fun consumeCacheBypass(tabId: String): Boolean =
            cacheBypassReloadTabs.remove(tabId)
    }

    private data class WebEngineKey(
        val javaScriptEnabled: Boolean,
        val jsPolicy: String,
        val acceptCookies: Boolean,
        val thirdPartyCookies: Boolean,
        val httpsOnlyMode: Boolean,
        val blockPopups: Boolean,
        val blockAutoplay: Boolean,
        val adBlockerEnabled: Boolean,
        val trackerShield: Boolean,
        val doNotTrack: Boolean,
        val dohEnabled: Boolean,
        val dohProviderUrl: String,
        val fingerprintShield: Boolean,
        val blockWifiConnectionApi: Boolean,
        val offlineFirstMode: Boolean,
        val textZoomPercent: Int,
        val algorithmDarkening: Boolean,
        val maxLiveWorkers: Int,
        val resourceGuardEnabled: Boolean,
        val offscreenPreRaster: Boolean,
        val liteDataSaver: Boolean,
        val grayscaleMode: Boolean,
        val batterySaverMode: String,
        val customProxyRule: String,
        val stripTrackingOnNavigate: Boolean,
        val trimReferrerHeader: Boolean,
        val farblingEnabled: Boolean,
        val blockHardwareApis: Boolean,
        val letterboxingEnabled: Boolean,
        val blockLocalNetworkAccess: Boolean,
        val bounceTrackingMitigation: Boolean
    ) {
        companion object {
            fun from(s: BrowserSettings) = WebEngineKey(
                s.javaScriptEnabled, s.jsPolicy, s.acceptCookies, s.thirdPartyCookies,
                s.httpsOnlyMode, s.blockPopups, s.blockAutoplay, s.adBlockerEnabled,
                s.trackerShield, s.doNotTrack, s.dohEnabled, s.dohProviderUrl, s.fingerprintShield,
                s.blockWifiConnectionApi, s.offlineFirstMode, s.textZoomPercent, s.algorithmDarkening,
                s.maxLiveWorkers, s.resourceGuardEnabled, s.offscreenPreRaster,
                s.liteDataSaver, s.grayscaleMode, s.batterySaverMode,
                s.customProxyRule, s.stripTrackingOnNavigate, s.trimReferrerHeader,
                s.farblingEnabled, s.blockHardwareApis, s.letterboxingEnabled,
                s.blockLocalNetworkAccess, s.bounceTrackingMitigation
            )
        }
    }

    init {
        refreshNetworkStatus()
        refreshPowerSaveMode()
        refreshDefaultBrowserState()
        BrowserWorkerPool.ensureNotificationChannel(application)
        GeckoEngineInfo.setServiceWorkerOpenWindowHandler { url ->
            val newTab = createNewTab(url = url, isPrivate = false, switchTo = true)
            val entry = webViewPool.getOrCreate(
                context = application,
                tabId = newTab.id,
                isPrivate = false,
                isDesktop = newTab.isDesktopMode,
                isSandboxed = false,
                containerId = newTab.containerId,
                settingsProvider = { settings.value },
                callbacks = webCallbacks
            )
            org.mozilla.geckoview.GeckoResult.fromValue(entry.session)
        }
        viewModelScope.launch {
            var lastEngineKey: WebEngineKey? = null
            var lastAutoDelete: String? = null
            settings.collect { cfg ->
                val prevSaver = _isBatterySaverActive.value
                recomputeBatterySaver(cfg)
                val engineKey = WebEngineKey.from(cfg)
                if (engineKey != lastEngineKey || prevSaver != _isBatterySaverActive.value) {
                    lastEngineKey = engineKey
                    GeckoEngineInfo.applySettings(cfg)
                    com.example.engine.PrivacyShieldEngine.applyProxyOverride(cfg.customProxyRule)
                    webViewPool.applySettingsAll(
                        settings = cfg,
                        tabs = _tabs.value,
                        activeTabId = _activeTabId.value,
                        isBatterySaverActive = _isBatterySaverActive.value
                    )
                }
                if (cfg.tabAutoDeleteId != lastAutoDelete) {
                    lastAutoDelete = cfg.tabAutoDeleteId
                    pruneExpiredTabs(cfg.tabAutoDeleteId)
                }
            }
        }
    }

    fun confirmJsDialog(promptValue: String?) {
        val handle = pendingJsDialogHandle
        pendingJsDialogHandle = null
        _jsDialog.value = null
        runCatching { handle?.confirm(promptValue) }
    }

    fun cancelPendingJsDialog() {
        val handle = pendingJsDialogHandle
        pendingJsDialogHandle = null
        _jsDialog.value = null
        runCatching { handle?.cancel() }
    }

    private fun clearTransientWebUi(tabId: String? = null) {
        if (tabId == null || _jsDialog.value?.tabId == tabId) {
            cancelPendingJsDialog()
        }
        if (tabId == null) {
            pendingHttpAuthHandle?.cancel()
            pendingHttpAuthHandle = null
            _pendingAuthPrompt.value = null
            pendingChoiceDialogHandle?.cancel()
            pendingChoiceDialogHandle = null
            _pendingChoicePrompt.value = null
            pendingValueDialogHandle?.cancel()
            pendingValueDialogHandle = null
            _pendingDateTimePrompt.value = null
            _pendingColorPrompt.value = null
            pendingGeolocationHandle?.deny()
            pendingGeolocationHandle = null
            pendingContentPermissionHandle?.deny()
            pendingContentPermissionHandle = null
            pendingMediaPermissionHandle?.reject()
            pendingMediaPermissionHandle = null
        }
    }

    fun refreshNetworkStatus() {
        _isOnline.value = GeckoSessionFactory.isNetworkOnline(getApplication())
    }

    fun refreshPowerSaveMode() {
        val pm = getApplication<Application>().getSystemService(Context.POWER_SERVICE) as? PowerManager
        val osSaver = pm?.isPowerSaveMode == true
        _isOsPowerSaveMode.value = osSaver
        val prev = _isBatterySaverActive.value
        recomputeBatterySaver(settings.value)
        if (prev != _isBatterySaverActive.value) {
            webViewPool.applySettingsAll(
                settings = settings.value,
                tabs = _tabs.value,
                activeTabId = _activeTabId.value,
                isBatterySaverActive = _isBatterySaverActive.value
            )
        }
    }

    private fun recomputeBatterySaver(cfg: BrowserSettings) {
        _isBatterySaverActive.value = when (cfg.batterySaverMode) {
            BatterySaverMode.ON.id -> true
            BatterySaverMode.OFF.id -> false
            else -> _isOsPowerSaveMode.value
        }
    }

    fun refreshDefaultBrowserState() {
        _isDefaultBrowser.value = com.example.engine.ExternalAppRouter.isDefaultBrowser(getApplication())
    }

    fun refreshMemoryTelemetry() {
        val cfg = settings.value
        _memoryTelemetry.value = com.example.engine.DistributedMemoryManager.readSnapshot(
            context = getApplication(),
            requestedPerTabMb = cfg.perTabRamLimitMb,
            liveTabWorkers = activeWorkerCount().coerceAtLeast(1),
            maxParallelWorkers = com.example.engine.DistributedMemoryManager.maxParallelWorkersForDevice()
        )
    }

    fun onSystemTrimMemory(level: Int) {
        val aggressive = com.example.engine.DistributedMemoryManager.shouldAggressivelyTrim(level)
        webViewPool.trimForMemoryPressure(_activeTabId.value, aggressive = aggressive)
        refreshMemoryTelemetry()
    }

    fun activeTab(): BrowserTab {
        val id = _activeTabId.value
        return _tabs.value.firstOrNull { it.id == id } ?: _tabs.value.first()
    }

    fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _tabs.update { list ->
            val idx = list.indexOfFirst { it.id == tabId }
            if (idx == -1) return@update list
            val existing = list[idx]
            val updated = transform(existing)
            if (updated === existing || updated == existing) return@update list
            if (updated.siteJsAllowed != null || updated.siteCookiesAllowed != null || updated.siteAdBlockEnabled != null) {
                tabOverridesCache[tabId] = Triple(updated.siteJsAllowed, updated.siteCookiesAllowed, updated.siteAdBlockEnabled)
            } else {
                tabOverridesCache.remove(tabId)
            }
            list.toMutableList().apply { this[idx] = updated }
        }
    }

    fun setOverlay(overlay: ActiveOverlay) {
        if (overlay == ActiveOverlay.Tabs) captureActiveTabThumbnailAsync()
        if (overlay == ActiveOverlay.DevTools) {
            synchronized(consoleBuffer) {
                _consoleLogs.value = consoleBuffer.toList()
            }
        }
        if (overlay == ActiveOverlay.Settings) {
            refreshDefaultBrowserState()
            refreshPowerSaveMode()
            refreshMemoryTelemetry()
        }
        if (overlay == ActiveOverlay.Diagnostics) runWebApiDiagnostics()
        _activeOverlay.value = overlay
    }

    fun closeOverlay() {
        _activeOverlay.value = ActiveOverlay.None
    }

    fun dismissContextPanel() {
        _contextTarget.value = null
    }

    fun openInBackgroundTab(url: String, isPrivate: Boolean = false) {
        createNewTab(url = url, isPrivate = isPrivate, switchTo = false)
        emitSnackbar("Opened in background tab")
    }

    fun bookmarkUrl(title: String, url: String, isPinned: Boolean = false) {
        if (url.isBlank() || UrlHelper.isInternalUrl(url)) {
            emitSnackbar("Open a website URL to bookmark it")
            return
        }
        val cleanTitle = title.trim().ifBlank { UrlHelper.displayHost(url) }
        viewModelScope.launch {
            repository.addBookmark(cleanTitle, url, "General", isPinned)
            emitSnackbar(if (isPinned) "Added \"$cleanTitle\" to Start Page" else "Bookmarked \"$cleanTitle\"")
        }
    }

    fun searchWebFor(query: String, inNewTab: Boolean = true) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return
        val cfg = settings.value
        val target = UrlHelper.buildSearchUrl(cleaned, cfg.searchEngine, cfg.customSearchTemplate)
        if (inNewTab) createNewTab(url = target, isPrivate = activeTab().isPrivate, switchTo = true)
        else navigateToUrl(target)
    }

    fun reverseImageSearch(imageUrl: String) {
        if (!imageUrl.startsWith("http")) {
            emitSnackbar("Reverse image search needs an online image URL")
            return
        }
        val encoded = android.net.Uri.encode(imageUrl)
        createNewTab(url = "https://lens.google.com/uploadbyurl?url=$encoded", isPrivate = activeTab().isPrivate, switchTo = true)
    }

    fun translateUrl(url: String) {
        if (!url.startsWith("http")) {
            emitSnackbar("Open a webpage to translate")
            return
        }
        val encoded = android.net.Uri.encode(url)
        // Navigate in active tab so Back cleanly returns to the original page
        navigateToUrl("https://translate.google.com/translate?sl=auto&tl=en&u=$encoded", activeTab().id)
    }

    fun printCurrentPage(context: Context) {
        val tab = activeTab()
        val ok = webViewPool.printActivePage(context, tab.id, tab.title.ifBlank { UrlHelper.displayHost(tab.url) })
        if (!ok) emitSnackbar("Open a loaded webpage to print or save as PDF")
    }

    fun inspectSelectorInDevTools(selector: String) {
        openDevTools()
        if (selector.isNotBlank()) {
            viewModelScope.launch {
                delay(280L)
                highlightDomSelector(selector)
            }
        }
    }

    fun openViewSource(url: String) {
        if (!url.startsWith("http")) {
            openDevTools()
            return
        }
        createNewTab(url = "view-source:$url", isPrivate = activeTab().isPrivate, switchTo = true)
    }

    fun setSelectedTabFolder(folder: String) {
        _selectedTabFolder.value = folder
    }

    fun openOmnibox() {
        val current = activeTab()
        _omniboxText.value = if (current.url == MOBCOB_HOME_URL) "" else current.url
        _liveSearchSuggestions.value = emptyList()
        _isOmniboxEditing.value = true
    }

    fun closeOmnibox() {
        suggestionsJob?.cancel()
        _liveSearchSuggestions.value = emptyList()
        _isOmniboxEditing.value = false
    }

    fun onOmniboxTextChange(value: String) {
        _omniboxText.value = value
        suggestionsJob?.cancel()
        if (!settings.value.searchSuggestionsEnabled || value.trim().length < 2) {
            _liveSearchSuggestions.value = emptyList()
            return
        }
        suggestionsJob = viewModelScope.launch {
            delay(180)
            val results = BrowserWorkerPool.fetchSearchSuggestions(value)
            _liveSearchSuggestions.value = results
        }
    }

    fun buildSuggestions(query: String, liveResults: List<String>): List<OmniboxSuggestion> {
        val trimmed = query.trim()
        val cfg = settings.value
        val list = mutableListOf<OmniboxSuggestion>()
        val engineLabel = if (cfg.searchEngine == SearchEngine.CUSTOM.id) {
            cfg.customSearchName
        } else {
            (SearchEngine.entries.firstOrNull { it.id == cfg.searchEngine } ?: SearchEngine.DUCKDUCKGO).label
        }

        if (trimmed.isNotEmpty()) {
            val resolved = UrlHelper.resolveUserInput(trimmed, cfg.searchEngine, cfg.customSearchTemplate, cfg.httpsOnlyMode)
            val looksLikeUrl = !trimmed.contains(' ') && (
                trimmed.contains('.') || trimmed.startsWith("http") || trimmed.startsWith("mobcob://") || trimmed.startsWith("localhost")
                )
            if (looksLikeUrl) {
                list += OmniboxSuggestion(trimmed, resolved, "Open address", "URL")
            }
            list += OmniboxSuggestion(
                title = trimmed,
                url = UrlHelper.buildSearchUrl(trimmed, cfg.searchEngine, cfg.customSearchTemplate),
                subtitle = "Search with $engineLabel",
                type = "SEARCH"
            )
            if (cfg.searchSuggestionsEnabled) {
                liveResults.take(10).forEach { suggestion ->
                    if (!suggestion.equals(trimmed, ignoreCase = true)) {
                        list += OmniboxSuggestion(
                            title = suggestion,
                            url = UrlHelper.buildSearchUrl(suggestion, cfg.searchEngine, cfg.customSearchTemplate),
                            subtitle = "Suggested search",
                            type = "LIVE"
                        )
                    }
                }
            }
        }

        val lower = trimmed.lowercase()
        val bmMatches = if (cfg.bookmarkSuggestionsEnabled) {
            bookmarks.value.filter {
                lower.isEmpty() || it.title.lowercase().contains(lower) || it.url.lowercase().contains(lower)
            }.take(6)
        } else emptyList()

        bmMatches.forEach { bm ->
            list += OmniboxSuggestion(bm.title, bm.url, UrlHelper.displayHost(bm.url), "BOOKMARK")
        }

        if (cfg.historySuggestionsEnabled && (!cfg.historyLockEnabled || _isVaultUnlocked.value)) {
            history.value.filter { h ->
                (lower.isEmpty() || h.title.lowercase().contains(lower) || h.url.lowercase().contains(lower)) &&
                    bmMatches.none { it.url == h.url }
            }.distinctBy { it.url }.take(6).forEach { h ->
                list += OmniboxSuggestion(h.title, h.url, UrlHelper.displayHost(h.url), "HISTORY")
            }
        }

        return list.take(18)
    }

    fun navigateToInput(rawInput: String, targetTabId: String = _activeTabId.value) {
        val cfg = settings.value
        val resolved = UrlHelper.resolveUserInput(rawInput, cfg.searchEngine, cfg.customSearchTemplate, cfg.httpsOnlyMode)
        closeOmnibox()
        navigateToUrl(resolved, targetTabId)
    }

    fun allowHttpOnceAndLoad(url: String) {
        httpOnceAllowlist.add(url)
        updateTab(activeTab().id) { it.copy(errorState = PageErrorState()) }
        navigateToUrl(url)
    }

    fun navigateToUrl(url: String, targetTabId: String = _activeTabId.value) {
        clearTransientWebUi(targetTabId)
        refreshNetworkStatus()
        when (url) {
            MOBCOB_PYTHON_URL -> {
                captureActiveTabThumbnail()
                updateTab(targetTabId) {
                    it.copy(
                        url = MOBCOB_PYTHON_URL,
                        title = "mobcob://python",
                        isLoading = false,
                        progress = 0,
                        errorState = PageErrorState(),
                        isOfflineArchive = false
                    )
                }
                _activeOverlay.value = ActiveOverlay.None
                return
            }
            MOBCOB_DIAGNOSTICS_URL -> {
                _activeOverlay.value = ActiveOverlay.Diagnostics
                runWebApiDiagnostics()
                return
            }
            MOBCOB_DOCS_URL -> {
                _activeOverlay.value = ActiveOverlay.Docs
                return
            }
            MOBCOB_HOME_URL -> {
                captureActiveTabThumbnailAsync()
                updateTab(targetTabId) {
                    it.copy(
                        url = MOBCOB_HOME_URL,
                        title = "Start Page",
                        isLoading = false,
                        progress = 0,
                        errorState = PageErrorState(),
                        isOfflineArchive = false
                    )
                }
                _activeOverlay.value = ActiveOverlay.None
                return
            }
        }

        val cfg = settings.value
        val tab = _tabs.value.firstOrNull { it.id == targetTabId }
        val navHost = UrlHelper.displayHost(url).lowercase().removePrefix("www.")
        val matchesCustomSandbox = navHost.isNotBlank() && cfg.customSandboxSites.any { entry ->
            val clean = entry.trim().lowercase().removePrefix("www.")
            clean.isNotBlank() && (navHost == clean || navHost.endsWith(".$clean"))
        }
        val isLocalSafe = UrlHelper.isLocalhostUrl(url) || url.startsWith("file://", ignoreCase = true)
        if (matchesCustomSandbox && tab?.isSandboxed != true) {
            loadUrlInTabSandbox(
                targetTabId,
                url,
                listOf("Site is on your Experimental Sandboxed Sites list"),
                "SAFE",
                "Isolated sandbox session"
            )
            return
        }
        if (!isLocalSafe && tab?.isSandboxed != true && url !in sessionApprovedUnsafeUrls) {
            val assessment = SecurityScanner.scanUrl(url)
            if (assessment.level != RiskLevel.SAFE) {
                val host = UrlHelper.displayHost(url).ifBlank { url }
                if (cfg.askBeforeUnsafeUrl) {
                    _pendingUnsafeUrlPrompt.value = PendingUnsafeUrlPrompt(
                        url = url,
                        host = host,
                        assessment = assessment
                    ) { decision ->
                        _pendingUnsafeUrlPrompt.value = null
                        when (decision) {
                            UnsafeUrlDecision.CANCEL -> {
                                viewModelScope.launch {
                                    repository.recordSecurityAudit(
                                        url = url, host = host, title = host,
                                        riskLevel = assessment.level.name, summary = assessment.summary,
                                        reasons = assessment.reasons, sandboxActions = emptyList(), status = "Blocked"
                                    )
                                }
                                emitSnackbar("Navigation cancelled for safety")
                            }
                            UnsafeUrlDecision.OPEN_SANDBOX -> {
                                loadUrlInTabSandbox(targetTabId, url, assessment.reasons, assessment.level.name, assessment.summary)
                            }
                            UnsafeUrlDecision.OPEN_NORMALLY -> {
                                sessionApprovedUnsafeUrls.add(url)
                                viewModelScope.launch {
                                    repository.recordSecurityAudit(
                                        url = url, host = host, title = host,
                                        riskLevel = assessment.level.name, summary = assessment.summary,
                                        reasons = assessment.reasons, sandboxActions = emptyList(), status = "Allowed"
                                    )
                                }
                                proceedDirectNavigate(url, targetTabId)
                            }
                        }
                    }
                    return
                } else if (cfg.autoSandboxSuspiciousUrls) {
                    loadUrlInTabSandbox(targetTabId, url, assessment.reasons, assessment.level.name, assessment.summary)
                    return
                }
            }
        }
        proceedDirectNavigate(url, targetTabId)
    }

    private fun proceedDirectNavigate(url: String, targetTabId: String) {
        val cfg = settings.value
        if (cfg.httpsOnlyMode && UrlHelper.isInsecureHttp(url) && url !in httpOnceAllowlist) {
            updateTab(targetTabId) {
                it.copy(
                    url = url,
                    title = UrlHelper.displayHost(url),
                    isLoading = false,
                    errorState = PageErrorState(
                        kind = PageErrorKind.HTTPS_BLOCKED,
                        message = "Insecure HTTP connection blocked.",
                        failedUrl = url
                    )
                )
            }
            _activeOverlay.value = ActiveOverlay.None
            return
        }

        updateTab(targetTabId) {
            it.copy(
                url = url,
                title = if (it.url == url) it.title else UrlHelper.displayHost(url),
                isLoading = true,
                progress = 12,
                errorState = PageErrorState(),
                isAtTop = true,
                isOfflineArchive = url.startsWith("file://") && url.endsWith(".mht")
            )
        }
        _activeOverlay.value = ActiveOverlay.None
        GeckoSessionFactory.setTabPageUrl(targetTabId, url)
        webViewPool.get(targetTabId)?.let { entry ->
            entry.lastRequestedUrl = url
            entry.session.loadUri(url)
        }
    }

    fun loadUrlInTabSandbox(
        targetTabId: String,
        url: String,
        reasons: List<String>,
        riskLevel: String = "CAUTION",
        summary: String = "Isolated in Mobcob Sandbox"
    ) {
        val host = UrlHelper.displayHost(url).ifBlank { url }
        webViewPool.remove(targetTabId)
        updateTab(targetTabId) {
            it.copy(
                url = url,
                title = host,
                isPrivate = true,
                isSandboxed = true,
                sandboxReasons = reasons,
                sandboxActions = listOf("Ephemeral session isolated (zero cookies & storage)"),
                isLoading = true,
                progress = 12,
                isAtTop = true,
                errorState = PageErrorState()
            )
        }
        _activeOverlay.value = ActiveOverlay.None
        viewModelScope.launch {
            repository.recordSecurityAudit(
                url = url, host = host, title = host,
                riskLevel = riskLevel, summary = summary,
                reasons = reasons,
                sandboxActions = listOf("Ephemeral session isolated (zero cookies & storage)"),
                status = "Sandboxed"
            )
        }
        emitSnackbar("Opened in Isolated Sandbox — audit saved in Settings")
    }

    fun openUrlInSandboxNewTab(url: String, reasons: List<String> = emptyList()) {
        val assessment = SecurityScanner.scanUrl(url)
        val mergedReasons = reasons.ifEmpty { assessment.reasons }
        val host = UrlHelper.displayHost(url).ifBlank { url }
        val tab = BrowserTab(
            url = url,
            title = host,
            isPrivate = true,
            isSandboxed = true,
            sandboxReasons = mergedReasons,
            sandboxActions = listOf("Ephemeral session isolated (zero cookies & storage)"),
            groupName = "Sandbox",
            isDesktopMode = settings.value.desktopModeDefault,
            isLoading = true,
            progress = 12
        )
        _tabs.update { it + tab }
        _activeTabId.value = tab.id
        _activeOverlay.value = ActiveOverlay.None
        viewModelScope.launch {
            repository.recordSecurityAudit(
                url = url, host = host, title = host,
                riskLevel = assessment.level.name, summary = assessment.summary,
                reasons = mergedReasons,
                sandboxActions = listOf("Ephemeral session isolated (zero cookies & storage)"),
                status = "Sandboxed"
            )
        }
    }

    fun openAuditUrlNormally(audit: SecurityAuditEntity) {
        sessionApprovedUnsafeUrls.add(audit.url)
        viewModelScope.launch { repository.updateAuditStatus(audit.id, "Allowed") }
        _activeOverlay.value = ActiveOverlay.None
        createNewTab(url = audit.url, isPrivate = false, switchTo = true)
    }

    fun openAuditUrlInSandbox(audit: SecurityAuditEntity) {
        _activeOverlay.value = ActiveOverlay.None
        openUrlInSandboxNewTab(audit.url, audit.reasons.lines().filter { it.isNotBlank() })
    }

    fun leaveSandboxOnActiveTab() {
        val tab = activeTab()
        val url = tab.url
        if (!tab.isSandboxed || UrlHelper.isInternalUrl(url)) return
        sessionApprovedUnsafeUrls.add(url)
        webViewPool.remove(tab.id)
        updateTab(tab.id) {
            it.copy(
                isPrivate = false,
                isSandboxed = false,
                sandboxReasons = emptyList(),
                sandboxActions = emptyList()
            )
        }
        proceedDirectNavigate(url, tab.id)
    }

    fun deleteSecurityAudit(id: Long) {
        viewModelScope.launch { repository.deleteSecurityAudit(id) }
    }

    fun clearAllSecurityAudits() {
        viewModelScope.launch {
            repository.clearAllSecurityAudits()
            emitSnackbar("Security audit log cleared")
        }
    }

    fun recordSandboxAction(tabId: String, url: String, action: String) {
        val clean = action.trim()
        if (clean.isBlank()) return
        updateTab(tabId) { tab ->
            if (!tab.isSandboxed || clean in tab.sandboxActions) tab
            else tab.copy(sandboxActions = (tab.sandboxActions + clean).takeLast(30))
        }
        val targetUrl = url.ifBlank { _tabs.value.firstOrNull { it.id == tabId }?.url.orEmpty() }
        if (targetUrl.isNotBlank()) {
            viewModelScope.launch {
                repository.appendSandboxAction(targetUrl, UrlHelper.displayHost(targetUrl), clean)
            }
        }
    }

    fun refreshActiveFromPull() {
        val tab = activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) return
        loadHadErrorTabs[tab.id] = false
        updateTab(tab.id) { it.copy(errorState = PageErrorState(), isLoading = true, progress = 12) }
        val entry = webViewPool.get(tab.id)
        if (entry != null) entry.session.reload() else updateTab(tab.id) { it.copy(isLoading = false) }
    }

    fun createNewTab(
        url: String = MOBCOB_HOME_URL,
        isPrivate: Boolean = false,
        groupName: String = if (isPrivate) "Private" else "General",
        switchTo: Boolean = true
    ): BrowserTab {
        if (switchTo) captureActiveTabThumbnail()
        val tab = BrowserTab(
            url = url,
            title = if (url == MOBCOB_HOME_URL) "Start Page" else UrlHelper.displayHost(url),
            isPrivate = isPrivate,
            groupName = groupName,
            isDesktopMode = settings.value.desktopModeDefault
        )
        _tabs.update { it + tab }
        if (switchTo) {
            _activeTabId.value = tab.id
            _activeOverlay.value = ActiveOverlay.None
            if (isPrivate) {
                _showPrivateTransition.value = true
            }
        }
        return tab
    }

    fun dismissPrivateTransition() {
        _showPrivateTransition.value = false
    }

    fun dismissWashOverlay() {
        _washOverlay.value = null
    }

    fun duplicateTab(tabId: String) {
        val original = _tabs.value.firstOrNull { it.id == tabId } ?: return
        createNewTab(original.url, original.isPrivate, original.groupName, true)
    }

    fun switchTab(tabId: String) {
        if (tabId == _activeTabId.value) {
            _activeOverlay.value = ActiveOverlay.None
            return
        }
        clearTransientWebUi()
        captureActiveTabThumbnailAsync()
        updateTab(tabId) { it.copy(lastUpdated = System.currentTimeMillis()) }
        _activeTabId.value = tabId
        _isFindActive.value = false
        _activeOverlay.value = ActiveOverlay.None
        com.example.engine.DistributedMemoryManager.touchTab(tabId)
        webViewPool.updateActivePriority(tabId)
    }

    fun switchAdjacentTab(delta: Int) {
        val list = _tabs.value
        if (list.size < 2) return
        val currentIdx = list.indexOfFirst { it.id == _activeTabId.value }
        if (currentIdx == -1) return
        val nextIdx = (currentIdx + delta).coerceIn(0, list.lastIndex)
        if (nextIdx != currentIdx) {
            switchTab(list[nextIdx].id)
        }
    }

    fun togglePinTab(tabId: String) = updateTab(tabId) { it.copy(isPinned = !it.isPinned) }
    fun moveTabToGroup(tabId: String, groupName: String) = updateTab(tabId) { it.copy(groupName = groupName) }

    fun mergeTabsIntoFolder(sourceTabId: String, targetTabId: String) {
        if (sourceTabId == targetTabId) return
        val source = _tabs.value.firstOrNull { it.id == sourceTabId } ?: return
        val target = _tabs.value.firstOrNull { it.id == targetTabId } ?: return
        if (source.isPrivate != target.isPrivate) {
            emitSnackbar("Private tabs stay isolated from regular groups")
            return
        }
        val groupName = if (target.groupName != "General") {
            target.groupName
        } else {
            val base = UrlHelper.displayHost(target.url).substringBefore('.').replaceFirstChar { it.uppercaseChar() }
            if (base.isBlank() || base.startsWith("Start")) "Group" else base
        }
        _tabs.update { list ->
            list.map {
                if (it.id == sourceTabId || it.id == targetTabId) it.copy(groupName = groupName) else it
            }
        }
        _selectedTabFolder.value = groupName
        emitSnackbar("Merged into \"$groupName\"")
    }

    // --- Reader Mode ---
    fun openReaderMode() {
        val tab = activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) {
            emitSnackbar("Open an article to use Reader View")
            return
        }
        _isReaderLoading.value = true
        _readerArticle.value = null
        _activeOverlay.value = ActiveOverlay.Reader
        webViewPool.extractReaderArticle(tab.id) { article ->
            _readerArticle.value = article
            _isReaderLoading.value = false
        }
    }

    // --- Encrypted Password Vault (AES-256-GCM) ---
    fun savePassword(siteName: String, siteUrl: String, username: String, rawPassword: String) {
        viewModelScope.launch {
            val encrypted = runCatching { VaultCrypto.encrypt(rawPassword) }.getOrNull()
            if (encrypted == null) {
                emitSnackbar("Could not encrypt password on this device")
                return@launch
            }
            repository.savePassword(
                SavedPasswordEntity(
                    siteName = siteName.ifBlank { UrlHelper.displayHost(siteUrl) },
                    siteUrl = siteUrl,
                    username = username,
                    encryptedPassword = encrypted
                )
            )
            emitSnackbar("Password encrypted & saved")
        }
    }

    fun decryptPassword(encrypted: String): String {
        return runCatching { VaultCrypto.decrypt(encrypted) }.getOrDefault("Unable to decrypt")
    }

    fun deletePassword(id: Long) {
        val snapshot = passwords.value.firstOrNull { it.id == id }
        viewModelScope.launch {
            repository.deletePassword(id)
            if (snapshot != null) {
                emitSnackbar(
                    message = "Removed login for ${snapshot.siteName.ifBlank { snapshot.siteUrl }}",
                    actionLabel = "Undo",
                    durationMillis = 4500L
                ) {
                    viewModelScope.launch { repository.savePassword(snapshot) }
                }
            } else {
                emitSnackbar("Login removed")
            }
        }
    }

    // --- Multi-Account Profile Switching with Wash Animation ---
    fun activeAccount(): BrowserAccountEntity? {
        val id = settings.value.activeAccountId
        return accounts.value.firstOrNull { it.id == id } ?: accounts.value.firstOrNull()
    }

    fun switchAccount(account: BrowserAccountEntity) {
        _activeOverlay.value = ActiveOverlay.None
        _washOverlay.value = WashOverlayState(
            title = "Switching to ${account.displayName}",
            subtitle = "Refreshing workspace & theme…",
            accentColorHex = account.avatarColorHex
        )
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(
                    activeAccountId = account.id,
                    themePalette = account.themePaletteId,
                    customAccentHex = 0L
                )
            }
        }
    }

    fun addAccount(displayName: String, email: String, colorHex: Long, paletteId: String) {
        viewModelScope.launch {
            val newId = repository.addAccount(
                BrowserAccountEntity(
                    displayName = displayName,
                    email = email,
                    avatarColorHex = colorHex,
                    themePaletteId = paletteId
                )
            )
            switchAccount(
                BrowserAccountEntity(
                    id = newId,
                    displayName = displayName,
                    email = email,
                    avatarColorHex = colorHex,
                    themePaletteId = paletteId
                )
            )
        }
    }

    fun deleteAccount(id: Long) {
        viewModelScope.launch {
            repository.deleteAccount(id)
            if (settings.value.activeAccountId == id) {
                accounts.value.firstOrNull { it.id != id }?.let { fallback ->
                    repository.updateSettings { it.copy(activeAccountId = fallback.id) }
                }
            }
            emitSnackbar("Profile removed")
        }
    }

    // --- One-Tap Burn / Wipe Session ---
    fun burnSession() {
        _activeOverlay.value = ActiveOverlay.None
        _washOverlay.value = WashOverlayState(
            title = "Session Burned",
            subtitle = "Tabs, cache, cookies & storage wiped clean",
            accentColorHex = 0xFFDC2626L
        )
        webViewPool.clearCookies()
        webViewPool.clearCacheAndFormData()
        webViewPool.clearWebStorage()
        closeAllTabs(privateOnly = false)
        _isFindActive.value = false
    }

    fun pruneExpiredTabs(autoDeleteId: String = settings.value.tabAutoDeleteId) {
        val rule = TabAutoDelete.entries.firstOrNull { it.id == autoDeleteId } ?: return
        val maxAge = rule.durationMillis ?: return
        val now = System.currentTimeMillis()
        val activeId = _activeTabId.value
        val toDrop = _tabs.value.filter { !it.isPinned && it.id != activeId && (now - it.lastUpdated) > maxAge }
        if (toDrop.isEmpty()) return
        toDrop.forEach {
            clearTransientWebUi(it.id)
            tabOverridesCache.remove(it.id)
            webViewPool.remove(it.id)
        }
        val dropIds = toDrop.map { it.id }.toSet()
        _tabs.update { list -> list.filterNot { it.id in dropIds } }
    }

    fun closeTab(tabId: String) {
        val list = _tabs.value
        val target = list.firstOrNull { it.id == tabId } ?: return
        if (!target.isPrivate) {
            recentlyClosedStack.addLast(target)
            if (recentlyClosedStack.size > 10) recentlyClosedStack.removeFirst()
        }
        clearTransientWebUi(tabId)
        tabOverridesCache.remove(tabId)
        webViewPool.remove(tabId)

        val remaining = list.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val fresh = BrowserTab(url = MOBCOB_HOME_URL, title = "Start Page")
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) _activeTabId.value = remaining.last().id
        }

        if (!target.isPrivate) emitSnackbar("Tab closed", "Undo") { reopenLastClosedTab() }
    }

    fun reopenLastClosedTab() {
        val restored = recentlyClosedStack.removeLastOrNull() ?: return
        val newTab = restored.copy(id = UUID.randomUUID().toString(), lastUpdated = System.currentTimeMillis())
        if (newTab.siteJsAllowed != null || newTab.siteCookiesAllowed != null || newTab.siteAdBlockEnabled != null) {
            tabOverridesCache[newTab.id] = Triple(newTab.siteJsAllowed, newTab.siteCookiesAllowed, newTab.siteAdBlockEnabled)
        }
        _tabs.update { it + newTab }
        _activeTabId.value = newTab.id
        _activeOverlay.value = ActiveOverlay.None
    }

    fun canReopenClosedTab(): Boolean = recentlyClosedStack.isNotEmpty()

    fun closeAllTabs(privateOnly: Boolean = false) {
        val keep = if (privateOnly) _tabs.value.filterNot { it.isPrivate } else emptyList()
        val toRemove = if (privateOnly) _tabs.value.filter { it.isPrivate } else _tabs.value
        val previousActiveId = _activeTabId.value
        val restorable = if (!privateOnly) toRemove.filterNot { it.isPrivate } else emptyList()
        toRemove.forEach {
            clearTransientWebUi(it.id)
            tabOverridesCache.remove(it.id)
            webViewPool.remove(it.id)
        }
        if (keep.isEmpty()) {
            val fresh = BrowserTab(url = MOBCOB_HOME_URL, title = "Start Page")
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
        } else {
            _tabs.value = keep
            if (keep.none { it.id == _activeTabId.value }) _activeTabId.value = keep.last().id
        }
        if (restorable.isNotEmpty()) {
            emitSnackbar(
                message = "Closed ${restorable.size} tab${if (restorable.size == 1) "" else "s"}",
                actionLabel = "Undo",
                durationMillis = 4500L
            ) {
                _tabs.value = restorable
                _activeTabId.value = restorable.firstOrNull { it.id == previousActiveId }?.id ?: restorable.last().id
            }
        }
    }

    fun captureActiveTabThumbnail() {
        val tabId = _activeTabId.value
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.url == MOBCOB_HOME_URL) return
        val bmp = webViewPool.captureThumbnail(tabId) ?: return
        updateTab(tabId) { it.copy(thumbnail = bmp) }
    }

    fun captureActiveTabThumbnailAsync() {
        val tabId = _activeTabId.value
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.url == MOBCOB_HOME_URL) return
        val onDone: (android.graphics.Bitmap?) -> Unit = { bmp ->
            if (bmp != null) {
                updateTab(tabId) { it.copy(thumbnail = bmp) }
            }
        }
        webViewPool.captureThumbnailAsync(tabId, onDone)
    }

    fun goBack() {
        val tab = activeTab()
        val entry = webViewPool.get(tab.id)
        if (entry != null && entry.canGoBack) {
            updateTab(tab.id) { it.copy(errorState = PageErrorState()) }
            entry.session.goBack()
        } else if (tab.url != MOBCOB_HOME_URL) {
            navigateToUrl(MOBCOB_HOME_URL, tab.id)
        }
    }

    fun goForward() {
        val tab = activeTab()
        val entry = webViewPool.get(tab.id)
        if (entry != null && entry.canGoForward) {
            updateTab(tab.id) { it.copy(errorState = PageErrorState()) }
            entry.session.goForward()
        }
    }

    fun reloadOrStop() {
        val tab = activeTab()
        if (tab.url == MOBCOB_HOME_URL || tab.url == MOBCOB_PYTHON_URL) return
        val entry = webViewPool.get(tab.id)
        if (entry == null) {
            updateTab(tab.id) { it.copy(errorState = PageErrorState(), isLoading = true) }
            return
        }
        if (tab.errorState.kind != PageErrorKind.NONE) {
            refreshNetworkStatus()
            val targetUrl = tab.errorState.failedUrl.ifBlank { tab.url }
            if (targetUrl.isBlank() || targetUrl.startsWith("about:neterror", ignoreCase = true)) {
                navigateToUrl(MOBCOB_HOME_URL, tab.id)
                return
            }
            val cfg = settings.value
            if (cfg.httpsOnlyMode && UrlHelper.isInsecureHttp(targetUrl) && targetUrl !in httpOnceAllowlist) {
                navigateToUrl(targetUrl, tab.id)
                return
            }
            loadHadErrorTabs[tab.id] = false
            updateTab(tab.id) {
                it.copy(
                    url = targetUrl,
                    isLoading = true,
                    progress = 12,
                    errorState = it.errorState.copy(isRetrying = true)
                )
            }
            entry.lastRequestedUrl = targetUrl
            entry.session.loadUri(targetUrl)
            return
        }
        if (tab.isLoading) {
            entry.session.stop()
            updateTab(tab.id) { it.copy(isLoading = false) }
        } else {
            refreshNetworkStatus()
            loadHadErrorTabs[tab.id] = false
            updateTab(tab.id) { it.copy(errorState = PageErrorState()) }
            val cur = entry.currentUrl
            if (cur.startsWith("about:neterror", ignoreCase = true)) {
                entry.lastRequestedUrl = tab.url
                entry.session.loadUri(tab.url)
            } else {
                entry.session.reload()
            }
        }
    }

    // --- Per-Site Controls from URL Bar SiteInfoSheet ---
    fun getActiveCertificateInfo(): SiteCertificateInfo {
        val tab = activeTab()
        return webViewPool.getCertificateInfo(tab.id, tab.url)
    }

    fun effectiveJsForTab(tab: BrowserTab): Boolean {
        val cfg = settings.value
        return tab.siteJsAllowed ?: when {
            !cfg.javaScriptEnabled -> false
            cfg.jsPolicy == JsPolicy.BLOCK_ALL.id -> false
            cfg.jsPolicy == JsPolicy.ALLOW_ALL.id -> true
            else -> false
        }
    }

    fun toggleTabSiteJs(enabled: Boolean) {
        val tab = activeTab()
        updateTab(tab.id) { it.copy(siteJsAllowed = enabled) }
        webViewPool.get(tab.id)?.let { entry ->
            GeckoSessionFactory.applySessionSettings(
                entry = entry,
                settings = settings.value,
                isDesktop = tab.isDesktopMode,
                siteJsAllowed = enabled,
                siteCookiesAllowed = tab.siteCookiesAllowed,
                isBatterySaverActive = _isBatterySaverActive.value
            )
            entry.session.reload()
        }
        emitSnackbar(if (enabled) "JavaScript allowed for this tab" else "JavaScript blocked for this tab")
    }

    fun toggleTabSiteCookies(enabled: Boolean) {
        val tab = activeTab()
        updateTab(tab.id) { it.copy(siteCookiesAllowed = enabled) }
        webViewPool.get(tab.id)?.let { entry ->
            GeckoSessionFactory.applySessionSettings(
                entry = entry,
                settings = settings.value,
                isDesktop = tab.isDesktopMode,
                siteJsAllowed = tab.siteJsAllowed,
                siteCookiesAllowed = enabled,
                isBatterySaverActive = _isBatterySaverActive.value
            )
            if (!enabled) {
                webViewPool.clearSiteStorage(tab.url)
            }
            entry.session.reload()
        }
        emitSnackbar(if (enabled) "Cookies enabled for this site" else "Cookies blocked & cleared for this site")
    }

    fun toggleTabSiteAdBlock(enabled: Boolean) {
        val tab = activeTab()
        updateTab(tab.id) { it.copy(siteAdBlockEnabled = enabled) }
        webViewPool.get(tab.id)?.session?.reload()
        emitSnackbar(if (enabled) "Ad & tracker blocker enabled" else "Ad blocker paused for this tab")
    }

    fun isCompatModeForTab(tab: BrowserTab): Boolean {
        return !tab.isSandboxed && GeckoSessionFactory.isUrlInCompatMode(tab.url, settings.value)
    }

    fun toggleCompatModeForActiveTab(enabled: Boolean) {
        val tab = activeTab()
        val host = GeckoSessionFactory.normalizeHost(tab.url)
        if (host.isBlank() || UrlHelper.isInternalUrl(tab.url)) {
            emitSnackbar("Open a website first to change Pure Gecko Mode")
            return
        }
        val updatedSettings = settings.value.let { current ->
            val nextSites = if (enabled) current.compatSites + host else current.compatSites - host
            current.copy(compatSites = nextSites)
        }
        updateSettings { updatedSettings }
        webViewPool.get(tab.id)?.let { entry ->
            GeckoSessionFactory.applySessionSettings(
                entry = entry,
                settings = updatedSettings,
                isDesktop = tab.isDesktopMode,
                siteJsAllowed = tab.siteJsAllowed,
                siteCookiesAllowed = tab.siteCookiesAllowed,
                isBatterySaverActive = _isBatterySaverActive.value,
                urlOverride = tab.url
            )
            entry.session.reload()
        }
        emitSnackbar(
            if (enabled) "Pure Gecko Mode ON for $host (all shields paused)"
            else "Pure Gecko Mode OFF for $host (normal shields restored)"
        )
    }

    fun getSandboxPersonaLabel(tab: BrowserTab): String {
        if (!tab.isSandboxed) return ""
        return webViewPool.get(tab.id)?.sandboxPersona?.shortLabel()
            ?: com.example.engine.SandboxPersona.forTab(tab.id).shortLabel()
    }

    fun toggleAutopilotMode(enabled: Boolean) {
        updateSettings { current ->
            if (enabled) {
                current.copy(
                    autopilotMode = true,
                    adBlockerEnabled = true,
                    trackerShield = true,
                    blockPopups = false,
                    defaultApproximateLocation = true,
                    compatSites = current.compatSites + setOf("beyoneer.xyz")
                )
            } else {
                current.copy(autopilotMode = false)
            }
        }
        emitSnackbar(
            if (enabled) "Autopilot ON — stays active automatically while you browse"
            else "Autopilot OFF"
        )
    }

    fun setActiveTabContainer(container: com.example.data.TabContainer) {
        val tab = activeTab()
        if (tab.isPrivate || tab.isSandboxed) {
            emitSnackbar("Container switching applies to regular tabs")
            return
        }
        if (tab.containerId == container.id) return
        val targetUrl = tab.url
        updateTab(tab.id) { it.copy(containerId = container.id, isLoading = !UrlHelper.isInternalUrl(targetUrl), progress = 12) }
        // Recreate the GeckoSession so Gecko assigns the isolated contextId container cleanly.
        webViewPool.remove(tab.id)
        emitSnackbar("Moved tab to ${container.label} container (isolated cookies & storage)")
    }

    fun applyPrivacyPreset(preset: com.example.data.PrivacyPreset) {
        updateSettings { com.example.engine.PrivacyShieldEngine.applyPreset(it, preset) }
        emitSnackbar("Privacy Shield set to ${preset.label}")
    }

    fun clearActiveSiteData() {
        val tab = activeTab()
        webViewPool.clearSiteStorage(tab.url)
        emitSnackbar("Site data cleared")
    }

    fun toggleDesktopMode() {
        val tab = activeTab()
        val next = !tab.isDesktopMode
        updateTab(tab.id) { it.copy(isDesktopMode = next) }
        webViewPool.get(tab.id)?.let { entry ->
            cacheBypassReloadTabs.add(tab.id)
            GeckoSessionFactory.applySessionSettings(
                entry = entry,
                settings = settings.value,
                isDesktop = next,
                siteJsAllowed = tab.siteJsAllowed,
                siteCookiesAllowed = tab.siteCookiesAllowed,
                isBatterySaverActive = _isBatterySaverActive.value
            )
            val curUrl = entry.currentUrl
            if (!next && curUrl.contains("app=desktop", ignoreCase = true)) {
                val cleaned = runCatching {
                    val uri = Uri.parse(curUrl)
                    val builder = uri.buildUpon().clearQuery()
                    uri.queryParameterNames.forEach { key ->
                        if (!key.equals("app", ignoreCase = true) &&
                            !key.equals("persist_app", ignoreCase = true)
                        ) {
                            uri.getQueryParameters(key).forEach { value ->
                                builder.appendQueryParameter(key, value)
                            }
                        }
                    }
                    builder.build().toString()
                }.getOrDefault(curUrl)
                entry.lastRequestedUrl = cleaned
                entry.session.loadUri(cleaned)
            } else {
                entry.session.reload()
            }
        }
        emitSnackbar(if (next) "Desktop site enabled" else "Mobile site enabled")
    }

    // --- History Vault Lock (4-digit PIN) ---
    fun setupHistoryPin(pin: String) {
        viewModelScope.launch {
            val hash = BrowserWorkerPool.hashPin(pin)
            repository.updateSettings { it.copy(historyLockEnabled = true, historyPinHash = hash) }
            _isVaultUnlocked.value = false
            emitSnackbar("History Vault code saved")
        }
    }

    fun unlockHistoryVault(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val hash = BrowserWorkerPool.hashPin(pin)
            val ok = hash == settings.value.historyPinHash
            if (ok) _isVaultUnlocked.value = true
            onResult(ok)
        }
    }

    fun lockHistoryVault() {
        _isVaultUnlocked.value = false
        emitSnackbar("History locked")
    }

    fun disableHistoryLock() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(historyLockEnabled = false, historyPinHash = "") }
            _isVaultUnlocked.value = true
            emitSnackbar("History lock turned off")
        }
    }

    fun resetHistoryVault() {
        viewModelScope.launch {
            repository.clearAllHistory()
            repository.updateSettings { it.copy(historyLockEnabled = false, historyPinHash = "") }
            _isVaultUnlocked.value = true
            emitSnackbar("History vault reset. You can set a new code anytime.")
        }
    }

    // --- Bookmarks & History ---
    fun toggleBookmarkCurrentPage() {
        val tab = activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) return
        viewModelScope.launch {
            if (repository.isBookmarked(tab.url)) {
                repository.deleteBookmarkByUrl(tab.url)
                emitSnackbar("Bookmark removed")
            } else {
                repository.addBookmark(tab.title, tab.url, "General", false)
                emitSnackbar("Bookmark saved")
            }
        }
    }

    fun addBookmark(title: String, url: String, folder: String, isPinned: Boolean) {
        viewModelScope.launch {
            val cfg = settings.value
            val normalized = UrlHelper.resolveUserInput(url, cfg.searchEngine, cfg.customSearchTemplate, cfg.httpsOnlyMode)
            repository.addBookmark(title, normalized, folder, isPinned)
            emitSnackbar("Bookmark saved")
        }
    }

    fun updateBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { repository.updateBookmark(bookmark) }
    }

    fun deleteBookmark(id: Long) {
        val snapshot = bookmarks.value.firstOrNull { it.id == id }
        viewModelScope.launch {
            repository.deleteBookmarkById(id)
            if (snapshot != null) {
                emitSnackbar(
                    message = "Removed \"${snapshot.title}\"",
                    actionLabel = "Undo",
                    durationMillis = 4500L
                ) {
                    viewModelScope.launch { repository.restoreBookmark(snapshot) }
                }
            }
        }
    }

    fun removeShortcutWithUndo(bookmark: BookmarkEntity) {
        viewModelScope.launch {
            repository.deleteBookmarkById(bookmark.id)
            emitSnackbar(
                message = "Removed ${bookmark.title}",
                actionLabel = "Undo",
                durationMillis = 4500L
            ) {
                viewModelScope.launch { repository.restoreBookmark(bookmark) }
            }
        }
    }

    fun renameBookmark(id: Long, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) return
        val existing = bookmarks.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            repository.updateBookmark(existing.copy(title = cleaned))
            emitSnackbar("Renamed to \"$cleaned\"")
        }
    }

    fun toggleLockBookmark(bookmark: BookmarkEntity) {
        val next = !bookmark.isLocked
        viewModelScope.launch {
            repository.updateBookmark(bookmark.copy(isLocked = next))
            emitSnackbar(
                if (next) "Locked \"${bookmark.title}\" in place"
                else "Unlocked \"${bookmark.title}\""
            )
        }
    }

    fun reorderPinnedBookmarks(orderedIds: List<Long>) {
        viewModelScope.launch {
            repository.reorderPinnedBookmarks(orderedIds)
        }
    }

    fun deleteHistoryItem(id: Long) {
        val snapshot = history.value.firstOrNull { it.id == id }
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
            if (snapshot != null) {
                emitSnackbar(
                    message = "Entry deleted",
                    actionLabel = "Undo",
                    durationMillis = 4000L
                ) {
                    viewModelScope.launch { repository.restoreHistoryItem(snapshot, settings.value.encryptHistoryAtRest) }
                }
            }
        }
    }

    fun clearHistory(hoursBack: Int?) {
        val cutoff = hoursBack?.let { System.currentTimeMillis() - (it * 3_600_000L) }
        val snapshot = history.value.filter { entry -> cutoff == null || entry.visitedAt >= cutoff }
        viewModelScope.launch {
            if (cutoff == null) repository.clearAllHistory()
            else repository.clearHistorySince(cutoff)
            val label = when (hoursBack) {
                1 -> "Cleared last hour"
                24 -> "Cleared last 24 hours"
                else -> "Wiped browsing history"
            }
            if (snapshot.isNotEmpty()) {
                emitSnackbar(
                    message = label,
                    actionLabel = "Undo",
                    durationMillis = 4500L
                ) {
                    viewModelScope.launch { repository.restoreHistoryAll(snapshot, settings.value.encryptHistoryAtRest) }
                }
            } else {
                emitSnackbar(label)
            }
        }
    }

    fun openPrivateSearch(rawInput: String) {
        val cleaned = rawInput.trim()
        if (cleaned.isEmpty()) return
        val cfg = settings.value
        val target = UrlHelper.resolveUserInput(cleaned, cfg.searchEngine, cfg.customSearchTemplate, cfg.httpsOnlyMode)
        closeOmnibox()
        createNewTab(url = target, isPrivate = true, groupName = "Private", switchTo = true)
    }

    fun wipeCookiesNow(showToast: Boolean = true) {
        webViewPool.clearCookies()
        if (showToast) emitSnackbar("All cookies cleared")
    }

    fun clearAllDownloads() {
        viewModelScope.launch {
            repository.clearDownloads()
            emitSnackbar("Downloads list cleared")
        }
    }

    fun clearAllOfflineArchives() {
        viewModelScope.launch {
            repository.clearOfflineArchives(archivesDir)
            emitSnackbar("Offline pages wiped")
        }
    }

    // --- Offline Archiving & Downloads with Notification Support ---
    fun saveCurrentPageOffline() {
        val tab = activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) {
            emitSnackbar("Open a webpage to save it offline")
            return
        }
        val safeName = "${UrlHelper.sanitizeFileName(tab.title)}_${System.currentTimeMillis()}.mht"
        val targetFile = File(archivesDir, safeName)
        webViewPool.saveWebArchive(tab.id, targetFile) { savedPath ->
            if (!savedPath.isNullOrBlank()) {
                val size = File(savedPath).length()
                viewModelScope.launch {
                    repository.addOfflineArchive(
                        OfflineArchiveEntity(title = tab.title, url = tab.url, filePath = savedPath, sizeBytes = size)
                    )
                    emitSnackbar("Page saved for offline reading")
                }
            } else {
                emitSnackbar("Could not save this page offline")
            }
        }
    }

    fun openOfflineArchive(archive: OfflineArchiveEntity) {
        val file = File(archive.filePath)
        if (!file.exists()) {
            emitSnackbar("Archived file no longer exists")
            return
        }
        createNewTab(Uri.fromFile(file).toString(), false, "Research", true)
        updateTab(_activeTabId.value) { it.copy(title = archive.title, isOfflineArchive = true) }
    }

    fun deleteOfflineArchive(archive: OfflineArchiveEntity) {
        undoneArchiveIds.remove(archive.id)
        viewModelScope.launch {
            repository.deleteOfflineArchiveRowOnly(archive.id)
            emitSnackbar(
                message = "Deleted \"${archive.title}\"",
                actionLabel = "Undo",
                durationMillis = 4500L
            ) {
                undoneArchiveIds.add(archive.id)
                viewModelScope.launch { repository.addOfflineArchive(archive) }
            }
            delay(5000L)
            if (archive.id !in undoneArchiveIds) {
                repository.deleteOfflineArchiveFileOnly(archive.filePath)
            }
            undoneArchiveIds.remove(archive.id)
        }
    }

    fun dismissSecurityBannerFor(url: String) {
        val host = UrlHelper.displayHost(url)
        _dismissedRiskKeys.update { keys ->
            buildSet {
                addAll(keys)
                if (url.isNotBlank()) add(url)
                if (host.isNotBlank()) add(host)
            }
        }
    }

    fun requestDownload(
        url: String,
        contentDisposition: String = "",
        mimeType: String = "",
        contentLength: Long = 0L
    ) {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val assessment = SecurityScanner.scanDownload(url, fileName, mimeType)
        if (assessment.level != RiskLevel.SAFE) {
            _pendingDownloadWarning.value = PendingDownloadWarning(
                url = url,
                fileName = fileName,
                mimeType = mimeType,
                contentDisposition = contentDisposition,
                contentLength = contentLength,
                assessment = assessment
            )
            return
        }
        proceedWithDownload(url, contentDisposition, mimeType, contentLength)
    }

    fun confirmPendingDownload() {
        val warning = _pendingDownloadWarning.value ?: return
        _pendingDownloadWarning.value = null
        proceedWithDownload(warning.url, warning.contentDisposition, warning.mimeType, warning.contentLength)
    }

    fun dismissPendingDownload() {
        _pendingDownloadWarning.value = null
        emitSnackbar("Download cancelled for safety")
    }

    private fun proceedWithDownload(
        url: String,
        contentDisposition: String,
        mimeType: String,
        contentLength: Long
    ) {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        if (url.startsWith("blob:", ignoreCase = true)) {
            val started = webViewPool.fetchBlobForDownload(activeTab().id, url, fileName, mimeType)
            if (!started) emitSnackbar("Unable to download blob from inactive page")
            else emitSnackbar("Saving $fileName…")
            return
        }
        if (url.startsWith("data:", ignoreCase = true)) {
            handleBlobDownloadData(url, fileName, mimeType)
            return
        }
        if (settings.value.downloadNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestRuntimePermissionsIfNeeded(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS)
            ) {
                executeDownload(url, contentDisposition, mimeType, contentLength)
            }
        } else {
            executeDownload(url, contentDisposition, mimeType, contentLength)
        }
    }

    private fun handleBlobDownloadData(dataUrl: String, fileName: String, mimeType: String) {
        if (dataUrl.isBlank() || !dataUrl.startsWith("data:", ignoreCase = true)) {
            emitSnackbar("Could not read generated download data")
            return
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val savedResult = runCatching {
                val commaIdx = dataUrl.indexOf(',')
                require(commaIdx > 0)
                val header = dataUrl.substring(5, commaIdx)
                val payload = dataUrl.substring(commaIdx + 1)
                val resolvedMime = mimeType.ifBlank {
                    header.substringBefore(';').ifBlank { "application/octet-stream" }
                }
                val bytes = if (header.contains(";base64", ignoreCase = true)) {
                    Base64.decode(payload, Base64.DEFAULT)
                } else {
                    Uri.decode(payload).toByteArray(Charsets.UTF_8)
                }
                val safeFile = UrlHelper.sanitizeFileName(fileName.ifBlank { "download_${System.currentTimeMillis()}" })
                val app = getApplication<Application>()
                val uriStr: String
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safeFile)
                        put(MediaStore.Downloads.MIME_TYPE, resolvedMime)
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = app.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: error("MediaStore insert failed")
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    uriStr = uri.toString()
                } else {
                    @Suppress("DEPRECATION")
                    val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).apply { mkdirs() }
                    val outFile = File(dir, safeFile)
                    outFile.writeBytes(bytes)
                    uriStr = Uri.fromFile(outFile).toString()
                }
                Triple(safeFile, resolvedMime, Pair(uriStr, bytes.size.toLong()))
            }.getOrNull()

            mainHandler.post {
                if (savedResult != null) {
                    val (safeFile, resolvedMime, pair) = savedResult
                    val (uriStr, byteCount) = pair
                    viewModelScope.launch {
                        repository.addDownload(
                            DownloadEntity(
                                fileName = safeFile,
                                url = uriStr,
                                mimeType = resolvedMime,
                                sizeBytes = byteCount,
                                status = "Complete"
                            )
                        )
                    }
                    if (settings.value.downloadNotifications) {
                        BrowserWorkerPool.postDownloadNotification(
                            getApplication(),
                            "Downloaded $safeFile",
                            UrlHelper.formatBytes(byteCount)
                        )
                    }
                    emitSnackbar("Downloaded: $safeFile")
                } else {
                    emitSnackbar("Failed to save generated file")
                }
            }
        }
    }

    private fun executeDownload(
        url: String,
        contentDisposition: String,
        mimeType: String,
        contentLength: Long
    ) {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val dmId = runCatching {
            val dm = getApplication<Application>().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(fileName)
                .setDescription("Mobcob Browser download")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            dm.enqueue(req)
        }.getOrDefault(-1L)

        val notifId = BrowserWorkerPool.nextNotificationId()
        viewModelScope.launch {
            val rowId = repository.addDownload(
                DownloadEntity(
                    fileName = fileName,
                    url = url,
                    mimeType = mimeType,
                    sizeBytes = contentLength.coerceAtLeast(0L),
                    downloadManagerId = dmId,
                    status = if (dmId >= 0) "Downloading" else "Failed"
                )
            )
            if (dmId >= 0) {
                pollDownloadProgress(rowId = rowId, dmId = dmId, fileName = fileName, notificationId = notifId)
            }
        }
        if (dmId >= 0 && settings.value.downloadNotifications) {
            BrowserWorkerPool.postDownloadProgressNotification(
                context = getApplication(),
                notificationId = notifId,
                title = "Downloading $fileName",
                message = "Starting download…",
                progress = 0,
                indeterminate = true
            )
        }
        emitSnackbar(if (dmId >= 0) "Download started: $fileName" else "Unable to start download")
    }

    private suspend fun pollDownloadProgress(
        rowId: Long,
        dmId: Long,
        fileName: String,
        notificationId: Int
    ) {
        val dm = runCatching {
            getApplication<Application>().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        }.getOrNull() ?: return
        var lastProgress = -1
        for (attempt in 0 until 450) {
            delay(650)
            val query = DownloadManager.Query().setFilterById(dmId)
            var status = -1
            var soFar = 0L
            var total = 0L
            runCatching {
                dm.query(query)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        soFar = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    }
                }
            }
            when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    val finalSize = total.coerceAtLeast(soFar).coerceAtLeast(0L)
                    repository.updateDownloadStatus(rowId, "Complete", finalSize)
                    if (settings.value.downloadNotifications) {
                        BrowserWorkerPool.postDownloadCompleteNotification(
                            context = getApplication(),
                            notificationId = notificationId,
                            title = "Downloaded $fileName",
                            message = if (finalSize > 0L) UrlHelper.formatBytes(finalSize) else "Complete"
                        )
                    }
                    return
                }
                DownloadManager.STATUS_FAILED -> {
                    repository.updateDownloadStatus(rowId, "Failed", soFar.coerceAtLeast(0L))
                    if (settings.value.downloadNotifications) {
                        BrowserWorkerPool.postDownloadCompleteNotification(
                            context = getApplication(),
                            notificationId = notificationId,
                            title = "Download failed: $fileName",
                            message = "Tap to retry",
                            isError = true
                        )
                    }
                    return
                }
                DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PENDING -> {
                    val indeterminate = total <= 0L
                    val pct = if (indeterminate) 0 else ((soFar * 100L) / total).toInt().coerceIn(0, 100)
                    if (settings.value.downloadNotifications && (indeterminate || pct != lastProgress)) {
                        lastProgress = pct
                        val msg = if (indeterminate) {
                            if (soFar > 0L) UrlHelper.formatBytes(soFar) else "Downloading…"
                        } else {
                            "$pct% · ${UrlHelper.formatBytes(soFar)} / ${UrlHelper.formatBytes(total)}"
                        }
                        BrowserWorkerPool.postDownloadProgressNotification(
                            context = getApplication(),
                            notificationId = notificationId,
                            title = "Downloading $fileName",
                            message = msg,
                            progress = pct,
                            indeterminate = indeterminate
                        )
                    }
                }
                -1 -> if (attempt > 3) return
            }
        }
    }

    fun deleteDownload(id: Long) {
        val snapshot = downloads.value.firstOrNull { it.id == id }
        viewModelScope.launch {
            repository.deleteDownload(id)
            if (snapshot != null) {
                emitSnackbar(
                    message = "Removed ${snapshot.fileName}",
                    actionLabel = "Undo",
                    durationMillis = 4500L
                ) {
                    viewModelScope.launch { repository.addDownload(snapshot) }
                }
            }
        }
    }

    // --- Find in Page ---
    fun openFindInPage() {
        _isFindActive.value = true
        _activeOverlay.value = ActiveOverlay.None
    }

    fun closeFindInPage() {
        _isFindActive.value = false
        _findQuery.value = ""
        _findMatchIndex.value = 0
        _findMatchTotal.value = 0
        webViewPool.clearMatches(activeTab().id)
    }

    fun updateFindQuery(query: String) {
        _findQuery.value = query
        val tabId = activeTab().id
        if (query.isBlank()) {
            webViewPool.clearMatches(tabId)
            _findMatchIndex.value = 0
            _findMatchTotal.value = 0
        } else {
            webViewPool.findInPage(tabId, query) { current, total ->
                _findMatchIndex.value = current
                _findMatchTotal.value = total
            }
        }
    }

    fun findNext(forward: Boolean) {
        val q = _findQuery.value
        if (q.isBlank()) return
        webViewPool.findNext(activeTab().id, q, forward) { current, total ->
            _findMatchIndex.value = current
            _findMatchTotal.value = total
        }
    }

    // --- Fullscreen ---
    fun hideFullscreenView() {
        _isFullscreen.value = false
        webViewPool.get(activeTab().id)?.let { entry ->
            if (!entry.isDestroyed) runCatching { entry.session.exitFullScreen() }
        }
    }

    fun onFileChooserResult(uris: Array<Uri>?) {
        val cb = pendingFileChooserCallback
        pendingFileChooserCallback = null
        cb?.invoke(uris)
    }

    // --- Permissions (Exact vs Approximate Location + Private/Sandbox Privacy) ---
    private fun handleGeolocationRequest(origin: String, handle: GeckoSessionFactory.PermissionHandle) {
        val active = activeTab()
        val host = UrlHelper.extractHost(origin).ifBlank { origin }.lowercase().removePrefix("www.")
        val tabUrl = active.url
        if (active.isSandboxed) {
            // Sandbox tabs never touch real device GPS — persona handles random fake coordinates.
            handle.grant(true, false)
            return
        }
        val isPrivateTab = active.isPrivate
        val verdict = SecurityScanner.assessPermissionProbe(
            requestingOriginUrl = origin,
            topLevelPageUrl = tabUrl,
            permissionType = "Location"
        )
        val approxPerms = arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        val exactPerms = arrayOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        )
        pendingGeolocationHandle?.deny()
        pendingGeolocationHandle = handle

        fun grantWithPrecision(exact: Boolean, remember: Boolean) {
            val allowExact = exact && !isPrivateTab
            val targetPerms = if (allowExact) exactPerms else approxPerms
            webViewPool.get(active.id)?.let { entry ->
                entry.locationPrecision = if (allowExact) "exact" else "approximate"
                GeckoSessionFactory.sendShieldConfig(
                    entry = entry,
                    settings = settings.value,
                    blockCookies = active.siteCookiesAllowed == false || !settings.value.acceptCookies
                )
            }
            requestRuntimePermissionsIfNeeded(targetPerms) { resMap ->
                val ok = if (allowExact) {
                    resMap[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        resMap[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
                } else {
                    resMap[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
                }
                pendingGeolocationHandle = null
                handle.grant(ok, remember && ok && !verdict.isSuspicious)
            }
        }

        viewModelScope.launch {
            if (verdict.isSuspicious) {
                repository.recordSecurityAudit(
                    url = tabUrl.ifBlank { origin },
                    host = host,
                    title = host,
                    riskLevel = verdict.level.name,
                    summary = "Suspicious Location permission probe",
                    reasons = listOf(verdict.reason),
                    sandboxActions = emptyList(),
                    status = "Prompted"
                )
            }
            val saved = if (verdict.isSuspicious || isPrivateTab) null else repository.getSitePermission(host, "LOCATION")
            if (saved != null) {
                if (saved.granted) {
                    val useExact = !settings.value.defaultApproximateLocation
                    grantWithPrecision(exact = useExact, remember = false)
                } else {
                    pendingGeolocationHandle = null
                    handle.deny()
                }
                return@launch
            }
            _pendingPermissionPrompt.value?.onDecision?.invoke(false, false)
            _pendingPermissionPrompt.value = PendingPermissionPrompt(
                host = host,
                permissionType = "LOCATION",
                label = if (isPrivateTab) {
                    "access an approximate area only (Private Mode blocks exact GPS)"
                } else {
                    "access your location (Approximate ~2–5 km is default)"
                },
                warningReason = verdict.reason,
                isSuspicious = verdict.isSuspicious,
                confirmLabel = if (isPrivateTab) "Allow Approximate" else "Approximate",
                secondaryConfirmLabel = if (isPrivateTab) null else "Exact GPS",
                onSecondaryConfirm = if (isPrivateTab) null else { remember ->
                    _pendingPermissionPrompt.value = null
                    if (remember && !verdict.isSuspicious) {
                        viewModelScope.launch { repository.setSitePermission(host, "LOCATION", true) }
                    }
                    grantWithPrecision(exact = true, remember = remember)
                },
                onSandboxInstead = if (verdict.isSuspicious) {
                    {
                        _pendingPermissionPrompt.value = null
                        pendingGeolocationHandle = null
                        handle.deny()
                        val target = tabUrl.ifBlank { origin }
                        if (target.startsWith("http", ignoreCase = true)) {
                            loadUrlInTabSandbox(active.id, target, listOf(verdict.reason), verdict.level.name, "Isolated due to suspicious permission probe")
                        }
                    }
                } else null
            ) { allow, remember ->
                _pendingPermissionPrompt.value = null
                if (remember && !verdict.isSuspicious && !isPrivateTab) {
                    viewModelScope.launch { repository.setSitePermission(host, "LOCATION", allow) }
                }
                if (allow) {
                    grantWithPrecision(exact = false, remember = remember)
                } else {
                    pendingGeolocationHandle = null
                    handle.deny()
                }
            }
        }
    }

    private fun handleContentPermissionRequest(
        origin: String,
        permissionType: String,
        handle: GeckoSessionFactory.PermissionHandle
    ) {
        val host = UrlHelper.extractHost(origin).ifBlank { origin }.lowercase().removePrefix("www.")
        val friendlyLabel = when (permissionType) {
            "NOTIFICATIONS" -> "show notifications"
            "STORAGE" -> "use persistent storage"
            "XR" -> "access virtual/augmented reality"
            else -> "use a browser feature ($permissionType)"
        }
        pendingContentPermissionHandle?.deny()
        pendingContentPermissionHandle = handle
        viewModelScope.launch {
            val saved = repository.getSitePermission(host, permissionType)
            if (saved != null) {
                pendingContentPermissionHandle = null
                if (saved.granted) handle.grant(true, false) else handle.deny()
                return@launch
            }
            _pendingPermissionPrompt.value?.onDecision?.invoke(false, false)
            _pendingPermissionPrompt.value = PendingPermissionPrompt(
                host = host,
                permissionType = permissionType,
                label = friendlyLabel,
                warningReason = "",
                isSuspicious = false
            ) { allow, remember ->
                _pendingPermissionPrompt.value = null
                pendingContentPermissionHandle = null
                if (remember) {
                    viewModelScope.launch { repository.setSitePermission(host, permissionType, allow) }
                }
                if (allow) handle.grant(true, remember) else handle.deny()
            }
        }
    }

    private fun handleMediaPermissionRequest(
        originStr: String,
        wantsVideo: Boolean,
        wantsAudio: Boolean,
        handle: GeckoSessionFactory.MediaPermissionHandle
    ) {
        val host = UrlHelper.extractHost(originStr).ifBlank { "this site" }.lowercase().removePrefix("www.")
        val osPerms = buildList {
            if (wantsVideo) add(android.Manifest.permission.CAMERA)
            if (wantsAudio) add(android.Manifest.permission.RECORD_AUDIO)
        }.toTypedArray()

        if (osPerms.isEmpty()) {
            handle.reject()
            return
        }

        val label = when {
            wantsVideo && wantsAudio -> "use your camera and microphone"
            wantsVideo -> "use your camera"
            else -> "use your microphone"
        }
        val typeKey = when {
            wantsVideo && wantsAudio -> "CAMERA_MIC"
            wantsVideo -> "CAMERA"
            else -> "MICROPHONE"
        }
        val typeFriendly = when (typeKey) {
            "CAMERA_MIC" -> "Camera & Microphone"
            "CAMERA" -> "Camera"
            else -> "Microphone"
        }
        val tabUrl = activeTab().url
        val verdict = SecurityScanner.assessPermissionProbe(
            requestingOriginUrl = originStr,
            topLevelPageUrl = tabUrl,
            permissionType = typeFriendly
        )

        pendingMediaPermissionHandle = handle

        fun applyPartialGrant(resMap: Map<String, Boolean>) {
            pendingMediaPermissionHandle = null
            val grantVideo = wantsVideo && resMap[android.Manifest.permission.CAMERA] == true
            val grantAudio = wantsAudio && resMap[android.Manifest.permission.RECORD_AUDIO] == true
            if (grantVideo || grantAudio) {
                runCatching { handle.grant(grantVideo, grantAudio) }
            } else {
                runCatching { handle.reject() }
            }
        }

        viewModelScope.launch {
            if (verdict.isSuspicious) {
                repository.recordSecurityAudit(
                    url = tabUrl.ifBlank { originStr },
                    host = host,
                    title = host,
                    riskLevel = verdict.level.name,
                    summary = "Suspicious $typeFriendly permission probe",
                    reasons = listOf(verdict.reason),
                    sandboxActions = emptyList(),
                    status = "Prompted"
                )
            }
            val saved = if (verdict.isSuspicious) null else repository.getSitePermission(host, typeKey)
            if (saved != null) {
                if (saved.granted) {
                    requestRuntimePermissionsIfNeeded(osPerms) { resMap ->
                        applyPartialGrant(resMap)
                    }
                } else {
                    pendingMediaPermissionHandle = null
                    runCatching { handle.reject() }
                }
                return@launch
            }
            _pendingPermissionPrompt.value?.onDecision?.invoke(false, false)
            _pendingPermissionPrompt.value = PendingPermissionPrompt(
                host = host,
                permissionType = typeKey,
                label = label,
                warningReason = verdict.reason,
                isSuspicious = verdict.isSuspicious,
                onSandboxInstead = if (verdict.isSuspicious) {
                    {
                        _pendingPermissionPrompt.value = null
                        pendingMediaPermissionHandle = null
                        runCatching { handle.reject() }
                        val target = tabUrl.ifBlank { originStr }
                        if (target.startsWith("http", ignoreCase = true)) {
                            loadUrlInTabSandbox(activeTab().id, target, listOf(verdict.reason), verdict.level.name, "Isolated due to suspicious permission probe")
                        }
                    }
                } else null
            ) { allow, remember ->
                _pendingPermissionPrompt.value = null
                if (remember && !verdict.isSuspicious) {
                    viewModelScope.launch { repository.setSitePermission(host, typeKey, allow) }
                }
                if (allow) {
                    requestRuntimePermissionsIfNeeded(osPerms) { resMap ->
                        applyPartialGrant(resMap)
                    }
                } else {
                    pendingMediaPermissionHandle = null
                    runCatching { handle.reject() }
                }
            }
        }
    }

    fun requestRuntimePermissionsIfNeeded(
        permissions: Array<String>,
        onResult: (Map<String, Boolean>) -> Unit
    ) {
        val app = getApplication<Application>()
        val currentStatus = permissions.associateWith { perm ->
            ContextCompat.checkSelfPermission(app, perm) == PackageManager.PERMISSION_GRANTED
        }
        if (currentStatus.values.all { it }) {
            onResult(currentStatus)
        } else {
            _runtimePermissionRequest.value = RuntimePermissionsRequest(permissions, onResult)
        }
    }

    fun consumeRuntimePermissionResult(results: Map<String, Boolean>) {
        val pending = _runtimePermissionRequest.value
        _runtimePermissionRequest.value = null
        pending?.onResult(results)
    }

    fun deleteSitePermission(key: String) {
        viewModelScope.launch { repository.deleteSitePermission(key) }
    }

    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        viewModelScope.launch { repository.updateSettings(transform) }
    }

    fun clearBrowsingData(
        cookies: Boolean,
        cache: Boolean,
        historyItems: Boolean,
        webStorage: Boolean,
        permissions: Boolean,
        archives: Boolean
    ) {
        if (cookies) {
            webViewPool.clearCookies()
        }
        if (cache) {
            webViewPool.clearCacheAndFormData()
        }
        if (webStorage) {
            webViewPool.clearWebStorage()
        }
        viewModelScope.launch {
            if (historyItems) repository.clearAllHistory()
            if (permissions) repository.clearAllSitePermissions()
            if (archives) repository.clearOfflineArchives(archivesDir)
            emitSnackbar("Selected browsing data cleared")
        }
    }

    fun runWebApiDiagnostics() {
        _isRunningDiagnostics.value = true
        val tab = activeTab()
        val liveTabId = if (UrlHelper.isInternalUrl(tab.url)) null else tab.id
        val onDone: (String) -> Unit = { json ->
            val report = MobcobWebScripts.parseDiagnosticsReport(json)
            _diagnosticsReport.value = report
            _diagnostics.value = report.apiItems
            _isRunningDiagnostics.value = false
        }
        webViewPool.runDiagnostics(liveTabId, getApplication(), onDone)
    }

    fun sendDesktopInput(payload: org.json.JSONObject): Boolean {
        val entry = webViewPool.get(_activeTabId.value) ?: return false
        return GeckoSessionFactory.sendDesktopInput(entry, payload)
    }

    fun addCustomSandboxSite(rawInput: String) {
        val cleaned = rawInput.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore('?')
            .removePrefix("www.")
            .lowercase()
        if (cleaned.isBlank() || !cleaned.contains('.')) {
            emitSnackbar("Enter a valid domain (e.g. example.com)")
            return
        }
        updateSettings { it.copy(customSandboxSites = it.customSandboxSites + cleaned) }
        emitSnackbar("$cleaned will open in Sandbox mode")
    }

    fun removeCustomSandboxSite(host: String) {
        updateSettings { it.copy(customSandboxSites = it.customSandboxSites - host) }
    }

    fun endSandboxSession(hostFilter: String? = null) {
        val cleanFilter = hostFilter?.trim()?.lowercase()?.removePrefix("www.").orEmpty()
        val toClose = _tabs.value.filter { t ->
            t.isSandboxed && (cleanFilter.isEmpty() ||
                UrlHelper.displayHost(t.url).lowercase().removePrefix("www.").let { h ->
                    h == cleanFilter || h.endsWith(".$cleanFilter")
                })
        }
        toClose.forEach { t ->
            clearTransientWebUi(t.id)
            tabOverridesCache.remove(t.id)
            webViewPool.remove(t.id)
        }
        if (toClose.isNotEmpty()) {
            val ids = toClose.map { it.id }.toSet()
            val remaining = _tabs.value.filterNot { it.id in ids }
            if (remaining.isEmpty()) {
                val fresh = BrowserTab(url = MOBCOB_HOME_URL, title = "Start Page")
                _tabs.value = listOf(fresh)
                _activeTabId.value = fresh.id
            } else {
                _tabs.value = remaining
                if (_activeTabId.value in ids) _activeTabId.value = remaining.last().id
            }
        }
        webViewPool.clearSandboxProfile()
        emitSnackbar(
            if (cleanFilter.isEmpty()) "Sandbox session ended & data wiped"
            else "Ended sandbox session for $cleanFilter"
        )
    }

    fun updatePythonCode(code: String) {
        _pythonCode.value = code
    }

    fun emitSnackbar(
        message: String,
        actionLabel: String? = null,
        durationMillis: Long = 4500L,
        onAction: (() -> Unit)? = null
    ) {
        _snackbar.tryEmit(SnackbarEvent(message, actionLabel, durationMillis, onAction))
    }

    // --- Page Audio Read-Aloud & WAV Download ---
    fun openPageAudio() {
        val tab = activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) {
            emitSnackbar("Open a webpage to listen or download audio")
            return
        }
        _activeOverlay.value = ActiveOverlay.None
        _pageAudio.value = PageAudioState(isVisible = true, isLoading = true, title = tab.title, url = tab.url)
        val onSpeech: (String, String, String) -> Unit = { title, url, text ->
            val safeText = text.trim()
            if (safeText.isBlank()) {
                _pageAudio.value = PageAudioState(
                    isVisible = true,
                    isLoading = false,
                    title = title,
                    url = url,
                    statusNote = "No readable text found on this page"
                )
            } else {
                val spd = _pageAudio.value.speed
                _pageAudio.value = PageAudioState(
                    isVisible = true,
                    isLoading = false,
                    isSpeaking = true,
                    title = title,
                    url = url,
                    text = safeText,
                    speed = spd
                )
                pageAudioEngine.speak(safeText, spd)
            }
        }
        webViewPool.extractPageSpeechText(tab.id, onSpeech)
    }

    fun togglePageAudioPlay() {
        val current = _pageAudio.value
        if (current.isSpeaking) {
            pageAudioEngine.stop()
        } else if (current.text.isNotBlank()) {
            _pageAudio.update { it.copy(statusNote = "") }
            pageAudioEngine.speak(current.text, current.speed)
        }
    }

    fun setPageAudioSpeed(speed: Float) {
        _pageAudio.update { it.copy(speed = speed) }
        pageAudioEngine.setSpeed(speed)
        if (_pageAudio.value.isSpeaking && _pageAudio.value.text.isNotBlank()) {
            pageAudioEngine.speak(_pageAudio.value.text, speed)
        }
    }

    fun searchSelectedTextFromActiveWebView() {
        val tab = activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) {
            emitSnackbar("Select text on a webpage to search")
            return
        }
        webViewPool.getSelectedText(tab.id) { selected ->
            mainHandler.post {
                if (selected.isBlank()) emitSnackbar("No text selected")
                else searchWebFor(selected, inNewTab = true)
            }
        }
    }

    fun readSelectedTextFromActiveWebView() {
        val tab = activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) {
            emitSnackbar("Select text on a webpage to read aloud")
            return
        }
        webViewPool.getSelectedText(tab.id) { selected ->
            mainHandler.post {
                if (selected.isBlank()) emitSnackbar("No text selected")
                else readSelectedTextAloud(selected)
            }
        }
    }

    fun readSelectedTextAloud(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val tab = activeTab()
        val spd = _pageAudio.value.speed
        _pageAudio.value = PageAudioState(
            isVisible = true,
            isLoading = false,
            isSpeaking = true,
            title = "Selected Text",
            url = tab.url,
            text = clean,
            speed = spd
        )
        pageAudioEngine.speak(clean, spd)
    }

    fun downloadPageAudio() {
        val current = _pageAudio.value
        if (current.text.isBlank()) return
        _pageAudio.update { it.copy(isSavingAudio = true, statusNote = "Creating WAV audio…") }
        if (settings.value.downloadNotifications) {
            val id = BrowserWorkerPool.nextNotificationId()
            audioExportNotificationId = id
            BrowserWorkerPool.postDownloadProgressNotification(
                context = getApplication(),
                notificationId = id,
                title = "Saving audio: ${current.title.ifBlank { "Page Audio" }}",
                message = "Rendering WAV file…",
                indeterminate = true
            )
        }
        pageAudioEngine.synthesizeToDownloads(current.title.ifBlank { "mobcob_audio" }, current.text, current.speed)
    }

    fun closePageAudio() {
        pageAudioEngine.stop()
        _pageAudio.value = PageAudioState()
    }

    fun downloadArticleAudio(title: String, fullText: String) {
        if (fullText.isBlank()) return
        _pageAudio.update {
            it.copy(isVisible = true, isSavingAudio = true, title = title, text = fullText, statusNote = "Creating WAV audio…")
        }
        if (settings.value.downloadNotifications) {
            val id = BrowserWorkerPool.nextNotificationId()
            audioExportNotificationId = id
            BrowserWorkerPool.postDownloadProgressNotification(
                context = getApplication(),
                notificationId = id,
                title = "Saving audio: ${title.ifBlank { "Article Audio" }}",
                message = "Rendering WAV file…",
                indeterminate = true
            )
        }
        pageAudioEngine.synthesizeToDownloads(title, fullText, _pageAudio.value.speed)
    }

    // --- Custom Wallpaper / Video Import (Zero-Permission Photo Picker) ---
    fun importCustomWallpaper(uri: Uri, isVideo: Boolean, onImported: () -> Unit = {}) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val targetFile = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val mime = app.contentResolver.getType(uri).orEmpty().lowercase()
                    val ext = when {
                        mime.contains("webm") -> "webm"
                        mime.contains("mkv") || mime.contains("matroska") -> "mkv"
                        mime.contains("png") -> "png"
                        mime.contains("webp") -> "webp"
                        isVideo -> "mp4"
                        else -> "jpg"
                    }
                    val dest = File(app.filesDir, "wallpaper_custom_${System.currentTimeMillis()}.$ext")
                    val input = app.contentResolver.openInputStream(uri) ?: return@runCatching null
                    input.use { inp ->
                        dest.outputStream().use { out -> inp.copyTo(out) }
                    }
                    if (dest.exists() && dest.length() > 0L) {
                        // Delete old wallpapers only AFTER the new copy succeeds
                        app.filesDir.listFiles()
                            ?.filter { it.name.startsWith("wallpaper_custom_") && it.absolutePath != dest.absolutePath }
                            ?.forEach { it.delete() }
                        dest
                    } else {
                        dest.delete()
                        null
                    }
                }.getOrNull()
            }

            if (targetFile != null) {
                repository.updateSettings {
                    it.copy(
                        homepageWallpaper = if (isVideo) HomepageWallpaper.CUSTOM_VIDEO.id else HomepageWallpaper.CUSTOM_IMAGE.id,
                        customWallpaperPath = targetFile.absolutePath,
                        wallpaperCropScale = 1.0f,
                        wallpaperCropOffsetX = 0f,
                        wallpaperCropOffsetY = 0f,
                        wallpaperVideoAutoplay = true
                    )
                }
                emitSnackbar(if (isVideo) "Video wallpaper imported — drag to crop" else "Wallpaper updated — drag to crop")
                onImported()
            } else {
                emitSnackbar("Could not import selected media")
            }
        }
    }

    fun updateWallpaperFraming(scale: Float, offsetX: Float, offsetY: Float, dimAlpha: Float, autoplay: Boolean) {
        updateSettings {
            it.copy(
                wallpaperCropScale = scale,
                wallpaperCropOffsetX = offsetX,
                wallpaperCropOffsetY = offsetY,
                wallpaperDimAlpha = dimAlpha,
                wallpaperVideoAutoplay = autoplay
            )
        }
    }

    fun updateWallpaperGradient(
        startHex: Long,
        endHex: Long,
        angle: Float = settings.value.wallpaperGradientAngle,
        selectAsWallpaper: Boolean = false
    ) {
        updateSettings {
            it.copy(
                homepageWallpaper = if (selectAsWallpaper) HomepageWallpaper.CUSTOM_GRADIENT.id else it.homepageWallpaper,
                wallpaperGradientStartHex = startHex,
                wallpaperGradientEndHex = endHex,
                wallpaperGradientAngle = angle.coerceIn(0f, 360f)
            )
        }
    }

    // --- Built-in Developer Tools & Storage Inspection ---
    fun openDevTools() {
        _activeOverlay.value = ActiveOverlay.DevTools
        refreshDevTools()
    }

    fun refreshDevTools() {
        val tab = activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) {
            _domNodes.value = emptyList()
            _storageItems.value = emptyList()
            _perfSnapshot.value = PagePerfSnapshot(transferNote = "Open any webpage to inspect live DOM & timing")
            return
        }
        _isDevToolsLoading.value = true
        webViewPool.inspectDom(tab.id) { raw -> _domNodes.value = parseDomNodes(raw) }
        webViewPool.inspectStorage(tab.id) { raw -> _storageItems.value = parseStorageItems(raw) }
        webViewPool.inspectPerf(tab.id) { raw ->
            _perfSnapshot.value = parsePerfSnapshot(raw)
            _isDevToolsLoading.value = false
        }
    }

    fun clearConsoleLogs() {
        synchronized(consoleBuffer) { consoleBuffer.clear() }
        _consoleLogs.value = emptyList()
    }

    fun runDevToolsConsoleJs(expression: String) {
        val expr = expression.trim()
        if (expr.isEmpty()) return
        val tab = activeTab()
        _consoleLogs.update {
            (listOf(ConsoleLogEntry(level = "EVAL", message = "> $expr")) + it).take(150)
        }
        if (UrlHelper.isInternalUrl(tab.url)) {
            _consoleLogs.update {
                (listOf(ConsoleLogEntry(level = "WARN", message = "Open a webpage to execute JavaScript")) + it).take(150)
            }
            return
        }
        val onEval: (String) -> Unit = { result ->
            val lvl = if (result.startsWith("Error:")) "ERROR" else "INFO"
            _consoleLogs.update {
                (listOf(ConsoleLogEntry(level = lvl, message = result)) + it).take(150)
            }
        }
        webViewPool.evaluateJs(tab.id, expr, onEval)
    }

    fun highlightDomSelector(selector: String) {
        val tab = activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) return
        webViewPool.highlightDomSelector(tab.id, selector) { msg -> emitSnackbar(msg) }
    }

    fun upsertStorageEntry(scope: String, key: String, value: String) {
        val k = key.trim()
        if (k.isEmpty()) return
        val tab = activeTab()
        val onDone = {
            refreshDevTools()
            emitSnackbar("Saved $k in $scope")
        }
        webViewPool.setStorageKey(tab.id, scope, k, value, onDone)
    }

    fun deleteStorageEntry(scope: String, key: String) {
        val tab = activeTab()
        val onDone = {
            refreshDevTools()
            emitSnackbar("Removed $key")
        }
        webViewPool.deleteStorageKey(tab.id, scope, key, onDone)
    }

    fun toggleOledDarkMode() {
        val next = !settings.value.oledDarkMode
        updateSettings { it.copy(oledDarkMode = next) }
        emitSnackbar(if (next) "True OLED Dark Mode ON (#000000)" else "True OLED Dark Mode OFF")
    }

    fun toggleGrayscaleMode() {
        val next = !settings.value.grayscaleMode
        updateSettings { it.copy(grayscaleMode = next) }
        emitSnackbar(if (next) "Black & White mode ON" else "Black & White mode OFF")
    }

    fun controlActiveVideo(action: String, value: Float = 0f, onResult: (String) -> Unit = {}) {
        val tab = activeTab()
        webViewPool.controlVideo(tab.id, action, value, onResult)
    }

    // --- Chrome Quick Page Controls: Zoom, Mute Tab, Smooth Scroll ---
    fun adjustPageZoom(deltaPercent: Int) {
        val next = (settings.value.textZoomPercent + deltaPercent).coerceIn(75, 160)
        updateSettings { it.copy(textZoomPercent = next) }
        emitSnackbar("Page zoom: $next%")
    }

    fun resetPageZoom() {
        updateSettings { it.copy(textZoomPercent = 100) }
        emitSnackbar("Page zoom reset to 100%")
    }

    fun toggleActivePageMute() {
        val tab = activeTab()
        val nextMuted = !tab.isMuted
        updateTab(tab.id) { it.copy(isMuted = nextMuted) }
        val onDone = { emitSnackbar(if (nextMuted) "Page audio muted" else "Page audio unmuted") }
        webViewPool.setPageMuted(tab.id, nextMuted, onDone)
    }

    fun scrollPage(toBottom: Boolean) {
        webViewPool.scrollPage(activeTab().id, toBottom)
    }

    private fun unwrapJsonString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            if (raw.startsWith("\"") && raw.endsWith("\"")) org.json.JSONTokener(raw).nextValue().toString()
            else raw
        }.getOrDefault(raw)
    }

    private fun parseDomNodes(raw: String): List<DomNodeSnapshot> = runCatching {
        val arr = org.json.JSONArray(unwrapJsonString(raw))
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    DomNodeSnapshot(
                        tag = o.optString("tag"),
                        id = o.optString("id"),
                        className = o.optString("className"),
                        textPreview = o.optString("textPreview"),
                        selector = o.optString("selector"),
                        childCount = o.optInt("childCount")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun parseStorageItems(raw: String): List<StorageItem> = runCatching {
        val arr = org.json.JSONArray(unwrapJsonString(raw))
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    StorageItem(
                        key = o.optString("key"),
                        value = o.optString("value"),
                        scope = o.optString("scope", "LOCAL")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun parsePerfSnapshot(raw: String): PagePerfSnapshot = runCatching {
        val o = org.json.JSONObject(unwrapJsonString(raw))
        PagePerfSnapshot(
            ttfbMs = o.optLong("ttfbMs"),
            domReadyMs = o.optLong("domReadyMs"),
            loadMs = o.optLong("loadMs"),
            domNodes = o.optInt("domNodes"),
            scriptsCount = o.optInt("scriptsCount"),
            imagesCount = o.optInt("imagesCount"),
            stylesheetsCount = o.optInt("stylesheetsCount"),
            transferNote = o.optString("transferNote")
        )
    }.getOrDefault(PagePerfSnapshot())

    override fun onCleared() {
        super.onCleared()
        GeckoEngineInfo.setServiceWorkerOpenWindowHandler(null)
        cancelPendingJsDialog()
        mainHandler.removeCallbacksAndMessages(null)
        pageAudioEngine.release()
        webViewPool.clearAll()
    }
}
