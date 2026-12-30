package com.example

import android.app.SearchManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.PowerManager
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.UrlHelper
import com.example.ui.BrowserScreen
import com.example.ui.components.LocalAppWallpaperSettings
import com.example.ui.theme.MobcobBrowserTheme
import com.example.viewmodel.BrowserViewModel

class MainActivity : ComponentActivity() {

    private val browserViewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.example.engine.WebPlatformBridge.ensureServiceWorkerClient { browserViewModel.settings.value }
        if (browserViewModel.isGeckoEngine()) {
            browserViewModel.geckoPool.warmup(applicationContext, browserViewModel.settings.value)
        }
        handleIncomingIntent(intent)

        setContent {
            val settings by browserViewModel.settings.collectAsStateWithLifecycle()
            MobcobBrowserTheme(
                paletteId = settings.themePalette,
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor,
                customAccentHex = settings.customAccentHex,
                oledThemeBlack = settings.oledDarkMode
            ) {
                CompositionLocalProvider(LocalAppWallpaperSettings provides settings) {
                    BrowserScreen(viewModel = browserViewModel)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private val powerSaveReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                browserViewModel.refreshPowerSaveMode()
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                val url = intent.dataString
                if (!url.isNullOrBlank()) {
                    browserViewModel.createNewTab(url = url, switchTo = true)
                }
            }
            Intent.ACTION_SEND -> {
                val shared = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
                if (!shared.isNullOrBlank()) {
                    val urlMatch = Regex("https?://\\S+", RegexOption.IGNORE_CASE).find(shared)?.value
                    val cfg = browserViewModel.settings.value
                    val resolved = UrlHelper.resolveUserInput(
                        rawInput = urlMatch ?: shared,
                        searchEngineId = cfg.searchEngine,
                        customSearchTemplate = cfg.customSearchTemplate,
                        httpsOnly = cfg.httpsOnlyMode
                    )
                    browserViewModel.createNewTab(url = resolved, switchTo = true)
                }
            }
            Intent.ACTION_WEB_SEARCH -> {
                val query = intent.getStringExtra(SearchManager.QUERY)?.trim()
                if (!query.isNullOrBlank()) {
                    val cfg = browserViewModel.settings.value
                    val resolved = UrlHelper.resolveUserInput(
                        rawInput = query,
                        searchEngineId = cfg.searchEngine,
                        customSearchTemplate = cfg.customSearchTemplate,
                        httpsOnly = cfg.httpsOnlyMode
                    )
                    browserViewModel.createNewTab(url = resolved, switchTo = true)
                }
            }
        }
    }

    /**
     * Adds "Read Aloud" cleanly to the native Android text-selection floating toolbar
     * alongside Copy, Share, Select All, and Web Search when on a webpage.
     */
    override fun onActionModeStarted(mode: ActionMode?) {
        super.onActionModeStarted(mode)
        if (mode == null) return
        val tab = browserViewModel.activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) return
        val menu = mode.menu ?: return
        if (menu.findItem(READ_ALOUD_MENU_ID) == null) {
            val item = menu.add(Menu.NONE, READ_ALOUD_MENU_ID, 100, "Read Aloud")
            item.setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
            item.setOnMenuItemClickListener {
                browserViewModel.readSelectedTextFromActiveWebView()
                mode.finish()
                true
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        browserViewModel.onSystemTrimMemory(level)
    }

    override fun onPause() {
        super.onPause()
        runCatching { unregisterReceiver(powerSaveReceiver) }
        browserViewModel.captureActiveTabThumbnailAsync()
        browserViewModel.webViewPool.pauseAll(keepMediaAlive = false)
        browserViewModel.geckoPool.pauseAll()
    }

    override fun onResume() {
        super.onResume()
        runCatching {
            registerReceiver(powerSaveReceiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        }
        browserViewModel.refreshNetworkStatus()
        browserViewModel.refreshPowerSaveMode()
        browserViewModel.refreshDefaultBrowserState()
        browserViewModel.pruneExpiredTabs()
        browserViewModel.webViewPool.resumeActive(browserViewModel.activeTabId.value)
        if (browserViewModel.isGeckoEngine()) {
            browserViewModel.geckoPool.resumeActive(browserViewModel.activeTabId.value)
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(powerSaveReceiver) }
        if (isFinishing && browserViewModel.settings.value.wipeCookiesOnExit) {
            browserViewModel.wipeCookiesNow(showToast = false)
        }
        super.onDestroy()
    }

    private companion object {
        private const val READ_ALOUD_MENU_ID = 0x51A0D
    }
}
