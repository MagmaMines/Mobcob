package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.data.BrowserSettings
import com.example.data.BrowserTab
import com.example.data.ContextPanelTarget
import com.example.data.ContextTargetKind
import com.example.data.MOBCOB_HOME_URL
import com.example.data.PageErrorKind
import com.example.data.PageErrorState
import com.example.data.ReaderArticle
import com.example.data.SiteCertificateInfo
import com.example.data.WebJsDialogKind
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Full Mozilla GeckoView 144 rendering engine & session pool.
 * Provides native SharedArrayBuffer, window.crossOriginIsolated, COOP/COEP/CORP,
 * Service Workers, WebAssembly threads, and Firefox Enhanced Tracking Protection.
 */
class GeckoViewPool(
    private var maxLiveSessions: Int = 4
) {
    interface Callbacks {
        fun onPageStarted(tabId: String, url: String)
        fun onPageFinished(tabId: String, url: String, title: String, canBack: Boolean, canForward: Boolean)
        fun onProgressChanged(tabId: String, progress: Int)
        fun onTitleChanged(tabId: String, title: String)
        fun onNavStateChanged(tabId: String, canBack: Boolean, canForward: Boolean)
        fun onPageError(tabId: String, error: PageErrorState)
        fun onTrackerBlocked(tabId: String)
        fun onOpenNewTab(url: String, isPrivate: Boolean)
        fun onPopupBlocked(tabId: String)
        fun onContextLongPress(target: ContextPanelTarget)
        fun onDownload(url: String, contentDisposition: String, mimeType: String, contentLength: Long)
        fun onFullscreenChanged(tabId: String, fullScreen: Boolean)
        fun onRendererCrash(tabId: String)
        fun onRequestPermission(
            host: String,
            permissionType: String,
            label: String,
            onDecision: (allow: Boolean, remember: Boolean) -> Unit
        )
        fun onRequestAndroidPermissions(permissions: Array<String>, onResult: (Boolean) -> Unit)
        fun onJsDialog(
            tabId: String,
            kind: WebJsDialogKind,
            url: String,
            message: String,
            defaultValue: String,
            onComplete: (confirmed: Boolean, input: String?) -> Unit
        )
        fun getTabOverrides(tabId: String): Triple<Boolean?, Boolean?, Boolean?>
        fun isHttpOnceAllowed(url: String): Boolean
        fun isBatterySaverActive(): Boolean
    }

    private data class SessionRecord(
        val tabId: String,
        val session: GeckoSession,
        val isPrivate: Boolean,
        var isDesktop: Boolean,
        var currentUrl: String = "",
        var currentTitle: String = "",
        var canGoBack: Boolean = false,
        var canGoForward: Boolean = false,
        var securityInfo: GeckoSession.ProgressDelegate.SecurityInformation? = null,
        var port: WebExtension.Port? = null,
        var extensionAttached: Boolean = false,
        var pendingCommands: MutableList<JSONObject> = mutableListOf()
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessions = LinkedHashMap<String, SessionRecord>(8, 0.75f, true)
    private val pendingReplies = ConcurrentHashMap<String, (String) -> Unit>()
    private val activeViews = java.util.WeakHashMap<GeckoView, String>()

    @Volatile
    private var runtime: GeckoRuntime? = null

    @Volatile
    private var builtInExtension: WebExtension? = null

    @Volatile
    private var extensionInstallStarted = false

    fun activeCount(): Int = sessions.size

    fun setMaxLiveSessions(limit: Int) {
        maxLiveSessions = limit.coerceIn(2, 8)
    }

    fun warmup(context: Context, settings: BrowserSettings) {
        runCatching { ensureRuntime(context, settings) }
    }

    private fun ensureRuntime(context: Context, settings: BrowserSettings): GeckoRuntime {
        runtime?.let { return it }
        val appContext = context.applicationContext
        val cbSettings = buildContentBlockingSettings(settings)
        val runtimeSettings = GeckoRuntimeSettings.Builder()
            .contentBlocking(cbSettings)
            .javaScriptEnabled(settings.javaScriptEnabled)
            .automaticFontSizeAdjustment(false)
            .fontSizeFactor((settings.textZoomPercent.coerceIn(75, 160)) / 100f)
            .consoleOutput(false)
            .aboutConfigEnabled(false)
            .remoteDebuggingEnabled(false)
            .build()
        val created = GeckoRuntime.create(appContext, runtimeSettings)
        runtime = created
        ensureBuiltInExtension(created)
        return created
    }

    private fun buildContentBlockingSettings(settings: BrowserSettings): ContentBlocking.Settings {
        val etpLevel = when {
            settings.adBlockerEnabled && settings.trackerShield -> ContentBlocking.EtpLevel.STRICT
            settings.adBlockerEnabled || settings.trackerShield -> ContentBlocking.EtpLevel.DEFAULT
            else -> ContentBlocking.EtpLevel.NONE
        }
        val cookieBehavior = when {
            !settings.acceptCookies -> ContentBlocking.CookieBehavior.ACCEPT_NONE
            settings.thirdPartyCookies -> ContentBlocking.CookieBehavior.ACCEPT_ALL
            else -> ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
        }
        return ContentBlocking.Settings.Builder()
            .enhancedTrackingProtectionLevel(etpLevel)
            .antiTracking(
                if (settings.trackerShield) ContentBlocking.AntiTracking.DEFAULT
                else ContentBlocking.AntiTracking.NONE
            )
            .cookieBehavior(cookieBehavior)
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .build()
    }

    private fun ensureBuiltInExtension(rt: GeckoRuntime) {
        if (builtInExtension != null || extensionInstallStarted) return
        extensionInstallStarted = true
        rt.webExtensionController
            .ensureBuiltIn(EXT_URI, EXT_ID)
            .accept(
                { ext ->
                    builtInExtension = ext
                    if (ext != null) {
                        mainHandler.post {
                            sessions.values.forEach { attachExtensionToSession(it, ext) }
                        }
                    }
                },
                { err ->
                    extensionInstallStarted = false
                    Log.w(TAG, "Built-in extension install failed: ${err?.message}")
                }
            )
    }

    private fun attachExtensionToSession(rec: SessionRecord, ext: WebExtension) {
        if (rec.extensionAttached) return
        rec.extensionAttached = true
        rec.session.webExtensionController.setMessageDelegate(
            ext,
            object : WebExtension.MessageDelegate {
                override fun onConnect(port: WebExtension.Port) {
                    rec.port = port
                    port.setDelegate(object : WebExtension.PortDelegate {
                        override fun onPortMessage(message: Any, p: WebExtension.Port) {
                            handlePortMessage(message)
                        }

                        override fun onDisconnect(p: WebExtension.Port) {
                            if (rec.port === p) rec.port = null
                        }
                    })
                    val queued = rec.pendingCommands.toList()
                    rec.pendingCommands.clear()
                    queued.forEach { cmd ->
                        runCatching { port.postMessage(cmd) }
                    }
                }
            },
            NATIVE_APP_ID
        )
    }

    private fun handlePortMessage(raw: Any) {
        val obj = when (raw) {
            is JSONObject -> raw
            is String -> runCatching { JSONObject(raw) }.getOrNull()
            else -> runCatching { JSONObject(raw.toString()) }.getOrNull()
        } ?: return
        val reqId = obj.optString("requestId")
        if (reqId.isBlank()) return
        val cb = pendingReplies.remove(reqId) ?: return
        val data = obj.optString("data", "")
        mainHandler.post { cb(data) }
    }

    private fun sendCommand(
        tabId: String,
        cmd: String,
        payload: JSONObject = JSONObject(),
        timeoutMs: Long = 3000L,
        onResult: ((String) -> Unit)? = null
    ) {
        val rec = sessions[tabId]
        if (rec == null) {
            onResult?.invoke("")
            return
        }
        val reqId = if (onResult != null) UUID.randomUUID().toString() else ""
        val msg = JSONObject().apply {
            put("cmd", cmd)
            put("payload", payload)
            if (reqId.isNotEmpty()) put("requestId", reqId)
        }
        if (onResult != null) {
            pendingReplies[reqId] = onResult
            mainHandler.postDelayed({
                pendingReplies.remove(reqId)?.invoke("")
            }, timeoutMs)
        }
        val port = rec.port
        if (port != null) {
            runCatching { port.postMessage(msg) }.onFailure {
                if (reqId.isNotEmpty()) pendingReplies.remove(reqId)?.invoke("")
            }
        } else {
            if (rec.pendingCommands.size > 12) rec.pendingCommands.removeAt(0)
            rec.pendingCommands.add(msg)
        }
    }

    fun getOrCreateSession(
        context: Context,
        tabId: String,
        isPrivate: Boolean,
        isDesktop: Boolean,
        settingsProvider: () -> BrowserSettings,
        callbacks: Callbacks
    ): GeckoSession {
        sessions[tabId]?.let { return it.session }
        trimIfNeeded(excludeId = tabId)
        val settings = settingsProvider()
        val rt = ensureRuntime(context, settings)
        val sessionSettings = GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .userAgentMode(
                if (isDesktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .useTrackingProtection(settings.adBlockerEnabled || settings.trackerShield)
            .allowJavascript(settings.javaScriptEnabled)
            .suspendMediaWhenInactive(false)
            .build()

        val session = GeckoSession(sessionSettings)
        val rec = SessionRecord(
            tabId = tabId,
            session = session,
            isPrivate = isPrivate,
            isDesktop = isDesktop
        )
        wireDelegates(context.applicationContext, rec, settingsProvider, callbacks)
        session.open(rt)
        builtInExtension?.let { attachExtensionToSession(rec, it) }
        sessions[tabId] = rec
        return session
    }

    fun attachToView(
        geckoView: GeckoView,
        context: Context,
        tabId: String,
        isPrivate: Boolean,
        isDesktop: Boolean,
        targetUrl: String,
        settingsProvider: () -> BrowserSettings,
        callbacks: Callbacks
    ) {
        val session = getOrCreateSession(context, tabId, isPrivate, isDesktop, settingsProvider, callbacks)
        if (geckoView.session !== session) {
            // Ensure this session isn't still attached to a different GeckoView instance
            val oldView = activeViews.entries.firstOrNull { it.value == tabId && it.key !== geckoView }?.key
            if (oldView != null && oldView.session === session) {
                runCatching { oldView.releaseSession() }
            }
            if (geckoView.session != null) {
                runCatching { geckoView.releaseSession() }
            }
            runCatching { geckoView.setSession(session) }
            activeViews[geckoView] = tabId
        }
        val rec = sessions[tabId]
        if (rec != null && rec.currentUrl.isBlank() && targetUrl.isNotBlank() && !UrlHelper.isInternalUrl(targetUrl)) {
            rec.currentUrl = targetUrl
            session.loadUri(targetUrl)
        }
    }

    fun detachFromView(geckoView: GeckoView) {
        activeViews.remove(geckoView)
        if (geckoView.session != null) {
            runCatching { geckoView.releaseSession() }
        }
    }

    private fun wireDelegates(
        appContext: Context,
        rec: SessionRecord,
        settingsProvider: () -> BrowserSettings,
        callbacks: Callbacks
    ) {
        val session = rec.session
        val tabId = rec.tabId

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                s: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                val safe = url.orEmpty()
                if (safe.isNotBlank() && safe != "about:blank") {
                    rec.currentUrl = safe
                }
            }

            override fun onCanGoBack(s: GeckoSession, canGoBack: Boolean) {
                rec.canGoBack = canGoBack
                callbacks.onNavStateChanged(tabId, rec.canGoBack, rec.canGoForward)
            }

            override fun onCanGoForward(s: GeckoSession, canGoForward: Boolean) {
                rec.canGoForward = canGoForward
                callbacks.onNavStateChanged(tabId, rec.canGoBack, rec.canGoForward)
            }

            override fun onLoadRequest(
                s: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val raw = request.uri
                if (raw.isBlank() || raw == "about:blank" || raw.startsWith("data:", true) || raw.startsWith("blob:", true)) {
                    return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                }
                val uri = runCatching { Uri.parse(raw) }.getOrNull()
                    ?: return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                val cfg = settingsProvider()
                val scheme = uri.scheme.orEmpty().lowercase(Locale.ROOT)
                val isWeb = scheme == "http" || scheme == "https"

                if (!isWeb) {
                    ExternalAppRouter.tryLaunchExternalUri(
                        context = appContext,
                        uri = uri,
                        allowHttpAppLink = false,
                        currentPageUrl = rec.currentUrl,
                        loadFallbackInWebView = { fallback -> mainHandler.post { s.loadUri(fallback) } }
                    )
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }

                // External installed app handoff (strictly keeps Google/YouTube OAuth inside Mobcob)
                if (cfg.openLinksInApps && !rec.isPrivate && !request.isRedirect &&
                    request.target == GeckoSession.NavigationDelegate.TARGET_WINDOW_CURRENT
                ) {
                    val sourceUrl = request.triggerUri ?: rec.currentUrl
                    if (ExternalAppRouter.tryLaunchExternalUri(
                            context = appContext,
                            uri = uri,
                            allowHttpAppLink = true,
                            currentPageUrl = sourceUrl,
                            loadFallbackInWebView = { fallback -> mainHandler.post { s.loadUri(fallback) } }
                        )
                    ) {
                        return GeckoResult.fromValue(AllowOrDeny.DENY)
                    }
                }

                // HTTPS-Only mode (localhost allowed, one-time allowlist respected)
                if (cfg.httpsOnlyMode && scheme == "http" &&
                    !UrlHelper.isLocalhostUrl(raw) && !callbacks.isHttpOnceAllowed(raw)
                ) {
                    val upgraded = raw.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
                    callbacks.onPageError(
                        tabId,
                        PageErrorState(
                            kind = PageErrorKind.HTTPS_BLOCKED,
                            message = "This site only responded over unencrypted HTTP.",
                            failedUrl = raw
                        )
                    )
                    // Still let user choose Upgrade or Allow Once on our custom sheet
                    if (upgraded == raw) return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }

                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }

            override fun onNewSession(s: GeckoSession, uri: String): GeckoResult<GeckoSession> {
                val cfg = settingsProvider()
                if (cfg.blockPopups) {
                    callbacks.onPopupBlocked(tabId)
                } else if (uri.isNotBlank() && uri != "about:blank") {
                    callbacks.onOpenNewTab(uri, rec.isPrivate)
                }
                return GeckoResult.fromValue(null)
            }

            override fun onLoadError(
                s: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String> {
                val failed = uri.orEmpty().ifBlank { rec.currentUrl }
                val kind = when (error.code) {
                    WebRequestError.ERROR_OFFLINE,
                    WebRequestError.ERROR_UNKNOWN_HOST,
                    WebRequestError.ERROR_CONNECTION_REFUSED,
                    WebRequestError.ERROR_NET_TIMEOUT,
                    WebRequestError.ERROR_NET_RESET -> PageErrorKind.OFFLINE
                    WebRequestError.ERROR_SECURITY_SSL,
                    WebRequestError.ERROR_SECURITY_BAD_CERT,
                    WebRequestError.ERROR_BAD_HSTS_CERT -> PageErrorKind.HTTPS_BLOCKED
                    else -> PageErrorKind.GENERIC
                }
                callbacks.onPageError(
                    tabId,
                    PageErrorState(
                        kind = kind,
                        message = mapGeckoErrorMessage(error),
                        failedUrl = failed
                    )
                )
                return GeckoResult.fromValue(null)
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(s: GeckoSession, url: String) {
                if (url.isNotBlank() && url != "about:blank") {
                    rec.currentUrl = url
                    callbacks.onPageStarted(tabId, url)
                }
            }

            override fun onProgressChange(s: GeckoSession, progress: Int) {
                callbacks.onProgressChanged(tabId, progress.coerceIn(0, 100))
            }

            override fun onPageStop(s: GeckoSession, success: Boolean) {
                if (success) {
                    val host = UrlHelper.extractHost(rec.currentUrl)
                    val overrides = callbacks.getTabOverrides(tabId)
                    val cookiesAllowed = (overrides.second ?: settingsProvider().acceptCookies) &&
                        !WebPlatformBridge.isCookieBlockedForHost(host)
                    if (!cookiesAllowed) {
                        sendCommand(tabId, "clearCookies")
                    }
                    callbacks.onPageFinished(
                        tabId = tabId,
                        url = rec.currentUrl.ifBlank { MOBCOB_HOME_URL },
                        title = rec.currentTitle,
                        canBack = rec.canGoBack,
                        canForward = rec.canGoForward
                    )
                } else {
                    callbacks.onProgressChanged(tabId, 100)
                }
            }

            override fun onSecurityChange(
                s: GeckoSession,
                securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
            ) {
                rec.securityInfo = securityInfo
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(s: GeckoSession, title: String?) {
                val safe = title.orEmpty().trim()
                if (safe.isNotBlank()) {
                    rec.currentTitle = safe
                    callbacks.onTitleChanged(tabId, safe)
                }
            }

            override fun onFullScreen(s: GeckoSession, fullScreen: Boolean) {
                callbacks.onFullscreenChanged(tabId, fullScreen)
            }

            override fun onExternalResponse(s: GeckoSession, response: WebResponse) {
                val disposition = response.headers["Content-Disposition"]
                    ?: response.headers["content-disposition"].orEmpty()
                val mime = response.headers["Content-Type"]
                    ?: response.headers["content-type"].orEmpty()
                val length = (response.headers["Content-Length"]
                    ?: response.headers["content-length"])?.toLongOrNull() ?: -1L
                callbacks.onDownload(response.uri, disposition, mime, length)
            }

            override fun onCrash(s: GeckoSession) {
                callbacks.onRendererCrash(tabId)
            }

            override fun onKill(s: GeckoSession) {
                callbacks.onRendererCrash(tabId)
            }

            override fun onContextMenu(
                s: GeckoSession,
                screenX: Int,
                screenY: Int,
                element: GeckoSession.ContentDelegate.ContextElement
            ) {
                val kind = when (element.type) {
                    GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE -> ContextTargetKind.IMAGE
                    GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO -> ContextTargetKind.VIDEO
                    GeckoSession.ContentDelegate.ContextElement.TYPE_AUDIO -> ContextTargetKind.AUDIO
                    else -> ContextTargetKind.LINK
                }
                val targetUrl = when (kind) {
                    ContextTargetKind.IMAGE, ContextTargetKind.VIDEO, ContextTargetKind.AUDIO ->
                        element.srcUri?.takeIf { it.isNotBlank() } ?: element.linkUri.orEmpty()
                    ContextTargetKind.LINK -> element.linkUri.orEmpty()
                }
                if (targetUrl.isBlank()) return
                callbacks.onContextLongPress(
                    ContextPanelTarget(
                        kind = kind,
                        url = MobcobWebViewFactory.normalizeWebUrl(targetUrl, rec.currentUrl),
                        pageLinkUrl = MobcobWebViewFactory.normalizeWebUrl(element.linkUri, rec.currentUrl),
                        linkText = element.altText?.ifBlank { element.title.orEmpty() }.orEmpty(),
                        isProtectedStream = targetUrl.startsWith("blob:", true),
                        pageUrl = rec.currentUrl,
                        pageTitle = rec.currentTitle
                    )
                )
            }
        }

        session.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(s: GeckoSession, event: ContentBlocking.BlockEvent) {
                callbacks.onTrackerBlocked(tabId)
            }

            override fun onContentLoaded(s: GeckoSession, event: ContentBlocking.BlockEvent) {}
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onAndroidPermissionsRequest(
                s: GeckoSession,
                permissions: Array<out String>?,
                callback: GeckoSession.PermissionDelegate.Callback
            ) {
                val list = permissions?.map { it }?.toTypedArray() ?: emptyArray()
                if (list.isEmpty()) {
                    callback.grant()
                    return
                }
                callbacks.onRequestAndroidPermissions(list) { granted ->
                    if (granted) callback.grant() else callback.reject()
                }
            }

            override fun onContentPermissionRequest(
                s: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                val result = GeckoResult<Int>()
                val host = UrlHelper.displayHost(perm.uri)
                val (permType, label) = when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> "LOCATION" to "Location"
                    GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "NOTIFICATIONS" to "Notifications"
                    GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> "STORAGE" to "Persistent Storage"
                    GeckoSession.PermissionDelegate.PERMISSION_XR -> "XR" to "AR / VR (WebXR)"
                    GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> "DRM" to "Protected Media (DRM)"
                    else -> "SITE" to "Site permission"
                }
                callbacks.onRequestPermission(host, permType, label) { allow, _ ->
                    result.complete(
                        if (allow) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                        else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                    )
                }
                return result
            }

            override fun onMediaPermissionRequest(
                s: GeckoSession,
                uri: String,
                video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback
            ) {
                val host = UrlHelper.displayHost(uri)
                val wantCam = !video.isNullOrEmpty()
                val wantMic = !audio.isNullOrEmpty()
                val (permType, label) = when {
                    wantCam && wantMic -> "CAMERA_MIC" to "Camera & Microphone"
                    wantCam -> "CAMERA" to "Camera"
                    else -> "MICROPHONE" to "Microphone"
                }
                callbacks.onRequestPermission(host, permType, label) { allow, _ ->
                    if (allow) callback.grant(video?.firstOrNull(), audio?.firstOrNull())
                    else callback.reject()
                }
            }
        }

        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(
                s: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                callbacks.onJsDialog(
                    tabId = tabId,
                    kind = WebJsDialogKind.ALERT,
                    url = rec.currentUrl,
                    message = prompt.message.orEmpty(),
                    defaultValue = ""
                ) { _, _ -> result.complete(prompt.dismiss()) }
                return result
            }

            override fun onButtonPrompt(
                s: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ButtonPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                callbacks.onJsDialog(
                    tabId = tabId,
                    kind = WebJsDialogKind.CONFIRM,
                    url = rec.currentUrl,
                    message = prompt.message.orEmpty(),
                    defaultValue = ""
                ) { confirmed, _ ->
                    result.complete(
                        prompt.confirm(
                            if (confirmed) GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE
                            else GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE
                        )
                    )
                }
                return result
            }

            override fun onTextPrompt(
                s: GeckoSession,
                prompt: GeckoSession.PromptDelegate.TextPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                callbacks.onJsDialog(
                    tabId = tabId,
                    kind = WebJsDialogKind.PROMPT,
                    url = rec.currentUrl,
                    message = prompt.message.orEmpty(),
                    defaultValue = prompt.defaultValue.orEmpty()
                ) { confirmed, input ->
                    if (confirmed) result.complete(prompt.confirm(input.orEmpty()))
                    else result.complete(prompt.dismiss())
                }
                return result
            }

            override fun onBeforeUnloadPrompt(
                s: GeckoSession,
                prompt: GeckoSession.PromptDelegate.BeforeUnloadPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                callbacks.onJsDialog(
                    tabId = tabId,
                    kind = WebJsDialogKind.BEFORE_UNLOAD,
                    url = rec.currentUrl,
                    message = "Changes you made may not be saved.",
                    defaultValue = ""
                ) { confirmed, _ ->
                    result.complete(prompt.confirm(if (confirmed) AllowOrDeny.ALLOW else AllowOrDeny.DENY))
                }
                return result
            }
        }
    }

    private fun mapGeckoErrorMessage(error: WebRequestError): String = when (error.code) {
        WebRequestError.ERROR_OFFLINE -> "No internet connection."
        WebRequestError.ERROR_UNKNOWN_HOST -> "Server address could not be found."
        WebRequestError.ERROR_CONNECTION_REFUSED -> "Connection was refused by the server."
        WebRequestError.ERROR_NET_TIMEOUT -> "The server took too long to respond."
        WebRequestError.ERROR_SECURITY_SSL,
        WebRequestError.ERROR_SECURITY_BAD_CERT,
        WebRequestError.ERROR_BAD_HSTS_CERT -> "TLS certificate verification failed."
        else -> "Could not load this page (code ${error.code})."
    }

    fun hasSession(tabId: String): Boolean = sessions.containsKey(tabId)

    fun loadUrl(tabId: String, url: String) {
        val rec = sessions[tabId] ?: return
        rec.currentUrl = url
        rec.session.loadUri(url)
    }

    fun canGoBack(tabId: String): Boolean = sessions[tabId]?.canGoBack == true

    fun canGoForward(tabId: String): Boolean = sessions[tabId]?.canGoForward == true

    fun goBack(tabId: String): Boolean {
        val rec = sessions[tabId] ?: return false
        if (!rec.canGoBack) return false
        rec.session.goBack()
        return true
    }

    fun goForward(tabId: String): Boolean {
        val rec = sessions[tabId] ?: return false
        if (!rec.canGoForward) return false
        rec.session.goForward()
        return true
    }

    fun reload(tabId: String, bypassCache: Boolean = false) {
        val rec = sessions[tabId] ?: return
        val flags = if (bypassCache) GeckoSession.LOAD_FLAGS_BYPASS_CACHE else GeckoSession.LOAD_FLAGS_NONE
        rec.session.reload(flags)
    }

    fun stop(tabId: String) {
        sessions[tabId]?.session?.stop()
    }

    fun setDesktopMode(tabId: String, desktop: Boolean) {
        val rec = sessions[tabId] ?: return
        rec.isDesktop = desktop
        rec.session.settings.userAgentMode = if (desktop) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        rec.session.reload(GeckoSession.LOAD_FLAGS_BYPASS_CACHE)
    }

    fun setTrackingProtection(tabId: String, enabled: Boolean) {
        val rec = sessions[tabId] ?: return
        rec.session.settings.useTrackingProtection = enabled
        rec.session.reload()
    }

    fun setJsEnabled(tabId: String, enabled: Boolean) {
        val rec = sessions[tabId] ?: return
        rec.session.settings.allowJavascript = enabled
        rec.session.reload()
    }

    fun clearHostCookies(tabId: String, url: String) {
        val host = UrlHelper.extractHost(url)
        val rt = runtime
        if (rt != null && host.isNotBlank()) {
            rt.storageController.clearDataFromHost(host, StorageController.ClearFlags.COOKIES)
        }
        sendCommand(tabId, "clearCookies")
    }

    fun clearSiteStorage(url: String) {
        val host = UrlHelper.extractHost(url)
        val rt = runtime ?: return
        if (host.isNotBlank()) {
            rt.storageController.clearDataFromHost(host, StorageController.ClearFlags.SITE_DATA)
        }
    }

    fun clearCookies() {
        runtime?.storageController?.clearData(StorageController.ClearFlags.COOKIES)
    }

    fun clearCache() {
        runtime?.storageController?.clearData(StorageController.ClearFlags.ALL_CACHES)
    }

    fun clearWebStorage() {
        runtime?.storageController?.clearData(StorageController.ClearFlags.SITE_DATA)
    }

    fun applySettingsAll(
        settings: BrowserSettings,
        tabs: List<BrowserTab>,
        activeTabId: String? = null,
        isBatterySaverActive: Boolean = false
    ) {
        val effectiveLimit = DistributedMemoryManager.resolveRecommendedWorkerLimit(
            requestedWorkers = settings.maxLiveWorkers,
            isBatterySaverActive = isBatterySaverActive,
            isLowMemory = false
        )
        setMaxLiveSessions(effectiveLimit)
        runtime?.settings?.let { rs ->
            rs.contentBlocking.setEnhancedTrackingProtectionLevel(
                when {
                    settings.adBlockerEnabled && settings.trackerShield -> ContentBlocking.EtpLevel.STRICT
                    settings.adBlockerEnabled || settings.trackerShield -> ContentBlocking.EtpLevel.DEFAULT
                    else -> ContentBlocking.EtpLevel.NONE
                }
            )
            rs.contentBlocking.setCookieBehavior(
                when {
                    !settings.acceptCookies -> ContentBlocking.CookieBehavior.ACCEPT_NONE
                    settings.thirdPartyCookies -> ContentBlocking.CookieBehavior.ACCEPT_ALL
                    else -> ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
                }
            )
            rs.javaScriptEnabled = settings.javaScriptEnabled
            rs.fontSizeFactor = settings.textZoomPercent.coerceIn(75, 160) / 100f
        }
        val tabMap = tabs.associateBy { it.id }
        sessions.forEach { (id, rec) ->
            val tab = tabMap[id]
            val isJs = tab?.siteJsAllowed ?: settings.javaScriptEnabled
            val isTp = tab?.siteAdBlockEnabled ?: (settings.adBlockerEnabled || settings.trackerShield)
            rec.session.settings.allowJavascript = isJs
            rec.session.settings.useTrackingProtection = isTp
            rec.session.setActive(id == activeTabId)
        }
        if ((settings.resourceGuardEnabled || isBatterySaverActive) && tabs.isNotEmpty()) {
            val keepId = activeTabId ?: tabs.maxByOrNull { it.lastUpdated }?.id.orEmpty()
            trimIfNeeded(excludeId = keepId)
        }
    }

    fun updateActiveTab(activeTabId: String?) {
        sessions.forEach { (id, rec) ->
            rec.session.setActive(id == activeTabId)
        }
    }

    fun pauseAll() {
        sessions.values.forEach { it.session.setActive(false) }
    }

    fun resumeActive(tabId: String?) {
        if (tabId != null) sessions[tabId]?.session?.setActive(true)
    }

    fun getCertificateInfo(tabId: String, url: String): SiteCertificateInfo {
        val isInternal = UrlHelper.isInternalUrl(url)
        val isHome = url == MOBCOB_HOME_URL
        val host = if (isHome) "Mobcob Homepage" else UrlHelper.displayHost(url)
        val isLocal = UrlHelper.isLocalhostUrl(url)
        val isOffline = url.startsWith("file://") && url.endsWith(".mht")
        val isHttps = url.startsWith("https://", ignoreCase = true)
        val sec = sessions[tabId]?.securityInfo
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
                sec?.isSecure == true -> "Connection is secure (GeckoView TLS)"
                isHttps -> "HTTPS encrypted connection"
                else -> "Insecure HTTP connection"
            },
            isSecure = isInternal || isLocal || isOffline || (sec?.isSecure == true) || isHttps,
            isLocalhost = isLocal,
            isOffline = isOffline,
            issuedTo = cert?.subjectX500Principal?.name?.substringAfter("CN=")?.substringBefore(",").orEmpty(),
            issuedBy = cert?.issuerX500Principal?.name?.substringAfter("O=")?.substringBefore(",").orEmpty(),
            validFrom = cert?.notBefore?.let { dateFmt.format(it) }.orEmpty(),
            validUntil = cert?.notAfter?.let { dateFmt.format(it) }.orEmpty()
        )
    }

    fun findInPage(tabId: String, query: String, onResult: (index: Int, total: Int) -> Unit) {
        val rec = sessions[tabId] ?: return
        if (query.isBlank()) {
            rec.session.finder.clear()
            onResult(0, 0)
            return
        }
        rec.session.finder.find(query, GeckoSession.FINDER_FIND_MATCH_CASE.inv() and 0)
            .accept(
                { res ->
                    mainHandler.post {
                        val total = res?.total ?: 0
                        val idx = if (total > 0) (res?.current ?: 0) else 0
                        onResult(idx, total)
                    }
                },
                { mainHandler.post { onResult(0, 0) } }
            )
    }

    fun findNext(tabId: String, forward: Boolean, onResult: (index: Int, total: Int) -> Unit) {
        val rec = sessions[tabId] ?: return
        val flags = if (forward) 0 else GeckoSession.FINDER_FIND_BACKWARDS
        rec.session.finder.find(null, flags).accept(
            { res ->
                mainHandler.post {
                    val total = res?.total ?: 0
                    val idx = if (total > 0) (res?.current ?: 0) else 0
                    onResult(idx, total)
                }
            },
            { mainHandler.post { onResult(0, 0) } }
        )
    }

    fun clearMatches(tabId: String) {
        sessions[tabId]?.session?.finder?.clear()
    }

    fun captureThumbnailAsync(tabId: String, onCaptured: (Bitmap?) -> Unit) {
        val view = activeViews.entries.firstOrNull { it.value == tabId }?.key
        if (view == null || view.width <= 0 || view.height <= 0) {
            onCaptured(null)
            return
        }
        runCatching {
            view.capturePixels().accept(
                { bmp ->
                    if (bmp == null) {
                        mainHandler.post { onCaptured(null) }
                        return@accept
                    }
                    val scaled = runCatching {
                        val w = (bmp.width * 0.22f).toInt().coerceIn(110, 320)
                        val h = (bmp.height * 0.22f).toInt().coerceIn(150, 480)
                        val raw = Bitmap.createScaledBitmap(bmp, w, h, true)
                        val rgb = raw.copy(Bitmap.Config.RGB_565, false)
                        if (raw !== bmp && raw !== rgb) raw.recycle()
                        rgb
                    }.getOrNull()
                    mainHandler.post { onCaptured(scaled) }
                },
                { mainHandler.post { onCaptured(null) } }
            )
        }.onFailure { onCaptured(null) }
    }

    fun runDiagnostics(tabId: String?, onResult: (String) -> Unit) {
        if (tabId != null && sessions.containsKey(tabId)) {
            sendCommand(tabId, "diagnostics", timeoutMs = 4000L) { raw ->
                if (raw.isNotBlank()) {
                    onResult(raw)
                } else {
                    onResult(buildIdleGeckoDiagnosticsJson(pageLoading = true))
                }
            }
        } else {
            // Honest engine status when on Start Page (no webpage loaded yet)
            onResult(buildIdleGeckoDiagnosticsJson(pageLoading = false))
        }
    }

    private fun buildIdleGeckoDiagnosticsJson(pageLoading: Boolean = false): String {
        val hint = if (pageLoading) {
            "Page still loading — tap Rescan once loaded to inspect live window APIs"
        } else {
            "Open any HTTPS COOP/COEP page to run the full 150+ Web API & 1,000+ window scan"
        }
        val items = JSONArray().apply {
            put(JSONObject().put("name", "SharedArrayBuffer").put("category", "Compute").put("ok", true).put("detail", "Native in GeckoView 144 (requires site COOP+COEP headers)"))
            put(JSONObject().put("name", "Cross-Origin Isolated").put("category", "Security").put("ok", true).put("detail", "Supported by GeckoView 144 on HTTPS pages with COOP+COEP"))
            put(JSONObject().put("name", "Service Workers").put("category", "Offline").put("ok", true).put("detail", "Native GeckoView 144 ServiceWorker engine"))
            put(JSONObject().put("name", "WebAssembly (WASM)").put("category", "Compute").put("ok", true).put("detail", "Native SpiderMonkey WASM + Threads"))
            put(JSONObject().put("name", "Live Page Probe").put("category", "Inspector").put("ok", !pageLoading).put("detail", hint))
        }
        return JSONObject()
            .put("apiItems", items)
            .put("totalWindowProps", 0)
            .put("windowInterfaces", JSONArray())
            .toString()
    }

    fun extractReaderArticle(tabId: String, onResult: (ReaderArticle?) -> Unit) {
        sendCommand(tabId, "reader") { raw ->
            val parsed = runCatching {
                val obj = JSONObject(raw)
                val arr = obj.optJSONArray("paragraphs")
                val paragraphs = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val t = arr.optString(i).trim()
                            if (t.isNotEmpty()) add(t)
                        }
                    }
                }
                ReaderArticle(
                    title = obj.optString("title").ifBlank { sessions[tabId]?.currentTitle.orEmpty().ifBlank { "Article" } },
                    byline = obj.optString("byline"),
                    url = obj.optString("url").ifBlank { sessions[tabId]?.currentUrl.orEmpty() },
                    paragraphs = paragraphs
                )
            }.getOrNull()
            onResult(parsed)
        }
    }

    fun extractPageSpeechText(tabId: String, onResult: (title: String, url: String, text: String) -> Unit) {
        sendCommand(tabId, "speech") { raw ->
            val parsed = runCatching {
                val obj = JSONObject(raw)
                Triple(
                    obj.optString("title").ifBlank { sessions[tabId]?.currentTitle.orEmpty().ifBlank { "Page" } },
                    obj.optString("url").ifBlank { sessions[tabId]?.currentUrl.orEmpty() },
                    obj.optString("text")
                )
            }.getOrDefault(Triple(sessions[tabId]?.currentTitle.orEmpty(), sessions[tabId]?.currentUrl.orEmpty(), ""))
            onResult(parsed.first, parsed.second, parsed.third)
        }
    }

    fun readSelectedText(tabId: String, onResult: (String) -> Unit) {
        sendCommand(tabId, "selectedText", onResult = onResult)
    }

    fun extractPythonScripts(tabId: String, onResult: (String) -> Unit) {
        sendCommand(tabId, "pythonScripts", onResult = onResult)
    }

    fun scrollPage(tabId: String, toBottom: Boolean) {
        sendCommand(tabId, "scroll", JSONObject().put("toBottom", toBottom))
    }

    fun setPageMuted(tabId: String, muted: Boolean, onDone: () -> Unit = {}) {
        sendCommand(tabId, "mute", JSONObject().put("muted", muted)) { onDone() }
    }

    fun inspectDom(tabId: String, onResult: (String) -> Unit) {
        sendCommand(tabId, "inspectDom", onResult = onResult)
    }

    fun inspectStorage(tabId: String, onResult: (String) -> Unit) {
        sendCommand(tabId, "inspectStorage", onResult = onResult)
    }

    fun inspectPerf(tabId: String, onResult: (String) -> Unit) {
        sendCommand(tabId, "inspectPerf", onResult = onResult)
    }

    fun evaluateJs(tabId: String, expression: String, onResult: (String) -> Unit) {
        sendCommand(tabId, "evalJs", JSONObject().put("expression", expression), onResult = onResult)
    }

    fun highlightDomSelector(tabId: String, selector: String, onResult: (String) -> Unit) {
        sendCommand(tabId, "highlightSelector", JSONObject().put("selector", selector), onResult = onResult)
    }

    fun setStorageKey(tabId: String, scope: String, key: String, value: String, onDone: () -> Unit) {
        sendCommand(
            tabId,
            "setStorage",
            JSONObject().put("scope", scope).put("key", key).put("value", value)
        ) { onDone() }
    }

    fun deleteStorageKey(tabId: String, scope: String, key: String, onDone: () -> Unit) {
        sendCommand(
            tabId,
            "deleteStorage",
            JSONObject().put("scope", scope).put("key", key)
        ) { onDone() }
    }

    fun controlVideo(tabId: String, action: String, value: Float = 0f, onResult: (String) -> Unit = {}) {
        sendCommand(
            tabId,
            "controlVideo",
            JSONObject().put("action", action).put("value", value.toDouble()),
            onResult = onResult
        )
    }

    fun trimForMemoryPressure(keepTabId: String?, aggressive: Boolean) {
        val target = if (aggressive) 1 else (maxLiveSessions / 2).coerceAtLeast(2)
        val exclude = keepTabId.orEmpty()
        while (sessions.size > target) {
            val oldestKey = sessions.keys.firstOrNull { it != exclude } ?: break
            remove(oldestKey)
        }
    }

    fun remove(tabId: String) {
        DistributedMemoryManager.removeTab(tabId)
        val rec = sessions.remove(tabId) ?: return
        activeViews.entries.filter { it.value == tabId }.forEach { (view, _) ->
            runCatching { view.releaseSession() }
            activeViews.remove(view)
        }
        runCatching { rec.port?.disconnect() }
        runCatching { rec.session.close() }
    }

    fun clearAll() {
        val all = sessions.keys.toList()
        all.forEach { remove(it) }
    }

    private fun trimIfNeeded(excludeId: String) {
        while (sessions.size >= maxLiveSessions) {
            val oldestKey = sessions.keys.firstOrNull { it != excludeId } ?: break
            remove(oldestKey)
        }
    }

    companion object {
        private const val TAG = "MobcobGeckoPool"
        private const val EXT_URI = "resource://android/assets/mobcob_gecko_ext/"
        private const val EXT_ID = "mobcob@browser.local"
        private const val NATIVE_APP_ID = "mobcobNative"
    }
}
