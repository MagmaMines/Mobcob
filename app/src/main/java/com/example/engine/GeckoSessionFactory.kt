package com.example.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.data.BrowserSettings
import com.example.data.ChoicePromptOption
import com.example.data.ContextPanelTarget
import com.example.data.ContextTargetKind
import com.example.data.JsPolicy
import com.example.data.PageErrorKind
import com.example.data.PageErrorState
import com.example.data.SiteCertificateInfo
import android.app.Activity
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.BasicSelectionActionDelegate
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.MediaSession
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import java.io.InputStream
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Factory and delegate binder for official Mozilla GeckoView [GeckoSession] tabs.
 * Maps Gecko's native Navigation, Content, Progress, Prompt, Permission, Scroll,
 * Media, ContentBlocking, Selection, Print, and WebExtension bridge events directly
 * into Mobcob Browser's reactive ViewModel callbacks.
 */
object GeckoSessionFactory {

    private const val TAG = "MobcobGeckoSession"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val currentPageUrlByTab = ConcurrentHashMap<String, String>()

    fun setTabPageUrl(tabId: String, url: String) {
        if (tabId.isNotBlank() && url.isNotBlank()) {
            currentPageUrlByTab[tabId] = url
        }
    }

    fun clearTabPageUrl(tabId: String) {
        currentPageUrlByTab.remove(tabId)
    }

    fun clearAllTabPageUrls() {
        currentPageUrlByTab.clear()
    }

    fun isNetworkOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    data class FileChooserRequest(
        val acceptTypes: Array<String>,
        val allowMultiple: Boolean,
        val captureEnabled: Boolean
    )

    interface JsDialogHandle {
        fun confirm(value: String? = null)
        fun cancel()
    }

    interface HttpAuthHandle {
        fun proceed(username: String, password: String)
        fun cancel()
    }

    interface PermissionHandle {
        fun grant(granted: Boolean, remember: Boolean = false)
        fun deny()
    }

    interface MediaPermissionHandle {
        fun grant(video: Boolean, audio: Boolean)
        fun reject()
    }

    interface ChoiceDialogHandle {
        fun confirm(selectedIds: List<String>)
        fun cancel()
    }

    interface ValueDialogHandle {
        fun confirm(value: String)
        fun cancel()
    }

    interface WebCallbacks {
        fun onPageStarted(tabId: String, url: String)
        fun onPageCommitVisible(tabId: String, url: String) {}
        fun onPageFinished(tabId: String, url: String, title: String, canBack: Boolean, canForward: Boolean)
        fun onProgressChanged(tabId: String, progress: Int)
        fun onTitleChanged(tabId: String, title: String)
        fun onNavStateChanged(tabId: String, canBack: Boolean, canForward: Boolean)
        fun onPageError(tabId: String, error: PageErrorState)
        fun onTrackerBlocked(tabId: String)
        fun onOpenNewTab(url: String, isPrivate: Boolean)
        fun onPopupBlocked(tabId: String)
        fun onContextLongPress(target: ContextPanelTarget)
        fun onFullscreenChanged(tabId: String, fullscreen: Boolean)
        fun onFileChooser(request: FileChooserRequest, onResult: (Array<Uri>?) -> Unit)
        fun onDownload(url: String, userAgent: String, contentDisposition: String, mimeType: String, contentLength: Long)
        fun onBlobDownloadData(dataUrl: String, fileName: String, mimeType: String)
        fun onGeolocationRequest(origin: String, handle: PermissionHandle)
        fun onContentPermissionRequest(origin: String, permissionType: String, handle: PermissionHandle)
        fun onMediaPermissionRequest(origin: String, wantsVideo: Boolean, wantsAudio: Boolean, handle: MediaPermissionHandle)
        fun onAndroidPermissionsRequest(permissions: Array<String>, onResult: (Boolean) -> Unit)
        fun onRendererCrash(tabId: String)
        fun onConsoleMessage(tabId: String, level: String, message: String, source: String, lineNumber: Int)
        fun onScrollPositionChanged(tabId: String, isAtTop: Boolean) {}
        fun isTabSandboxed(tabId: String): Boolean = false
        fun getTabContainerId(tabId: String): String = com.example.data.TabContainer.PERSONAL.id
        fun onSandboxAction(tabId: String, url: String, action: String) {}
        fun onPopupRequest(tabId: String, url: String, onDecision: (allow: Boolean, inSandbox: Boolean) -> Unit) {
            onDecision(false, false)
        }
        fun getTabOverrides(tabId: String): Triple<Boolean?, Boolean?, Boolean?> = Triple(null, null, null)
        fun isHttpOnceAllowed(url: String): Boolean = false
        fun onJsAlert(tabId: String, url: String, message: String, handle: JsDialogHandle)
        fun onJsConfirm(tabId: String, url: String, message: String, handle: JsDialogHandle)
        fun onJsPrompt(tabId: String, url: String, message: String, defaultValue: String, handle: JsDialogHandle)
        fun onJsBeforeUnload(tabId: String, url: String, message: String, handle: JsDialogHandle)
        fun onChoicePrompt(tabId: String, title: String, options: List<ChoicePromptOption>, isMultiple: Boolean, handle: ChoiceDialogHandle)
        fun onDateTimePrompt(tabId: String, title: String, type: String, defaultValue: String, min: String, max: String, handle: ValueDialogHandle)
        fun onColorPrompt(tabId: String, title: String, defaultHex: String, handle: ValueDialogHandle)
        fun onHttpAuthRequest(tabId: String, host: String, realm: String, passwordOnly: Boolean, handle: HttpAuthHandle)
        fun onCloseWindow(tabId: String)
        fun onPrintPdfStream(tabId: String, stream: InputStream)
        fun onSelectionSearch(text: String) {}
        fun onSelectionReadAloud(text: String) {}
        fun isBatterySaverActive(): Boolean = false
        fun consumeCacheBypass(tabId: String): Boolean = false
    }

