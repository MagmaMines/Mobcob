package com.example.viewmodel

import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.view.View
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveOverlay
import com.example.data.ApiDiagnosticItem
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
import com.example.data.WebMediaState
import com.example.data.PageErrorKind
import com.example.data.PageErrorState
import com.example.data.PagePerfSnapshot
import com.example.data.PendingDownloadWarning
import com.example.data.PendingPermissionPrompt
import com.example.data.ReaderArticle
import com.example.data.SavedPasswordEntity
import com.example.data.SearchEngine
import com.example.data.SettingsStore
import com.example.data.SiteCertificateInfo
import com.example.data.SitePermissionEntity
import com.example.data.StorageItem
import com.example.data.TabAutoDelete
import com.example.data.ThemePalette
import com.example.data.WebInputFocusState
import com.example.data.WebJsDialogKind
import com.example.data.WebJsDialogState
import com.example.data.WebSelectOption
import com.example.data.WebSelectPickerState
import com.example.engine.BrowserWorkerPool
import com.example.engine.MobcobWebViewFactory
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

data class SnackbarEvent(
    val message: String,
    val actionLabel: String? = null,
    val durationMillis: Long = 4500L,
    val onAction: (() -> Unit)? = null
)

data class RuntimePermissionsRequest(
    val permissions: Array<String>,
    val onResult: (Boolean) -> Unit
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

    private val _fullscreenView = MutableStateFlow<View?>(null)
    val fullscreenView: StateFlow<View?> = _fullscreenView.asStateFlow()
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    private val _pendingPermissionPrompt = MutableStateFlow<PendingPermissionPrompt?>(null)
    val pendingPermissionPrompt: StateFlow<PendingPermissionPrompt?> = _pendingPermissionPrompt.asStateFlow()

    private val _runtimePermissionRequest = MutableStateFlow<RuntimePermissionsRequest?>(null)
    val runtimePermissionRequest: StateFlow<RuntimePermissionsRequest?> = _runtimePermissionRequest.asStateFlow()

    private var pendingFileChooserCallback: ValueCallback<Array<Uri>>? = null
    private val _fileChooserTrigger = MutableSharedFlow<Array<String>>(extraBufferCapacity = 1)
    val fileChooserTrigger: SharedFlow<Array<String>> = _fileChooserTrigger.asSharedFlow()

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

    private val _webMedia = MutableStateFlow(WebMediaState())
    val webMedia: StateFlow<WebMediaState> = _webMedia.asStateFlow()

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

    private val _dismissedRiskUrl = MutableStateFlow<String?>(null)
    val dismissedRiskUrl: StateFlow<String?> = _dismissedRiskUrl.asStateFlow()

    // Apple-style in-web UI states (JS dialogs, HTML <select> picker, Safari input accessory bar)
    private val _jsDialog = MutableStateFlow<WebJsDialogState?>(null)
    val jsDialog: StateFlow<WebJsDialogState?> = _jsDialog.asStateFlow()
    private var pendingJsResult: JsResult? = null
    private var pendingJsPromptResult: JsPromptResult? = null

    private val _selectPicker = MutableStateFlow<WebSelectPickerState?>(null)
    val selectPicker: StateFlow<WebSelectPickerState?> = _selectPicker.asStateFlow()

    private val _inputFocus = MutableStateFlow(WebInputFocusState())
    val inputFocus: StateFlow<WebInputFocusState> = _inputFocus.asStateFlow()

    private val undoneArchiveIds: MutableSet<Long> = java.util.Collections.synchronizedSet(mutableSetOf())
    private val bypassedLinkUrls = java.util.concurrent.ConcurrentHashMap<String, Long>()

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
    private val pendingBlockedCounts = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger>()
    private val blockedFlushScheduled = java.util.concurrent.atomic.AtomicBoolean(false)
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    val archivesDir: File
        get() = File(getApplication<Application>().filesDir, "archives").also { it.mkdirs() }

    val webCallbacks: MobcobWebViewFactory.WebCallbacks = object : MobcobWebViewFactory.WebCallbacks {
        override fun onPageStarted(tabId: String, url: String) {
            updateTab(tabId) {
                it.copy(
                    url = url,
                    isLoading = true,
                    progress = 10,
                    errorState = PageErrorState(),
                    isOfflineArchive = url.startsWith("file://") && url.endsWith(".mht")
                )
            }
        }

        override fun onPageFinished(
            tabId: String,
            url: String,
            title: String,
            canBack: Boolean,
            canForward: Boolean
        ) {
            val tab = _tabs.value.firstOrNull { it.id == tabId }
            val safeTitle = title.ifBlank { UrlHelper.displayHost(url) }
            updateTab(tabId) {
                it.copy(
                    url = url,
                    title = safeTitle,
                    isLoading = false,
                    progress = 100,
                    canGoBack = canBack,
                    canGoForward = canForward,
                    lastUpdated = System.currentTimeMillis()
                )
            }
            if (tab != null && !tab.isPrivate && tab.errorState.kind == PageErrorKind.NONE) {
                viewModelScope.launch {
                    repository.recordHistory(safeTitle, url, settings.value.encryptHistoryAtRest)
                }
            }
        }

        override fun onProgressChanged(tabId: String, progress: Int) {
            updateTab(tabId) { it.copy(progress = progress, isLoading = progress in 1..99) }
        }

        override fun onTitleChanged(tabId: String, title: String) {
            updateTab(tabId) { it.copy(title = title) }
        }

        override fun onNavStateChanged(tabId: String, canBack: Boolean, canForward: Boolean) {
            updateTab(tabId) { it.copy(canGoBack = canBack, canGoForward = canForward) }
        }

        override fun onPageError(tabId: String, error: PageErrorState) {
            updateTab(tabId) { it.copy(isLoading = false, errorState = error) }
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
                        val delta = pendingBlockedCounts.remove(key)?.get() ?: 0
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
                }, 350L)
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

        override fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback) {
            fullscreenCallback?.onCustomViewHidden()
            fullscreenCallback = callback
            _fullscreenView.value = view
        }

        override fun onHideCustomView() {
            hideFullscreenView()
        }

        override fun onFileChooser(callback: ValueCallback<Array<Uri>>, acceptTypes: Array<String>) {
            pendingFileChooserCallback?.onReceiveValue(null)
            pendingFileChooserCallback = callback
            _fileChooserTrigger.tryEmit(acceptTypes)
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

        override fun onGeolocationRequest(origin: String, callback: GeolocationPermissions.Callback) {
            handleGeolocationRequest(origin, callback)
        }

        override fun onMediaPermissionRequest(request: PermissionRequest) {
            handleMediaPermissionRequest(request)
        }

        override fun onRendererCrash(tabId: String) {
            webViewPool.remove(tabId)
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
            _consoleLogs.update { current ->
                (listOf(
                    ConsoleLogEntry(
                        level = level,
                        message = message.take(600),
                        source = source.substringAfterLast('/').take(48),
                        lineNumber = lineNumber
                    )
                ) + current).take(150)
            }
        }

        override fun getTabOverrides(tabId: String): Triple<Boolean?, Boolean?, Boolean?> {
            val tab = _tabs.value.firstOrNull { it.id == tabId }
            return Triple(tab?.siteJsAllowed, tab?.siteCookiesAllowed, tab?.siteAdBlockEnabled)
        }

        override fun isHttpOnceAllowed(url: String): Boolean {
            return url in httpOnceAllowlist
        }

        override fun consumeLinkPanelBypass(url: String): Boolean {
            val now = System.currentTimeMillis()
            val normalized = url.trim().trimEnd('/')
            bypassedLinkUrls.entries.removeIf { now - it.value > 3500L }
            val ts = bypassedLinkUrls.remove(url) ?: bypassedLinkUrls.remove(normalized)
            return ts != null && (now - ts <= 3500L)
        }

        override fun getWebAccentHex(): String = resolveWebAccentHex(settings.value)

        override fun onJsAlert(tabId: String, url: String, message: String, result: JsResult): Boolean {
            cancelPendingJsDialog()
            pendingJsResult = result
            _jsDialog.value = WebJsDialogState(
                tabId = tabId,
                kind = WebJsDialogKind.ALERT,
                originHost = UrlHelper.displayHost(url),
                message = message
            )
            return true
        }

        override fun onJsConfirm(tabId: String, url: String, message: String, result: JsResult): Boolean {
            cancelPendingJsDialog()
            pendingJsResult = result
            _jsDialog.value = WebJsDialogState(
                tabId = tabId,
                kind = WebJsDialogKind.CONFIRM,
                originHost = UrlHelper.displayHost(url),
                message = message
            )
            return true
        }

        override fun onJsPrompt(
            tabId: String,
            url: String,
            message: String,
            defaultValue: String,
            result: JsPromptResult
        ): Boolean {
            cancelPendingJsDialog()
            pendingJsPromptResult = result
            _jsDialog.value = WebJsDialogState(
                tabId = tabId,
                kind = WebJsDialogKind.PROMPT,
                originHost = UrlHelper.displayHost(url),
                message = message,
                defaultValue = defaultValue
            )
            return true
        }

        override fun onJsBeforeUnload(tabId: String, url: String, message: String, result: JsResult): Boolean {
            cancelPendingJsDialog()
            pendingJsResult = result
            _jsDialog.value = WebJsDialogState(
                tabId = tabId,
                kind = WebJsDialogKind.BEFORE_UNLOAD,
                originHost = UrlHelper.displayHost(url),
                message = message.ifBlank { "Changes you made may not be saved." }
            )
            return true
        }

        override fun onSelectPickerRequested(tabId: String, json: String) {
            if (tabId != _activeTabId.value) return
            val parsed = parseSelectPickerJson(tabId, json) ?: return
            _selectPicker.value = parsed
        }

        override fun onInputFocusChanged(tabId: String, json: String) {
            if (tabId != _activeTabId.value) return
            runCatching {
                val obj = org.json.JSONObject(json)
                val focused = obj.optBoolean("focused", false)
                _inputFocus.value = if (focused) {
                    WebInputFocusState(
                        isFocused = true,
                        tabId = tabId,
                        inputType = obj.optString("inputType", "text"),
                        fieldLabel = obj.optString("fieldLabel", ""),
                        hasPrev = obj.optBoolean("hasPrev", false),
                        hasNext = obj.optBoolean("hasNext", false)
                    )
                } else {
                    WebInputFocusState()
                }
            }.onFailure {
                _inputFocus.value = WebInputFocusState()
            }
        }
    }

    init {
        refreshNetworkStatus()
        BrowserWorkerPool.ensureNotificationChannel(application)
        viewModelScope.launch {
            settings.collect { cfg ->
                webViewPool.applySettingsAll(cfg, _tabs.value, _activeTabId.value, resolveWebAccentHex(cfg))
                pruneExpiredTabs(cfg.tabAutoDeleteId)
            }
        }
    }

    private fun resolveWebAccentHex(cfg: BrowserSettings): String {
        val hexLong = if (cfg.customAccentHex != 0L) {
            cfg.customAccentHex
        } else {
            val palette = ThemePalette.entries.firstOrNull { it.id == cfg.themePalette } ?: ThemePalette.ALPINE
            if (palette == ThemePalette.OBSIDIAN) palette.accentHex else palette.previewHex
        }
        return String.format(java.util.Locale.US, "#%06X", (hexLong and 0xFFFFFFL))
    }

    fun confirmJsDialog(promptValue: String?) {
        val promptRes = pendingJsPromptResult
        val stdRes = pendingJsResult
        pendingJsPromptResult = null
        pendingJsResult = null
        _jsDialog.value = null
        if (promptRes != null) {
            runCatching { promptRes.confirm(promptValue.orEmpty()) }
        } else if (stdRes != null) {
            runCatching { stdRes.confirm() }
        }
    }

    fun cancelPendingJsDialog() {
        val promptRes = pendingJsPromptResult
        val stdRes = pendingJsResult
        pendingJsPromptResult = null
        pendingJsResult = null
        _jsDialog.value = null
        if (promptRes != null) runCatching { promptRes.cancel() }
        if (stdRes != null) runCatching { stdRes.cancel() }
    }

    fun selectWebOption(index: Int) {
        val picker = _selectPicker.value ?: return
        _selectPicker.value = null
        webViewPool.selectOption(picker.tabId, picker.token, index)
    }

    fun dismissSelectPicker() {
        val picker = _selectPicker.value ?: return
        _selectPicker.value = null
        webViewPool.clearSelectToken(picker.tabId, picker.token)
    }

    fun performWebInputAction(action: String, text: String = "") {
        val tabId = _inputFocus.value.tabId.ifBlank { _activeTabId.value }
        webViewPool.performInputAction(tabId, action, text)
        if (action == "done") {
            _inputFocus.value = WebInputFocusState()
        }
    }

    private fun clearTransientWebUi(tabId: String? = null) {
        if (tabId == null || _jsDialog.value?.tabId == tabId) {
            cancelPendingJsDialog()
        }
        if (tabId == null || _selectPicker.value?.tabId == tabId) {
            dismissSelectPicker()
        }
        if (tabId == null || _inputFocus.value.tabId == tabId) {
            _inputFocus.value = WebInputFocusState()
        }
    }

    private fun parseSelectPickerJson(tabId: String, json: String): WebSelectPickerState? = runCatching {
        val obj = org.json.JSONObject(json)
        val token = obj.optString("token")
        val arr = obj.optJSONArray("options") ?: return@runCatching null
        if (token.isBlank() || arr.length() == 0) return@runCatching null
        val options = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    WebSelectOption(
                        index = o.optInt("index", i),
                        label = o.optString("label"),
                        group = o.optString("group"),
                        selected = o.optBoolean("selected", false),
                        disabled = o.optBoolean("disabled", false)
                    )
                )
            }
        }
        WebSelectPickerState(
            token = token,
            tabId = tabId,
            title = obj.optString("title", "Choose option"),
            host = obj.optString("host", ""),
            options = options
        )
    }.getOrNull()

    fun refreshNetworkStatus() {
        _isOnline.value = MobcobWebViewFactory.isNetworkOnline(getApplication())
    }

    fun activeTab(): BrowserTab {
        val id = _activeTabId.value
        return _tabs.value.firstOrNull { it.id == id } ?: _tabs.value.first()
    }

    fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _tabs.update { list -> list.map { if (it.id == tabId) transform(it) else it } }
    }

    fun setOverlay(overlay: ActiveOverlay) {
        if (overlay == ActiveOverlay.Tabs) captureActiveTabThumbnail()
        if (overlay == ActiveOverlay.Diagnostics) runWebApiDiagnostics()
        _activeOverlay.value = overlay
    }

    fun closeOverlay() {
        _activeOverlay.value = ActiveOverlay.None
    }

    fun dismissContextPanel() {
        _contextTarget.value = null
    }

    fun toggleLinkClickPanel() {
        val next = !settings.value.linkClickPanelEnabled
        updateSettings { it.copy(linkClickPanelEnabled = next) }
        emitSnackbar(
            if (next) "Link & button panel ON"
            else "Direct tap mode ON (long-press for panel)"
        )
    }

    fun openUrlBypassingPanel(url: String) {
        val now = System.currentTimeMillis()
        bypassedLinkUrls[url] = now
        bypassedLinkUrls[url.trim().trimEnd('/')] = now
        navigateToUrl(url)
    }

    fun activateButtonTarget(target: com.example.data.ContextPanelTarget) {
        val tab = activeTab()
        if (target.cssSelector.isNotBlank()) {
            webViewPool.clickElementBySelector(tab.id, target.cssSelector) { ok ->
                if (!ok && target.url.isNotBlank() && target.url != tab.url) {
                    openUrlBypassingPanel(target.url)
                }
            }
        } else if (target.url.isNotBlank() && target.url != tab.url) {
            openUrlBypassingPanel(target.url)
        } else {
            emitSnackbar("Could not trigger button — try turning off Ask on tap")
        }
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
        else openUrlBypassingPanel(target)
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
        createNewTab(url = "https://translate.google.com/translate?sl=auto&tl=en&u=$encoded", isPrivate = activeTab().isPrivate, switchTo = true)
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
                captureActiveTabThumbnail()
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
                isOfflineArchive = url.startsWith("file://") && url.endsWith(".mht")
            )
        }
        _activeOverlay.value = ActiveOverlay.None
        webViewPool.get(targetTabId)?.loadUrl(url)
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
        captureActiveTabThumbnail()
        updateTab(tabId) { it.copy(lastUpdated = System.currentTimeMillis()) }
        _activeTabId.value = tabId
        _isFindActive.value = false
        _activeOverlay.value = ActiveOverlay.None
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
        toDrop.forEach { webViewPool.remove(it.id) }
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

    fun goBack() {
        val tab = activeTab()
        val view = webViewPool.get(tab.id)
        if (view != null && view.canGoBack()) {
            updateTab(tab.id) { it.copy(errorState = PageErrorState()) }
            view.goBack()
        } else if (tab.url != MOBCOB_HOME_URL) {
            navigateToUrl(MOBCOB_HOME_URL, tab.id)
        }
    }

    fun goForward() {
        val view = webViewPool.get(activeTab().id)
        if (view != null && view.canGoForward()) {
            updateTab(activeTab().id) { it.copy(errorState = PageErrorState()) }
            view.goForward()
        }
    }

    fun reloadOrStop() {
        val tab = activeTab()
        if (tab.url == MOBCOB_HOME_URL) return
        val view = webViewPool.get(tab.id)
        if (view == null) {
            // Recreate after renderer crash recovery
            updateTab(tab.id) { it.copy(errorState = PageErrorState(), isLoading = true) }
            return
        }
        if (tab.isLoading) {
            view.stopLoading()
            updateTab(tab.id) { it.copy(isLoading = false) }
        } else {
            refreshNetworkStatus()
            updateTab(tab.id) { it.copy(errorState = PageErrorState()) }
            view.reload()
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
        webViewPool.get(tab.id)?.let { wv ->
            MobcobWebViewFactory.applySettings(
                wv, settings.value, tab.isPrivate, tab.isDesktopMode,
                siteJsAllowed = enabled, siteCookiesAllowed = tab.siteCookiesAllowed
            )
            wv.reload()
        }
        emitSnackbar(if (enabled) "JavaScript allowed for this tab" else "JavaScript blocked for this tab")
    }

    fun toggleTabSiteCookies(enabled: Boolean) {
        val tab = activeTab()
        updateTab(tab.id) { it.copy(siteCookiesAllowed = enabled) }
        webViewPool.get(tab.id)?.let { wv ->
            MobcobWebViewFactory.applySettings(
                wv, settings.value, tab.isPrivate, tab.isDesktopMode,
                siteJsAllowed = tab.siteJsAllowed, siteCookiesAllowed = enabled
            )
            wv.reload()
        }
        emitSnackbar(if (enabled) "Cookies enabled for this tab" else "Cookies blocked for this tab")
    }

    fun toggleTabSiteAdBlock(enabled: Boolean) {
        val tab = activeTab()
        updateTab(tab.id) { it.copy(siteAdBlockEnabled = enabled) }
        webViewPool.get(tab.id)?.reload()
        emitSnackbar(if (enabled) "Ad & tracker blocker enabled" else "Ad blocker paused for this tab")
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
        webViewPool.get(tab.id)?.let { view ->
            MobcobWebViewFactory.applySettings(
                view, settings.value, tab.isPrivate, next,
                siteJsAllowed = tab.siteJsAllowed, siteCookiesAllowed = tab.siteCookiesAllowed
            )
            view.reload()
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
        if (bookmark.isLocked) {
            emitSnackbar("Unlock \"${bookmark.title}\" first to delete")
            return
        }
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
        val cm = android.webkit.CookieManager.getInstance()
        cm.removeAllCookies {
            cm.flush()
            if (showToast) emitSnackbar("All cookies cleared")
        }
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
        _dismissedRiskUrl.value = url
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
        if (settings.value.downloadNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            _runtimePermissionRequest.value = RuntimePermissionsRequest(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS)
            ) {
                executeDownload(url, contentDisposition, mimeType, contentLength)
            }
        } else {
            executeDownload(url, contentDisposition, mimeType, contentLength)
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
        val view = webViewPool.get(activeTab().id) ?: return
        view.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            _findMatchIndex.value = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0
            _findMatchTotal.value = numberOfMatches
        }
        if (query.isBlank()) {
            view.clearMatches()
            _findMatchIndex.value = 0
            _findMatchTotal.value = 0
        } else {
            view.findAllAsync(query)
        }
    }

    fun findNext(forward: Boolean) = webViewPool.findNext(activeTab().id, forward)

    // --- Fullscreen ---
    fun hideFullscreenView() {
        val cb = fullscreenCallback
        fullscreenCallback = null
        _fullscreenView.value = null
        runCatching { cb?.onCustomViewHidden() }
    }

    fun onFileChooserResult(uris: Array<Uri>?) {
        pendingFileChooserCallback?.onReceiveValue(uris)
        pendingFileChooserCallback = null
    }

    // --- Permissions ---
    private fun handleGeolocationRequest(origin: String, callback: GeolocationPermissions.Callback) {
        val host = UrlHelper.extractHost(origin).ifBlank { origin }
        viewModelScope.launch {
            val saved = repository.getSitePermission(host, "LOCATION")
            if (saved != null) {
                if (saved.granted) {
                    _runtimePermissionRequest.value = RuntimePermissionsRequest(
                        arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    ) { osGranted -> callback.invoke(origin, osGranted, false) }
                } else callback.invoke(origin, false, false)
                return@launch
            }
            _pendingPermissionPrompt.value = PendingPermissionPrompt(host, "LOCATION", "access your approximate location") { allow, remember ->
                _pendingPermissionPrompt.value = null
                if (remember) viewModelScope.launch { repository.setSitePermission(host, "LOCATION", allow) }
                if (allow) {
                    _runtimePermissionRequest.value = RuntimePermissionsRequest(
                        arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.ACCESS_FINE_LOCATION)
                    ) { osGranted -> callback.invoke(origin, osGranted, remember && osGranted) }
                } else callback.invoke(origin, false, false)
            }
        }
    }

    private fun handleMediaPermissionRequest(request: PermissionRequest) {
        val host = request.origin?.host?.lowercase() ?: "this site"
        val wantsVideo = request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
        val wantsAudio = request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
        val osPerms = buildList {
            if (wantsVideo) add(android.Manifest.permission.CAMERA)
            if (wantsAudio) add(android.Manifest.permission.RECORD_AUDIO)
        }.toTypedArray()

        val label = when {
            wantsVideo && wantsAudio -> "use your camera and microphone"
            wantsVideo -> "use your camera"
            wantsAudio -> "use your microphone"
            else -> "access protected media resources"
        }
        val typeKey = when {
            wantsVideo && wantsAudio -> "CAMERA_MIC"
            wantsVideo -> "CAMERA"
            else -> "MICROPHONE"
        }

        viewModelScope.launch {
            if (osPerms.isEmpty()) {
                request.grant(request.resources)
                return@launch
            }
            val saved = repository.getSitePermission(host, typeKey)
            if (saved != null) {
                if (saved.granted) {
                    _runtimePermissionRequest.value = RuntimePermissionsRequest(osPerms) { osGranted ->
                        if (osGranted) request.grant(request.resources) else request.deny()
                    }
                } else request.deny()
                return@launch
            }
            _pendingPermissionPrompt.value = PendingPermissionPrompt(host, typeKey, label) { allow, remember ->
                _pendingPermissionPrompt.value = null
                if (remember) viewModelScope.launch { repository.setSitePermission(host, typeKey, allow) }
                if (allow) {
                    _runtimePermissionRequest.value = RuntimePermissionsRequest(osPerms) { osGranted ->
                        if (osGranted) request.grant(request.resources) else request.deny()
                    }
                } else request.deny()
            }
        }
    }

    fun consumeRuntimePermissionResult(granted: Boolean) {
        val pending = _runtimePermissionRequest.value
        _runtimePermissionRequest.value = null
        pending?.onResult(granted)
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
        if (cookies) webViewPool.clearCookies()
        if (cache) webViewPool.clearCacheAndFormData()
        if (webStorage) webViewPool.clearWebStorage()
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
        webViewPool.runDiagnostics(liveTabId, getApplication()) { json ->
            val report = MobcobWebViewFactory.parseDiagnosticsReport(json)
            _diagnosticsReport.value = report
            _diagnostics.value = report.apiItems
            _isRunningDiagnostics.value = false
        }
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
        webViewPool.extractPageSpeechText(tab.id) { title, url, text ->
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

    fun readSelectedTextFromActiveWebView() {
        val tab = activeTab()
        val wv = webViewPool.get(tab.id)
        if (wv == null || UrlHelper.isInternalUrl(tab.url)) {
            emitSnackbar("Select text on a webpage to read aloud")
            return
        }
        wv.evaluateJavascript("(function(){var s=window.getSelection();return s?s.toString():'';})()") { raw ->
            val selected = runCatching {
                org.json.JSONTokener(raw ?: "\"\"").nextValue() as? String
            }.getOrNull().orEmpty().trim()
            mainHandler.post {
                if (selected.isBlank()) {
                    emitSnackbar("No text selected")
                } else {
                    readSelectedTextAloud(selected)
                }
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
            val ext = if (isVideo) "mp4" else "jpg"
            val targetFile = File(app.filesDir, "wallpaper_custom_${System.currentTimeMillis()}.$ext")
            val copied = runCatching {
                // Clean up older custom wallpaper files to save storage
                app.filesDir.listFiles()?.filter { it.name.startsWith("wallpaper_custom_") }?.forEach { it.delete() }
                app.contentResolver.openInputStream(uri)?.use { inp ->
                    targetFile.outputStream().use { out -> inp.copyTo(out) }
                }
                targetFile.exists() && targetFile.length() > 0L
            }.getOrDefault(false)

            if (copied) {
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
        webViewPool.inspectDom(tab.id) { raw ->
            _domNodes.value = parseDomNodes(raw)
        }
        webViewPool.inspectStorage(tab.id) { raw ->
            _storageItems.value = parseStorageItems(raw)
        }
        webViewPool.inspectPerf(tab.id) { raw ->
            _perfSnapshot.value = parsePerfSnapshot(raw)
            _isDevToolsLoading.value = false
        }
    }

    fun clearConsoleLogs() {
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
        webViewPool.evaluateJs(tab.id, expr) { result ->
            val lvl = if (result.startsWith("Error:")) "ERROR" else "INFO"
            _consoleLogs.update {
                (listOf(ConsoleLogEntry(level = lvl, message = result)) + it).take(150)
            }
        }
    }

    fun highlightDomSelector(selector: String) {
        val tab = activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) return
        webViewPool.highlightDomSelector(tab.id, selector) { msg ->
            emitSnackbar(msg)
        }
    }

    fun upsertStorageEntry(scope: String, key: String, value: String) {
        val k = key.trim()
        if (k.isEmpty()) return
        val tab = activeTab()
        webViewPool.setStorageKey(tab.id, scope, k, value) {
            refreshDevTools()
            emitSnackbar("Saved $k in $scope")
        }
    }

    fun deleteStorageEntry(scope: String, key: String) {
        val tab = activeTab()
        webViewPool.deleteStorageKey(tab.id, scope, key) {
            refreshDevTools()
            emitSnackbar("Removed $key")
        }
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

    // --- Chrome Live Web Music / Media Mini-Player (Active Tab Only) ---
    fun refreshWebMedia() {
        val tab = activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) {
            if (_webMedia.value.hasMedia) _webMedia.value = WebMediaState()
            return
        }
        webViewPool.detectActiveMedia(tab.id) { raw ->
            val obj = runCatching { org.json.JSONObject(unwrapJsonString(raw)) }.getOrNull()
            val hasMedia = obj?.optBoolean("hasMedia", false) == true
            if (!hasMedia) {
                if (_webMedia.value.hasMedia) _webMedia.value = WebMediaState()
            } else {
                val prev = _webMedia.value
                val playing = obj.optBoolean("isPlaying", false)
                _webMedia.value = WebMediaState(
                    hasMedia = true,
                    // Auto-reveal if user starts playing media after dismissing
                    isDismissed = if (playing && !prev.isPlaying) false else prev.isDismissed,
                    isPlaying = playing,
                    isMuted = obj.optBoolean("isMuted", tab.isMuted),
                    isVideo = obj.optBoolean("isVideo", false),
                    title = obj.optString("title").ifBlank { tab.title },
                    artist = obj.optString("artist"),
                    currentTimeSec = obj.optDouble("currentTimeSec", 0.0).toFloat(),
                    durationSec = obj.optDouble("durationSec", 0.0).toFloat(),
                    playbackRate = obj.optDouble("playbackRate", 1.0).toFloat().coerceIn(0.5f, 2.5f)
                )
            }
        }
    }

    fun toggleWebMediaPlay() {
        val tab = activeTab()
        webViewPool.controlMedia(tab.id, "togglePlay") { refreshWebMedia() }
    }

    fun seekWebMediaBy(deltaSec: Float) {
        val tab = activeTab()
        webViewPool.controlMedia(tab.id, "seekBy", deltaSec) { refreshWebMedia() }
    }

    fun toggleWebMediaMute() {
        toggleActivePageMute()
    }

    fun cycleWebMediaSpeed() {
        val tab = activeTab()
        val cur = _webMedia.value.playbackRate
        val next = when {
            cur < 1.15f -> 1.25f
            cur < 1.40f -> 1.5f
            cur < 1.85f -> 2.0f
            else -> 1.0f
        }
        webViewPool.controlMedia(tab.id, "setRate", next) { refreshWebMedia() }
    }

    fun dismissWebMedia() {
        _webMedia.update { it.copy(isDismissed = true) }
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
        webViewPool.setPageMuted(tab.id, nextMuted) {
            _webMedia.update { it.copy(isMuted = nextMuted) }
            emitSnackbar(if (nextMuted) "Page audio muted" else "Page audio unmuted")
        }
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
        cancelPendingJsDialog()
        mainHandler.removeCallbacksAndMessages(null)
        pageAudioEngine.release()
        webViewPool.clearAll()
    }
}
