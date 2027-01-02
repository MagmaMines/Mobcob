package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.data.BrowserSettings
import com.example.data.BrowserTab
import com.example.data.ReaderArticle
import com.example.data.SiteCertificateInfo
import org.json.JSONObject
import org.json.JSONTokener
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages live official Mozilla GeckoView tab sessions with configurable worker pool size,
 * native Fission process isolation, async pixel thumbnail capture, native Find-in-Page,
 * native PDF printing, and native StorageController clearing.
 */
class WebViewPool(
    private var maxLiveViews: Int = 4
) {
    private val pool = LinkedHashMap<String, GeckoSessionFactory.GeckoTabEntry>(8, 0.75f, true)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun activeCount(): Int = pool.size

    fun warmup(context: Context, settingsProvider: () -> BrowserSettings) {
        val cfg = settingsProvider()
        val rt = GeckoEngineInfo.ensureRuntime(context, cfg)
        runCatching { rt.warmUp() }
    }

    fun setMaxLiveViews(limit: Int) {
        maxLiveViews = limit.coerceIn(2, 8)
    }

    fun getOrCreate(
        context: Context,
        tabId: String,
        isPrivate: Boolean,
        isDesktop: Boolean,
        isSandboxed: Boolean,
        containerId: String,
        settingsProvider: () -> BrowserSettings,
        callbacks: GeckoSessionFactory.WebCallbacks
    ): GeckoSessionFactory.GeckoTabEntry {
        pool[tabId]?.let { existing ->
            if (!existing.isDestroyed &&
                existing.isPrivate == isPrivate &&
                existing.isSandboxed == isSandboxed &&
                existing.containerId == containerId
            ) {
                return existing
            }
            remove(tabId)
        }
        trimIfNeeded(excludeId = tabId)
        val created = GeckoSessionFactory.createSessionEntry(
            context = context,
            tabId = tabId,
            isPrivate = isPrivate,
            isDesktop = isDesktop,
            isSandboxed = isSandboxed,
            containerId = containerId,
            settingsProvider = settingsProvider,
            callbacks = callbacks
        )
        pool[tabId] = created
        return created
    }

    fun get(tabId: String): GeckoSessionFactory.GeckoTabEntry? = pool[tabId]

    fun applySettingsAll(
        settings: BrowserSettings,
        tabs: List<BrowserTab>,
        activeTabId: String? = null,
        isBatterySaverActive: Boolean = false
    ) {
        GeckoEngineInfo.applySettings(settings)
        val effectiveLimit = DistributedMemoryManager.resolveRecommendedWorkerLimit(
            requestedWorkers = settings.maxLiveWorkers,
            isBatterySaverActive = isBatterySaverActive,
            isLowMemory = false
        )
        setMaxLiveViews(effectiveLimit)
        val tabMap = tabs.associateBy { it.id }
        pool.forEach { (id, entry) ->
            val tab = tabMap[id]
            GeckoSessionFactory.applySessionSettings(
                entry = entry,
                settings = settings,
                isDesktop = tab?.isDesktopMode == true,
                siteJsAllowed = tab?.siteJsAllowed,
                siteCookiesAllowed = tab?.siteCookiesAllowed,
                isBatterySaverActive = isBatterySaverActive
            )
            updatePriority(entry, isActive = id == activeTabId)
        }
        if ((settings.resourceGuardEnabled || isBatterySaverActive) && tabs.isNotEmpty()) {
            val keepId = activeTabId ?: tabs.maxByOrNull { it.lastUpdated }?.id.orEmpty()
            trimIfNeeded(excludeId = keepId)
        }
    }

    fun updateActivePriority(activeTabId: String?) {
        pool.forEach { (id, entry) ->
            updatePriority(entry, isActive = id == activeTabId)
        }
    }

    private fun updatePriority(entry: GeckoSessionFactory.GeckoTabEntry, isActive: Boolean) {
        if (entry.isDestroyed) return
        runCatching {
            entry.session.setActive(isActive)
            entry.session.setPriorityHint(
                if (isActive) GeckoSession.PRIORITY_HIGH else GeckoSession.PRIORITY_DEFAULT
            )
        }
    }

    fun trimForMemoryPressure(keepTabId: String?, aggressive: Boolean) {
        val target = if (aggressive) 1 else (maxLiveViews / 2).coerceAtLeast(2)
        val exclude = keepTabId.orEmpty()
        while (pool.size > target) {
            val oldestKey = pool.keys.firstOrNull { it != exclude } ?: break
            pool.remove(oldestKey)?.let {
                DistributedMemoryManager.removeTab(oldestKey)
                GeckoSessionFactory.clearTabPageUrl(oldestKey)
                destroyEntry(it)
            }
        }
    }

    fun getCertificateInfo(tabId: String, url: String): SiteCertificateInfo {
        return GeckoSessionFactory.readCertificateInfo(pool[tabId], url)
    }

    fun captureThumbnail(tabId: String): Bitmap? = null

    fun captureThumbnailAsync(tabId: String, onCaptured: (Bitmap?) -> Unit) {
        val view = pool[tabId]?.attachedViewRef?.get()
        if (view == null || view.width <= 0 || view.height <= 0) {
            onCaptured(null)
            return
        }
        runCatching {
            view.capturePixels().accept(
                { bmp ->
                    val scaled = if (bmp != null && bmp.width > 320) {
                        val h = (bmp.height * (320f / bmp.width)).toInt().coerceAtLeast(150)
                        Bitmap.createScaledBitmap(bmp, 320, h, true)
                    } else bmp
                    mainHandler.post { onCaptured(scaled) }
                },
                { _ -> mainHandler.post { onCaptured(null) } }
            )
        }.onFailure { onCaptured(null) }
    }

    fun saveWebArchive(tabId: String, targetFile: File, onComplete: (String?) -> Unit) {
        val entry = pool[tabId]
        if (entry == null || entry.isDestroyed) {
            onComplete(null)
            return
        }
        val pdfTarget = File(
            targetFile.parentFile?.also { it.mkdirs() },
            targetFile.nameWithoutExtension + ".pdf"
        )
        runCatching {
            entry.session.saveAsPdf().accept(
                { stream ->
                    if (stream == null) {
                        mainHandler.post { onComplete(null) }
                        return@accept
                    }
                    Thread {
                        val ok = runCatching {
                            stream.use { input ->
                                FileOutputStream(pdfTarget).use { out -> input.copyTo(out) }
                            }
                            true
                        }.getOrDefault(false)
                        mainHandler.post { onComplete(if (ok) pdfTarget.absolutePath else null) }
                    }.start()
                },
                { _ -> mainHandler.post { onComplete(null) } }
            )
        }.onFailure { onComplete(null) }
    }

    fun remove(tabId: String) {
        DistributedMemoryManager.removeTab(tabId)
        GeckoSessionFactory.clearTabPageUrl(tabId)
        pool.remove(tabId)?.let { destroyEntry(it) }
    }

    fun clearAll() {
        val all = pool.values.toList()
        pool.clear()
        GeckoSessionFactory.clearAllTabPageUrls()
        all.forEach { destroyEntry(it) }
    }

    fun clearCookies() {
        GeckoEngineInfo.clearData(StorageController.ClearFlags.COOKIES)
        GeckoEngineInfo.clearAllContainerContexts()
    }

    fun clearCacheAndFormData() {
        GeckoEngineInfo.clearData(StorageController.ClearFlags.ALL_CACHES)
    }

    fun clearWebStorage() {
        GeckoEngineInfo.clearData(StorageController.ClearFlags.SITE_DATA)
        GeckoEngineInfo.clearAllContainerContexts()
    }

    fun clearSiteStorage(origin: String) {
        GeckoEngineInfo.clearSiteStorage(origin)
    }

    fun clearPrivateProfile() {
        // GeckoView automatically discards private mode session storage when private sessions close.
    }

    fun clearSandboxProfile() {
        GeckoEngineInfo.clearContext(GeckoEngineInfo.CONTEXT_SANDBOX)
    }

    private fun trimIfNeeded(excludeId: String) {
        while (pool.size >= maxLiveViews) {
            val oldestKey = pool.keys.firstOrNull { it != excludeId } ?: break
            pool.remove(oldestKey)?.let {
                GeckoSessionFactory.clearTabPageUrl(oldestKey)
                destroyEntry(it)
            }
        }
    }

    private fun destroyEntry(entry: GeckoSessionFactory.GeckoTabEntry) {
        entry.isDestroyed = true
        entry.bridgePort = null
        entry.framePorts.clear()
        entry.pendingEvals.values.forEach { runCatching { it("") } }
        entry.pendingEvals.clear()
        runCatching {
            val v = entry.attachedViewRef?.get()
            if (v?.session === entry.session) {
                v.releaseSession()
            }
        }
        entry.attachedViewRef = null
        runCatching { entry.session.close() }
    }

    fun pauseAll(keepMediaAlive: Boolean = false) {
        if (keepMediaAlive) return
        pool.values.forEach {
            if (!it.isDestroyed) runCatching { it.session.setActive(false) }
        }
    }

    fun resumeActive(tabId: String?) {
        tabId?.let { id ->
            pool[id]?.let { entry ->
                if (!entry.isDestroyed) runCatching { entry.session.setActive(true) }
            }
        }
    }

    fun findInPage(tabId: String, query: String, onResult: (current: Int, total: Int) -> Unit) {
        val entry = pool[tabId] ?: return onResult(0, 0)
        if (entry.isDestroyed || query.isBlank()) {
            runCatching { entry.session.finder.clear() }
            return onResult(0, 0)
        }
        runCatching {
            entry.session.finder.find(query, GeckoSession.FINDER_FIND_FORWARD).accept(
                { res -> mainHandler.post { onResult(res?.current ?: 0, res?.total ?: 0) } },
                { _ -> mainHandler.post { onResult(0, 0) } }
            )
        }
    }

    fun findNext(tabId: String, query: String, forward: Boolean, onResult: (current: Int, total: Int) -> Unit) {
        val entry = pool[tabId] ?: return onResult(0, 0)
        if (entry.isDestroyed || query.isBlank()) return onResult(0, 0)
        val flags = if (forward) GeckoSession.FINDER_FIND_FORWARD else GeckoSession.FINDER_FIND_BACKWARDS
        runCatching {
            entry.session.finder.find(query, flags).accept(
                { res -> mainHandler.post { onResult(res?.current ?: 0, res?.total ?: 0) } },
                { _ -> mainHandler.post { onResult(0, 0) } }
            )
        }
    }

    fun clearMatches(tabId: String) {
        pool[tabId]?.let { if (!it.isDestroyed) runCatching { it.session.finder.clear() } }
    }

    fun runDiagnostics(tabId: String?, context: Context, onResult: (String) -> Unit) {
        val existing = tabId?.let { pool[it] }
        if (existing != null && !existing.isDestroyed && existing.currentUrl.startsWith("http", ignoreCase = true)) {
            GeckoSessionFactory.evalViaBridge(existing, MobcobWebScripts.DIAGNOSTICS_JS) { raw ->
                onResult(raw.ifBlank { "[]" })
            }
            return
        }
        // Probe a fresh real GeckoView session on about:blank via our built-in bridge extension
        val rt = GeckoEngineInfo.ensureRuntime(context)
        val done = AtomicBoolean(false)
        val probe = GeckoSession(
            GeckoSessionSettings.Builder()
                .allowJavascript(true)
                .usePrivateMode(true)
                .build()
        )
        fun finish(payload: String) {
            if (!done.compareAndSet(false, true)) return
            mainHandler.post {
                runCatching { probe.close() }
                onResult(payload)
            }
        }
        GeckoEngineInfo.onBridgeExtensionReady { ext ->
            mainHandler.post {
                if (done.get()) return@post
                runCatching {
                    probe.webExtensionController.setMessageDelegate(
                        ext,
                        object : WebExtension.MessageDelegate {
                            override fun onConnect(port: WebExtension.Port) {
                                port.setDelegate(object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, p: WebExtension.Port) {
                                        val obj = message as? JSONObject ?: return
                                        if (obj.optString("type") == "evalResult") {
                                            finish(obj.optString("result", "[]"))
                                        }
                                    }
                                })
                                val evalMsg = JSONObject().apply {
                                    put("type", "eval")
                                    put("id", 1)
                                    put("code", MobcobWebScripts.DIAGNOSTICS_JS)
                                }
                                runCatching { port.postMessage(evalMsg) }
                            }
                        },
                        GeckoEngineInfo.MESSAGE_APP_NAME
                    )
                    probe.open(rt)
                    probe.loadUri("about:blank")
                }.onFailure { finish("[]") }
            }
        }
        mainHandler.postDelayed({ finish("[]") }, 5_000L)
    }

    fun extractPythonScripts(tabId: String, onResult: (String) -> Unit) {
        val entry = pool[tabId] ?: return onResult("")
        GeckoSessionFactory.evalViaBridge(entry, MobcobWebScripts.EXTRACT_PYTHON_SCRIPTS_JS) { raw ->
            onResult(GeckoSessionFactory.unwrapJsonString(raw))
        }
    }

    fun extractReaderArticle(tabId: String, onResult: (ReaderArticle?) -> Unit) {
        val entry = pool[tabId] ?: return onResult(null)
        GeckoSessionFactory.evalViaBridge(entry, MobcobWebScripts.EXTRACT_READER_ARTICLE_JS) { raw ->
            if (raw.isBlank() || raw == "null") {
                onResult(null)
                return@evalViaBridge
            }
            val parsed = runCatching {
                val obj = JSONObject(GeckoSessionFactory.unwrapJsonString(raw))
                val arr = obj.optJSONArray("paragraphs")
                val paragraphs = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val text = arr.optString(i).trim()
                            if (text.isNotEmpty()) add(text)
                        }
                    }
                }
                ReaderArticle(
                    title = obj.optString("title").ifBlank { entry.currentTitle.ifBlank { "Article" } },
                    byline = obj.optString("byline"),
                    url = obj.optString("url").ifBlank { entry.currentUrl },
                    paragraphs = paragraphs
                )
            }.getOrNull()
            onResult(parsed)
        }
    }

    fun extractPageSpeechText(tabId: String, onResult: (title: String, url: String, text: String) -> Unit) {
        val entry = pool[tabId] ?: return onResult("", "", "")
        GeckoSessionFactory.evalViaBridge(entry, MobcobWebScripts.EXTRACT_PAGE_SPEECH_JS) { raw ->
            if (raw.isBlank() || raw == "null") {
                onResult(entry.currentTitle.ifBlank { "Page" }, entry.currentUrl, "")
                return@evalViaBridge
            }
            val parsed = runCatching {
                val obj = JSONObject(GeckoSessionFactory.unwrapJsonString(raw))
                Triple(
                    obj.optString("title").ifBlank { entry.currentTitle.ifBlank { "Page" } },
                    obj.optString("url").ifBlank { entry.currentUrl },
                    obj.optString("text")
                )
            }.getOrDefault(Triple(entry.currentTitle.ifBlank { "Page" }, entry.currentUrl, ""))
            onResult(parsed.first, parsed.second, parsed.third)
        }
    }

    fun inspectDom(tabId: String, onResult: (String) -> Unit) {
        val entry = pool[tabId] ?: return onResult("[]")
        GeckoSessionFactory.evalViaBridge(entry, MobcobWebScripts.INSPECT_DOM_JS) { onResult(it.ifBlank { "[]" }) }
    }

    fun inspectStorage(tabId: String, onResult: (String) -> Unit) {
        val entry = pool[tabId] ?: return onResult("[]")
        GeckoSessionFactory.evalViaBridge(entry, MobcobWebScripts.INSPECT_STORAGE_JS) { onResult(it.ifBlank { "[]" }) }
    }

    fun inspectPerf(tabId: String, onResult: (String) -> Unit) {
        val entry = pool[tabId] ?: return onResult("{}")
        GeckoSessionFactory.evalViaBridge(entry, MobcobWebScripts.INSPECT_PERF_JS) { onResult(it.ifBlank { "{}" }) }
    }

    fun evaluateJs(tabId: String, expression: String, onResult: (String) -> Unit) {
        val entry = pool[tabId] ?: return onResult("No active webpage tab")
        val wrapped = "(function(){ try { var r = eval(${JSONObject.quote(expression)}); return r === undefined ? 'undefined' : (typeof r === 'object' ? JSON.stringify(r) : String(r)); } catch(e){ return 'Error: ' + e.message; } })()"
        GeckoSessionFactory.evalViaBridge(entry, wrapped) { raw ->
            val clean = if (raw.isNotBlank() && raw != "null") {
                runCatching { JSONTokener(raw).nextValue().toString() }.getOrDefault(raw)
            } else "null"
            onResult(clean)
        }
    }

    fun getSelectedText(tabId: String, onResult: (String) -> Unit) {
        val entry = pool[tabId] ?: return onResult("")
        val cached = entry.lastSelectionText.trim()
        if (cached.isNotBlank()) {
            onResult(cached)
            return
        }
        GeckoSessionFactory.evalViaBridge(entry, "String(window.getSelection ? window.getSelection().toString() : '').trim()") { raw ->
            onResult(GeckoSessionFactory.unwrapJsonString(raw).trim())
        }
    }

    fun highlightDomSelector(tabId: String, selector: String, onResult: (String) -> Unit) {
        val entry = pool[tabId] ?: return onResult("No webpage open")
        GeckoSessionFactory.evalViaBridge(entry, MobcobWebScripts.buildHighlightSelectorJs(selector)) { raw ->
            onResult(GeckoSessionFactory.unwrapJsonString(raw).ifBlank { "Done" })
        }
    }

    fun setStorageKey(tabId: String, scope: String, key: String, value: String, onDone: () -> Unit) {
        val entry = pool[tabId] ?: return onDone()
        val kq = JSONObject.quote(key)
        val vq = JSONObject.quote(value)
        val js = when (scope) {
            "SESSION" -> "try{sessionStorage.setItem($kq,$vq);}catch(e){}"
            "COOKIE" -> "try{document.cookie=$kq+'='+encodeURIComponent($vq)+';path=/';}catch(e){}"
            else -> "try{localStorage.setItem($kq,$vq);}catch(e){}"
        }
        GeckoSessionFactory.evalViaBridge(entry, js) { onDone() }
    }

    fun deleteStorageKey(tabId: String, scope: String, key: String, onDone: () -> Unit) {
        val entry = pool[tabId] ?: return onDone()
        val kq = JSONObject.quote(key)
        val js = when (scope) {
            "SESSION" -> "try{sessionStorage.removeItem($kq);}catch(e){}"
            "COOKIE" -> "try{document.cookie=$kq+'=;expires=Thu, 01 Jan 1970 00:00:00 GMT;path=/';}catch(e){}"
            else -> "try{localStorage.removeItem($kq);}catch(e){}"
        }
        GeckoSessionFactory.evalViaBridge(entry, js) { onDone() }
    }

    fun controlVideo(tabId: String, action: String, value: Float = 0f, onResult: (String) -> Unit = {}) {
        val entry = pool[tabId] ?: return onResult("NO_VIDEO")
        GeckoSessionFactory.evalViaBridge(entry, MobcobWebScripts.buildVideoControlJs(action, value)) { raw ->
            onResult(GeckoSessionFactory.unwrapJsonString(raw).ifBlank { "OK" })
        }
    }

    fun fetchBlobForDownload(tabId: String, blobUrl: String, fileName: String, mimeType: String): Boolean {
        val entry = pool[tabId] ?: return false
        return GeckoSessionFactory.fetchBlobViaBridge(entry, blobUrl, fileName, mimeType)
    }

    fun printActivePage(context: Context, tabId: String, jobName: String): Boolean {
        val entry = pool[tabId] ?: return false
        if (entry.isDestroyed) return false
        return runCatching {
            entry.session.saveAsPdf().accept(
                { stream ->
                    if (stream != null) {
                        mainHandler.post { printPdfStream(context, stream, jobName) }
                    }
                },
                { _ -> }
            )
            true
        }.getOrDefault(false)
    }

    fun printPdfStream(context: Context, pdfStream: InputStream, jobName: String) {
        runCatching {
            val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
            val safeJob = jobName.ifBlank { "Mobcob Page" }.take(60)
            val tempFile = File(context.cacheDir, "mobcob_print_${System.currentTimeMillis()}.pdf")
            pdfStream.use { input ->
                FileOutputStream(tempFile).use { out -> input.copyTo(out) }
            }
            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: android.os.CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: android.os.Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("$safeJob.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: android.os.ParcelFileDescriptor?,
                    cancellationSignal: android.os.CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    if (destination == null) {
                        callback?.onWriteFailed("No destination")
                        return
                    }
                    runCatching {
                        tempFile.inputStream().use { inp ->
                            FileOutputStream(destination.fileDescriptor).use { out -> inp.copyTo(out) }
                        }
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }.onFailure { err ->
                        callback?.onWriteFailed(err.message)
                    }
                }

                override fun onFinish() {
                    runCatching { tempFile.delete() }
                }
            }
            pm.print(safeJob, adapter, PrintAttributes.Builder().build())
        }
    }

    fun setPageMuted(tabId: String, muted: Boolean, onDone: () -> Unit = {}) {
        val entry = pool[tabId] ?: return onDone()
        val media = entry.activeMediaSession
        if (media != null) {
            runCatching { media.muteAudio(muted) }
        }
        GeckoSessionFactory.evalViaBridge(entry, MobcobWebScripts.buildSetPageMuteJs(muted)) { onDone() }
    }

    fun scrollPage(tabId: String, toBottom: Boolean) {
        val entry = pool[tabId] ?: return
        GeckoSessionFactory.evalViaBridge(entry, MobcobWebScripts.buildScrollJs(toBottom)) {}
    }
}