    class GeckoTabEntry(
        val tabId: String,
        val isPrivate: Boolean,
        val isSandboxed: Boolean,
        val containerId: String,
        val session: GeckoSession
    ) {
        @Volatile var currentUrl: String = ""
        @Volatile var currentTitle: String = ""
        @Volatile var canGoBack: Boolean = false
        @Volatile var canGoForward: Boolean = false
        @Volatile var lastSecurity: GeckoSession.ProgressDelegate.SecurityInformation? = null
        @Volatile var activeMediaSession: MediaSession? = null
        @Volatile var bridgePort: WebExtension.Port? = null
        @Volatile var lastSelectionText: String = ""
        val evalSeq = AtomicInteger(1)
        val pendingEvals = ConcurrentHashMap<Int, (String) -> Unit>()
        val pendingBridgeMessages = java.util.Collections.synchronizedList(mutableListOf<JSONObject>())
        @Volatile var lastRequestedUrl: String = ""
        @Volatile var isDestroyed: Boolean = false
        @Volatile var attachedViewRef: java.lang.ref.WeakReference<org.mozilla.geckoview.GeckoView>? = null
    }

    fun attachSessionSafely(
        geckoView: org.mozilla.geckoview.GeckoView,
        entry: GeckoTabEntry
    ) {
        if (entry.isDestroyed) return
        val prevView = entry.attachedViewRef?.get()
        if (prevView != null && prevView !== geckoView) {
            runCatching {
                if (prevView.session === entry.session) {
                    prevView.releaseSession()
                }
            }
        }
        if (geckoView.session !== entry.session) {
            runCatching { geckoView.releaseSession() }
            runCatching {
                if (!entry.session.isOpen) {
                    GeckoEngineInfo.getRuntimeOrNull()?.let { rt -> entry.session.open(rt) }
                }
                geckoView.setSession(entry.session)
            }.onFailure { err ->
                Log.w(TAG, "Safe setSession skipped: ${err.message}")
            }
        }
        entry.attachedViewRef = java.lang.ref.WeakReference(geckoView)
        val act = findActivity(geckoView.context)
        if (act != null) {
            attachSelectionDelegate(entry, act)
        }
    }

    private fun findActivity(context: Context): Activity? {
        var ctx = context
        while (ctx is android.content.ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    fun attachSelectionDelegate(entry: GeckoTabEntry, activity: Activity) {
        if (entry.isDestroyed) return
        val current = entry.session.selectionActionDelegate
        if (current is MobcobSelectionActionDelegate && current.hostActivityRef.get() === activity) {
            return
        }
        entry.session.selectionActionDelegate = MobcobSelectionActionDelegate(activity, entry)
    }

    private class MobcobSelectionActionDelegate(
        activity: Activity,
        private val entry: GeckoTabEntry
    ) : BasicSelectionActionDelegate(activity, false) {
        val hostActivityRef = java.lang.ref.WeakReference(activity)

        override fun onShowActionRequest(
            session: GeckoSession,
            selection: GeckoSession.SelectionActionDelegate.Selection
        ) {
            entry.lastSelectionText = selection.text.orEmpty()
            super.onShowActionRequest(session, selection)
        }

        override fun onHideAction(session: GeckoSession, reason: Int) {
            if (reason == GeckoSession.SelectionActionDelegate.HIDE_REASON_NO_SELECTION) {
                entry.lastSelectionText = ""
            }
            super.onHideAction(session, reason)
        }
    }

    fun sendDesktopInput(entry: GeckoTabEntry, payload: JSONObject): Boolean {
        if (entry.isDestroyed) return false
        val port = entry.bridgePort ?: return false
        return runCatching {
            port.postMessage(payload)
            true
        }.getOrDefault(false)
    }

    private fun resolveEffectiveJs(
        settings: BrowserSettings,
        overrides: Triple<Boolean?, Boolean?, Boolean?>
    ): Boolean {
        val tabOverride = overrides.first
        if (tabOverride != null) return tabOverride
        return when (settings.jsPolicy) {
            JsPolicy.ALLOW_ALL.id -> settings.javaScriptEnabled
            JsPolicy.BLOCK_ALL.id -> false
            JsPolicy.ON_REQUEST.id -> false
            else -> settings.javaScriptEnabled
        }
    }

    fun applySessionSettings(
        entry: GeckoTabEntry,
        settings: BrowserSettings,
        isDesktop: Boolean,
        siteJsAllowed: Boolean?,
        siteCookiesAllowed: Boolean?,
        isBatterySaverActive: Boolean
    ) {
        if (entry.isDestroyed) return
        val effectiveJs = siteJsAllowed ?: when (settings.jsPolicy) {
            JsPolicy.BLOCK_ALL.id, JsPolicy.ON_REQUEST.id -> false
            else -> settings.javaScriptEnabled
        }
        val s = entry.session.settings
        runCatching {
            s.setAllowJavascript(effectiveJs)
            s.setUseTrackingProtection(settings.trackerShield || settings.adBlockerEnabled || entry.isSandboxed)
            s.setUserAgentMode(
                if (isDesktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            s.setViewportMode(
                if (isDesktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
            )
            s.setSuspendMediaWhenInactive(isBatterySaverActive || settings.resourceGuardEnabled)
        }
        sendShieldConfig(
            entry = entry,
            settings = settings,
            blockCookies = siteCookiesAllowed == false || !settings.acceptCookies
        )
    }

    fun sendShieldConfig(
        entry: GeckoTabEntry,
        settings: BrowserSettings,
        blockCookies: Boolean
    ) {
        val msg = JSONObject().apply {
            put("type", "shield")
            put("isSandboxed", entry.isSandboxed)
            put("blockCookies", blockCookies)
            put("farblingEnabled", settings.farblingEnabled)
            put("seed", PrivacyShieldEngine.sessionFarblingSeed())
            put("blockHardwareApis", settings.blockHardwareApis)
            put("blockWifiConnectionApi", settings.blockWifiConnectionApi)
            put("webrtcPrivacyMode", settings.webrtcPrivacyMode)
            put("letterboxingEnabled", settings.letterboxingEnabled)
        }
        val port = entry.bridgePort
        if (port != null) {
            runCatching { port.postMessage(msg) }
        }
    }

    fun evalViaBridge(entry: GeckoTabEntry, code: String, onResult: (String) -> Unit) {
        if (entry.isDestroyed) {
            onResult("")
            return
        }
        val id = entry.evalSeq.getAndIncrement()
        entry.pendingEvals[id] = onResult
        val payload = JSONObject().apply {
            put("type", "eval")
            put("id", id)
            put("code", code)
        }
        val port = entry.bridgePort
        if (port != null) {
            val posted = runCatching {
                port.postMessage(payload)
                true
            }.getOrDefault(false)
            if (!posted) {
                entry.pendingEvals.remove(id)?.invoke("")
                return
            }
        } else {
            entry.pendingBridgeMessages.add(payload)
        }
        // Safety timeout so UI never hangs if a page closes/blocks content scripts.
        mainHandler.postDelayed({
            entry.pendingEvals.remove(id)?.invoke("")
        }, 4_500L)
    }

    fun fetchBlobViaBridge(entry: GeckoTabEntry, blobUrl: String, fileName: String, mimeType: String): Boolean {
        val port = entry.bridgePort ?: return false
        val payload = JSONObject().apply {
            put("type", "blobFetch")
            put("blobUrl", blobUrl)
            put("fileName", fileName)
            put("mimeType", mimeType)
        }
        return runCatching {
            port.postMessage(payload)
            true
        }.getOrDefault(false)
    }

    fun createSessionEntry(
        context: Context,
        tabId: String,
        isPrivate: Boolean,
        isDesktop: Boolean,
        isSandboxed: Boolean,
        containerId: String,
        settingsProvider: () -> BrowserSettings,
        callbacks: WebCallbacks
    ): GeckoTabEntry {
        val initialSettings = settingsProvider()
        val runtime = GeckoEngineInfo.ensureRuntime(context, initialSettings)
        val contextId = GeckoEngineInfo.contextIdFor(isPrivate, isSandboxed, containerId)
        val effectiveJs = resolveEffectiveJs(initialSettings, callbacks.getTabOverrides(tabId))

        val sessionSettings = GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .apply {
                if (contextId != null) {
                    contextId(contextId)
                }
            }
            .useTrackingProtection(initialSettings.trackerShield || initialSettings.adBlockerEnabled || isSandboxed)
            .allowJavascript(effectiveJs)
            .userAgentMode(
                if (isDesktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .viewportMode(
                if (isDesktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
            )
            .suspendMediaWhenInactive(callbacks.isBatterySaverActive() || initialSettings.resourceGuardEnabled)
            .displayMode(GeckoSessionSettings.DISPLAY_MODE_BROWSER)
            .build()

        val session = GeckoSession(sessionSettings)
        val entry = GeckoTabEntry(tabId, isPrivate, isSandboxed, containerId, session)

        attachDelegates(context.applicationContext, entry, settingsProvider, callbacks)
        attachBridgeExtension(entry, settingsProvider, callbacks)
        session.open(runtime)
        session.finder.displayFlags = GeckoSession.FINDER_DISPLAY_HIGHLIGHT_ALL
        return entry
    }

    private fun attachBridgeExtension(
        entry: GeckoTabEntry,
        settingsProvider: () -> BrowserSettings,
        callbacks: WebCallbacks
    ) {
        GeckoEngineInfo.onBridgeExtensionReady { ext ->
            if (entry.isDestroyed) return@onBridgeExtensionReady
            mainHandler.post {
                if (entry.isDestroyed) return@post
                runCatching {
                    entry.session.webExtensionController.setMessageDelegate(
                        ext,
                        object : WebExtension.MessageDelegate {
                            override fun onConnect(port: WebExtension.Port) {
                                entry.bridgePort = port
                                port.setDelegate(object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, p: WebExtension.Port) {
                                        val obj = message as? JSONObject ?: return
                                        handleBridgeMessage(entry, obj, settingsProvider, callbacks)
                                    }

                                    override fun onDisconnect(p: WebExtension.Port) {
                                        if (entry.bridgePort === p) {
                                            entry.bridgePort = null
                                        }
                                    }
                                })
                                // Push tab privacy config immediately on connect
                                val cfg = settingsProvider()
                                val cookieOverride = callbacks.getTabOverrides(entry.tabId).second
                                sendShieldConfig(entry, cfg, cookieOverride == false || !cfg.acceptCookies)
                                // Flush any queued evals
                                val queued = synchronized(entry.pendingBridgeMessages) {
                                    entry.pendingBridgeMessages.toList().also { entry.pendingBridgeMessages.clear() }
                                }
                                queued.forEach { msg -> runCatching { port.postMessage(msg) } }
                            }
                        },
                        GeckoEngineInfo.MESSAGE_APP_NAME
                    )
                }.onFailure { err ->
                    Log.w(TAG, "Bridge setMessageDelegate failed: ${err.message}")
                }
            }
        }
    }

    private fun handleBridgeMessage(
        entry: GeckoTabEntry,
        obj: JSONObject,
        settingsProvider: () -> BrowserSettings,
        callbacks: WebCallbacks
    ) {
        when (obj.optString("type")) {
            "ready" -> {
                val cfg = settingsProvider()
                val cookieOverride = callbacks.getTabOverrides(entry.tabId).second
                sendShieldConfig(entry, cfg, cookieOverride == false || !cfg.acceptCookies)
            }
            "evalResult" -> {
                val id = obj.optInt("id", -1)
                val result = obj.optString("result", "")
                val cb = entry.pendingEvals.remove(id)
                if (cb != null) {
                    mainHandler.post { cb(result) }
                }
            }
            "blobData" -> {
                val dataUrl = obj.optString("dataUrl", "")
                val fileName = obj.optString("fileName", "download")
                val mimeType = obj.optString("mimeType", "application/octet-stream")
                mainHandler.post { callbacks.onBlobDownloadData(dataUrl, fileName, mimeType) }
            }
            "console" -> {
                val level = obj.optString("level", "LOG")
                val message = obj.optString("message", "")
                val source = obj.optString("source", "")
                val line = obj.optInt("line", 0)
                if (message.isNotBlank()) {
                    mainHandler.post { callbacks.onConsoleMessage(entry.tabId, level, message, source, line) }
                }
            }
        }
    }

    private fun attachDelegates(
        appContext: Context,
        entry: GeckoTabEntry,
        settingsProvider: () -> BrowserSettings,
        callbacks: WebCallbacks
    ) {
        val tabId = entry.tabId

        entry.session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                if (url.isBlank() || url == "about:blank") return
                entry.currentUrl = url
                setTabPageUrl(tabId, url)
                mainHandler.post { callbacks.onPageStarted(tabId, url) }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                mainHandler.post { callbacks.onProgressChanged(tabId, progress) }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                val url = entry.currentUrl.ifBlank { return }
                if (url == "about:blank") return
                mainHandler.post {
                    callbacks.onPageFinished(
                        tabId = tabId,
                        url = url,
                        title = entry.currentTitle,
                        canBack = entry.canGoBack,
                        canForward = entry.canGoForward
                    )
                }
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
            ) {
                entry.lastSecurity = securityInfo
            }
        }

        entry.session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                if (!url.isNullOrBlank() && url != "about:blank") {
                    entry.currentUrl = url
                    setTabPageUrl(tabId, url)
                }
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                entry.canGoBack = canGoBack
                mainHandler.post { callbacks.onNavStateChanged(tabId, entry.canGoBack, entry.canGoForward) }
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                entry.canGoForward = canGoForward
                mainHandler.post { callbacks.onNavStateChanged(tabId, entry.canGoBack, entry.canGoForward) }
            }

            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val rawUrl = request.uri
                val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return GeckoResult.allow()
                val scheme = uri.scheme?.lowercase(Locale.ROOT).orEmpty()
                val cfg = settingsProvider()

                if (scheme == "about" || scheme == "data" || scheme == "blob" || scheme == "file") {
                    return GeckoResult.allow()
                }
                if (scheme == "http" || scheme == "https") {
                    if (entry.isSandboxed && scheme == "http" && !UrlHelper.isLocalhostUrl(rawUrl)) {
                        callbacks.onSandboxAction(tabId, rawUrl, "Blocked insecure HTTP")
                    }
                    if (cfg.httpsOnlyMode && scheme == "http" && !UrlHelper.isLocalhostUrl(rawUrl) && !callbacks.isHttpOnceAllowed(rawUrl)) {
                        // GeckoView native HTTPS_ONLY handles automatic upgrade and emits ERROR_HTTPS_ONLY on failure.
                    }
                    val adBlockOverride = callbacks.getTabOverrides(tabId).third
                    val shouldBlockAds = adBlockOverride ?: cfg.adBlockerEnabled
                    if (shouldBlockAds && !request.isDirectNavigation && AdBlocker.shouldBlock(uri.host.orEmpty(), uri.path.orEmpty(), cfg.adBlockerEnabled, cfg.trackerShield)) {
                        callbacks.onTrackerBlocked(tabId)
                        return GeckoResult.deny()
                    }
                    if (!request.isDirectNavigation && !entry.isSandboxed && cfg.openLinksInApps && request.hasUserGesture) {
                        val launched = ExternalAppRouter.tryLaunchExternalUri(
                            context = appContext,
                            uri = uri,
                            allowHttpAppLink = true,
                            currentPageUrl = entry.currentUrl,
                            loadFallbackInWebView = { fallback -> session.loadUri(fallback) }
                        )
                        if (launched) return GeckoResult.deny()
                    }
                    return GeckoResult.allow()
                }

                // Custom app schemes / intent://
                if (entry.isSandboxed) {
                    callbacks.onSandboxAction(tabId, rawUrl, "Blocked app launch ($scheme:)")
                    return GeckoResult.deny()
                }
                ExternalAppRouter.tryLaunchExternalUri(
                    context = appContext,
                    uri = uri,
                    allowHttpAppLink = false,
                    currentPageUrl = entry.currentUrl,
                    loadFallbackInWebView = { fallback -> session.loadUri(fallback) }
                )
                return GeckoResult.deny()
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession> {
                val cfg = settingsProvider()
                if (entry.isSandboxed) {
                    callbacks.onSandboxAction(tabId, uri, "Contained popup")
                    return GeckoResult.fromValue(null)
                }
                if (cfg.blockPopups) {
                    mainHandler.post {
                        callbacks.onPopupRequest(tabId, uri) { allow, _ ->
                            if (allow && uri.isNotBlank()) {
                                callbacks.onOpenNewTab(uri, entry.isPrivate)
                            }
                        }
                    }
                    return GeckoResult.fromValue(null)
                }
                mainHandler.post {
                    if (uri.isNotBlank()) callbacks.onOpenNewTab(uri, entry.isPrivate)
                }
                return GeckoResult.fromValue(null)
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String> {
                val failedUrl = uri.orEmpty().ifBlank { entry.currentUrl }
                val kind = when (error.code) {
                    WebRequestError.ERROR_OFFLINE -> PageErrorKind.OFFLINE
                    WebRequestError.ERROR_HTTPS_ONLY -> PageErrorKind.HTTPS_BLOCKED
                    WebRequestError.ERROR_CONTENT_CRASHED -> PageErrorKind.RENDERER_CRASH
                    else -> PageErrorKind.GENERIC
                }
                val detailMessage = when (error.code) {
                    WebRequestError.ERROR_OFFLINE -> "No internet connection detected."
                    WebRequestError.ERROR_UNKNOWN_HOST -> "Server address (DNS) could not be found."
                    WebRequestError.ERROR_NET_TIMEOUT -> "The connection timed out while loading the page."
                    WebRequestError.ERROR_HTTPS_ONLY -> "This site does not support an encrypted HTTPS connection."
                    WebRequestError.ERROR_SECURITY_SSL,
                    WebRequestError.ERROR_SECURITY_BAD_CERT,
                    WebRequestError.ERROR_BAD_HSTS_CERT -> "The site's TLS/SSL security certificate could not be verified."
                    WebRequestError.ERROR_CONTENT_CRASHED -> "The tab process stopped unexpectedly and was isolated safely."
                    WebRequestError.ERROR_CONNECTION_REFUSED -> "The server refused the connection."
                    WebRequestError.ERROR_NET_RESET,
                    WebRequestError.ERROR_NET_INTERRUPT -> "The network connection was interrupted."
                    WebRequestError.ERROR_REDIRECT_LOOP -> "Too many redirects occurred while loading this page."
                    else -> when (error.category) {
                        WebRequestError.ERROR_CATEGORY_SAFEBROWSING -> "Blocked by Safe Browsing threat protection."
                        WebRequestError.ERROR_CATEGORY_SECURITY -> "Blocked due to a security or certificate error."
                        else -> "Unable to load this page (code ${error.code})."
                    }
                }
                val state = PageErrorState(
                    kind = kind,
                    failedUrl = failedUrl,
                    message = detailMessage
                )
                mainHandler.post { callbacks.onPageError(tabId, state) }
                return GeckoResult.fromValue(null)
            }
        }

        entry.session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                val safe = title.orEmpty().trim()
                if (safe.isNotBlank()) {
                    entry.currentTitle = safe
                    mainHandler.post { callbacks.onTitleChanged(tabId, safe) }
                }
            }

            override fun onFirstContentfulPaint(session: GeckoSession) {
                mainHandler.post { callbacks.onPageCommitVisible(tabId, entry.currentUrl) }
            }

            override fun onCloseRequest(session: GeckoSession) {
                mainHandler.post { callbacks.onCloseWindow(tabId) }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                mainHandler.post { callbacks.onFullscreenChanged(tabId, fullScreen) }
            }

            override fun onCrash(session: GeckoSession) {
                mainHandler.post { callbacks.onRendererCrash(tabId) }
            }

            override fun onKill(session: GeckoSession) {
                mainHandler.post { callbacks.onRendererCrash(tabId) }
            }

            override fun onContextMenu(
                session: GeckoSession,
                screenX: Int,
                screenY: Int,
                element: GeckoSession.ContentDelegate.ContextElement
            ) {
                val pageUrl = entry.currentUrl.ifBlank { element.baseUri.orEmpty() }
                val kind = when (element.type) {
                    GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE -> ContextTargetKind.IMAGE
                    GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO -> ContextTargetKind.VIDEO
                    GeckoSession.ContentDelegate.ContextElement.TYPE_AUDIO -> ContextTargetKind.AUDIO
                    else -> ContextTargetKind.LINK
                }
                val rawPrimary = when (kind) {
                    ContextTargetKind.IMAGE, ContextTargetKind.VIDEO, ContextTargetKind.AUDIO ->
                        element.srcUri.orEmpty().ifBlank { element.linkUri.orEmpty() }
                    else -> element.linkUri.orEmpty().ifBlank { element.srcUri.orEmpty() }
                }
                val normalizedPrimary = MobcobWebScripts.normalizeWebUrl(rawPrimary, pageUrl)
                if (normalizedPrimary.isBlank()) return
                val target = ContextPanelTarget(
                    kind = kind,
                    url = normalizedPrimary,
                    pageLinkUrl = MobcobWebScripts.normalizeWebUrl(element.linkUri, pageUrl),
                    linkText = element.linkText?.takeIf { it.isNotBlank() }
                        ?: element.title?.takeIf { it.isNotBlank() }
                        ?: element.altText.orEmpty(),
                    pageUrl = pageUrl,
                    pageTitle = entry.currentTitle
                )
                mainHandler.post { callbacks.onContextLongPress(target) }
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val url = response.uri
                val headers = response.headers
                val contentDisp = headers.entries.firstOrNull { it.key.equals("Content-Disposition", true) }?.value.orEmpty()
                val mimeType = headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value
                    ?.substringBefore(';')?.trim().orEmpty().ifBlank { "application/octet-stream" }
                val len = headers.entries.firstOrNull { it.key.equals("Content-Length", true) }?.value
                    ?.trim()?.toLongOrNull() ?: -1L
                val ua = headers.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value.orEmpty()
                mainHandler.post {
                    callbacks.onDownload(url, ua, contentDisp, mimeType, len)
                }
            }
        }

        entry.session.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(session: GeckoSession, event: ContentBlocking.BlockEvent) {
                mainHandler.post { callbacks.onTrackerBlocked(tabId) }
            }
        }

        entry.session.scrollDelegate = object : GeckoSession.ScrollDelegate {
            override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) {
                mainHandler.post { callbacks.onScrollPositionChanged(tabId, scrollY <= 2) }
            }
        }

        entry.session.mediaSessionDelegate = object : MediaSession.Delegate {
            override fun onActivated(session: GeckoSession, mediaSession: MediaSession) {
                entry.activeMediaSession = mediaSession
            }

            override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) {
                if (entry.activeMediaSession === mediaSession) {
                    entry.activeMediaSession = null
                }
            }
        }

        entry.session.printDelegate = object : GeckoSession.PrintDelegate {
            override fun onPrint(pdfStream: InputStream) {
                mainHandler.post { callbacks.onPrintPdfStream(tabId, pdfStream) }
            }
        }

        // Native Android Copy/Cut/Paste/Select All menu is wired via BasicSelectionActionDelegate
        // in attachSessionSafely() once the Activity-backed GeckoView attaches.

        entry.session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onAndroidPermissionsRequest(
                session: GeckoSession,
                permissions: Array<String>?,
                callback: GeckoSession.PermissionDelegate.Callback
            ) {
                if (permissions.isNullOrEmpty()) {
                    callback.grant()
                    return
                }
                mainHandler.post {
                    callbacks.onAndroidPermissionsRequest(permissions) { granted ->
                        if (granted) callback.grant() else callback.reject()
                    }
                }
            }

            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                val cfg = settingsProvider()
                when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> {
                        val allow = if (perm.permission == GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE) {
                            !cfg.blockAutoplay
                        } else true
                        return GeckoResult.fromValue(
                            if (allow) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                            else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                        )
                    }
                    GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS,
                    GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS,
                    GeckoSession.PermissionDelegate.PERMISSION_TRACKING -> {
                        return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW)
                    }
                    GeckoSession.PermissionDelegate.PERMISSION_LOCAL_NETWORK_ACCESS -> {
                        if (cfg.blockLocalNetworkAccess && !UrlHelper.isLocalhostUrl(entry.currentUrl)) {
                            return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                        }
                    }
                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> {
                        if (entry.isSandboxed) {
                            callbacks.onSandboxAction(tabId, perm.uri, "Blocked location access")
                            return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                        }
                        val result = GeckoResult<Int>()
                        mainHandler.post {
                            callbacks.onGeolocationRequest(
                                perm.uri,
                                object : PermissionHandle {
                                    override fun grant(granted: Boolean, remember: Boolean) {
                                        val v = if (granted) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                                        else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                                        result.complete(v)
                                    }

                                    override fun deny() {
                                        result.complete(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                                    }
                                }
                            )
                        }
                        return result
                    }
                }
                if (entry.isSandboxed) {
                    callbacks.onSandboxAction(tabId, perm.uri, "Blocked permission (${perm.permission})")
                    return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                }
                val label = when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "NOTIFICATIONS"
                    GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> "STORAGE"
                    GeckoSession.PermissionDelegate.PERMISSION_XR -> "XR"
                    else -> "SITE_PERMISSION"
                }
                val result = GeckoResult<Int>()
                mainHandler.post {
                    callbacks.onContentPermissionRequest(
                        perm.uri,
                        label,
                        object : PermissionHandle {
                            override fun grant(granted: Boolean, remember: Boolean) {
                                val v = if (granted) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                                else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                                result.complete(v)
                            }

                            override fun deny() {
                                result.complete(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                            }
                        }
                    )
                }
                return result
            }

            override fun onMediaPermissionRequest(
                session: GeckoSession,
                uri: String,
                video: Array<GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback
            ) {
                if (entry.isSandboxed) {
                    callbacks.onSandboxAction(tabId, uri, "Blocked camera/mic access")
                    callback.reject()
                    return
                }
                val wantsVideo = !video.isNullOrEmpty()
                val wantsAudio = !audio.isNullOrEmpty()
                mainHandler.post {
                    callbacks.onMediaPermissionRequest(
                        origin = uri,
                        wantsVideo = wantsVideo,
                        wantsAudio = wantsAudio,
                        handle = object : MediaPermissionHandle {
                            override fun grant(grantVideo: Boolean, grantAudio: Boolean) {
                                val vSrc = if (grantVideo) video?.firstOrNull() else null
                                val aSrc = if (grantAudio) audio?.firstOrNull() else null
                                if (vSrc == null && aSrc == null) callback.reject()
                                else callback.grant(vSrc, aSrc)
                            }

                            override fun reject() {
                                callback.reject()
                            }
                        }
                    )
                }
            }
        }

        entry.session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val res = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    callbacks.onJsAlert(
                        tabId = tabId,
                        url = entry.currentUrl,
                        message = prompt.message.orEmpty(),
                        handle = object : JsDialogHandle {
                            override fun confirm(value: String?) {
                                res.complete(prompt.dismiss())
                            }

                            override fun cancel() {
                                res.complete(prompt.dismiss())
                            }
                        }
                    )
                }
                return res
            }

            override fun onButtonPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ButtonPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val res = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    callbacks.onJsConfirm(
                        tabId = tabId,
                        url = entry.currentUrl,
                        message = prompt.message.orEmpty(),
                        handle = object : JsDialogHandle {
                            override fun confirm(value: String?) {
                                res.complete(prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE))
                            }

                            override fun cancel() {
                                res.complete(prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE))
                            }
                        }
                    )
                }
                return res
            }

            override fun onTextPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.TextPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val res = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    callbacks.onJsPrompt(
                        tabId = tabId,
                        url = entry.currentUrl,
                        message = prompt.message.orEmpty(),
                        defaultValue = prompt.defaultValue.orEmpty(),
                        handle = object : JsDialogHandle {
                            override fun confirm(value: String?) {
                                res.complete(prompt.confirm(value.orEmpty()))
                            }

                            override fun cancel() {
                                res.complete(prompt.dismiss())
                            }
                        }
                    )
                }
                return res
            }

            override fun onBeforeUnloadPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.BeforeUnloadPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val res = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    callbacks.onJsBeforeUnload(
                        tabId = tabId,
                        url = entry.currentUrl,
                        message = "Changes you made may not be saved.",
                        handle = object : JsDialogHandle {
                            override fun confirm(value: String?) {
                                res.complete(prompt.confirm(AllowOrDeny.ALLOW))
                            }

                            override fun cancel() {
                                res.complete(prompt.confirm(AllowOrDeny.DENY))
                            }
                        }
                    )
                }
                return res
            }

            override fun onAuthPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AuthPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val res = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val passwordOnly = (prompt.authOptions.flags and GeckoSession.PromptDelegate.AuthPrompt.AuthOptions.Flags.ONLY_PASSWORD) != 0
                val host = runCatching { Uri.parse(prompt.authOptions.uri ?: entry.currentUrl).host }.getOrNull()
                    .orEmpty().ifBlank { UrlHelper.displayHost(entry.currentUrl) }
                mainHandler.post {
                    callbacks.onHttpAuthRequest(
                        tabId = tabId,
                        host = host,
                        realm = prompt.message.orEmpty(),
                        passwordOnly = passwordOnly,
                        handle = object : HttpAuthHandle {
                            override fun proceed(username: String, password: String) {
                                res.complete(
                                    if (passwordOnly) prompt.confirm(password)
                                    else prompt.confirm(username, password)
                                )
                            }

                            override fun cancel() {
                                res.complete(prompt.dismiss())
                            }
                        }
                    )
                }
                return res
            }

            override fun onChoicePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ChoicePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val res = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val options = prompt.choices.map { ch ->
                    ChoicePromptOption(
                        id = ch.id.orEmpty(),
                        label = ch.label.orEmpty(),
                        selected = ch.selected,
                        disabled = ch.disabled,
                        isSeparator = ch.separator || !ch.items.isNullOrEmpty()
                    )
                }
                val isMultiple = prompt.type == GeckoSession.PromptDelegate.ChoicePrompt.Type.MULTIPLE
                mainHandler.post {
                    callbacks.onChoicePrompt(
                        tabId = tabId,
                        title = prompt.title.orEmpty().ifBlank { prompt.message.orEmpty().ifBlank { "Select option" } },
                        options = options,
                        isMultiple = isMultiple,
                        handle = object : ChoiceDialogHandle {
                            override fun confirm(selectedIds: List<String>) {
                                res.complete(
                                    if (isMultiple) prompt.confirm(selectedIds.toTypedArray())
                                    else prompt.confirm(selectedIds.firstOrNull().orEmpty())
                                )
                            }

                            override fun cancel() {
                                res.complete(prompt.dismiss())
                            }
                        }
                    )
                }
                return res
            }

            override fun onColorPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ColorPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val res = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    callbacks.onColorPrompt(
                        tabId = tabId,
                        title = prompt.title.orEmpty().ifBlank { "Choose color" },
                        defaultHex = prompt.defaultValue.orEmpty().ifBlank { "#1D4ED8" },
                        handle = object : ValueDialogHandle {
                            override fun confirm(value: String) {
                                res.complete(prompt.confirm(value))
                            }

                            override fun cancel() {
                                res.complete(prompt.dismiss())
                            }
                        }
                    )
                }
                return res
            }

            override fun onDateTimePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.DateTimePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val res = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val typeStr = when (prompt.type) {
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.TIME -> "time"
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.MONTH -> "month"
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.WEEK -> "week"
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.DATETIME_LOCAL -> "datetime-local"
                    else -> "date"
                }
                mainHandler.post {
                    callbacks.onDateTimePrompt(
                        tabId = tabId,
                        title = prompt.title.orEmpty().ifBlank { "Choose $typeStr" },
                        type = typeStr,
                        defaultValue = prompt.defaultValue.orEmpty(),
                        min = prompt.minValue.orEmpty(),
                        max = prompt.maxValue.orEmpty(),
                        handle = object : ValueDialogHandle {
                            override fun confirm(value: String) {
                                res.complete(prompt.confirm(value))
                            }

                            override fun cancel() {
                                res.complete(prompt.dismiss())
                            }
                        }
                    )
                }
                return res
            }

            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val res = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val req = FileChooserRequest(
                    acceptTypes = prompt.mimeTypes ?: emptyArray(),
                    allowMultiple = prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE,
                    captureEnabled = prompt.capture != 0
                )
                mainHandler.post {
                    callbacks.onFileChooser(req) { uris ->
                        if (uris.isNullOrEmpty()) {
                            res.complete(prompt.dismiss())
                        } else if (uris.size == 1) {
                            res.complete(prompt.confirm(appContext, uris.first()))
                        } else {
                            res.complete(prompt.confirm(appContext, uris))
                        }
                    }
                }
                return res
            }

            override fun onPopupPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.PopupPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val cfg = settingsProvider()
                val target = prompt.targetUri.orEmpty()
                if (!cfg.blockPopups) {
                    return GeckoResult.fromValue(prompt.confirm(AllowOrDeny.ALLOW))
                }
                val res = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    callbacks.onPopupRequest(tabId, target) { allow, _ ->
                        res.complete(prompt.confirm(if (allow) AllowOrDeny.ALLOW else AllowOrDeny.DENY))
                    }
                }
                return res
            }
        }
    }

    fun readCertificateInfo(entry: GeckoTabEntry?, url: String): SiteCertificateInfo {
        val isInternal = UrlHelper.isInternalUrl(url)
        val isHome = url == com.example.data.MOBCOB_HOME_URL
        val host = if (isHome) "Mobcob Homepage" else UrlHelper.displayHost(url)
        val isLocal = UrlHelper.isLocalhostUrl(url)
        val isOffline = url.startsWith("file://") && (url.endsWith(".mht") || url.endsWith(".pdf"))
        val isHttps = url.startsWith("https://", ignoreCase = true)
        val sec = entry?.lastSecurity
        val cert: X509Certificate? = sec?.certificate
        val dateFmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

        return SiteCertificateInfo(
            host = host,
            url = url,
            connectionLabel = when {
                isHome -> "Mobcob Homepage · Verified Safe"
                isInternal -> "Mobcob internal page · Verified Safe"
                isOffline -> "Offline saved archive"
                isLocal -> "Localhost development connection"
                isHttps && cert != null -> "Connection is secure (TLS verified · Gecko NSS)"
                isHttps -> "HTTPS encrypted connection"
                else -> "Insecure HTTP connection"
            },
            isSecure = isInternal || isHttps || isLocal || isOffline,
            isLocalhost = isLocal,
            isOffline = isOffline,
            issuedTo = cert?.subjectX500Principal?.name?.substringAfter("CN=")?.substringBefore(',').orEmpty(),
            issuedBy = cert?.issuerX500Principal?.name?.substringAfter("CN=")?.substringBefore(',').orEmpty(),
            validFrom = cert?.notBefore?.let { dateFmt.format(it) }.orEmpty(),
            validUntil = cert?.notAfter?.let { dateFmt.format(it) }.orEmpty()
        )
    }

    fun unwrapJsonString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            val trimmed = raw.trim()
            if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
                org.json.JSONTokener(trimmed).nextValue().toString()
            } else {
                trimmed
            }
        }.getOrDefault(raw)
    }

    fun parseJsonArraySafe(raw: String?): JSONArray? =
        runCatching { JSONArray(unwrapJsonString(raw)) }.getOrNull()
}
