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
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
        runCatching {
            browserViewModel.webViewPool.warmup(applicationContext) { browserViewModel.settings.value }
        }.onFailure { err ->
            android.util.Log.w("MobcobGecko", "Warmup deferred: ${err.message}")
        }
        handleIncomingIntent(intent)

        setContent {
            val settings by browserViewModel.settings.collectAsStateWithLifecycle()
            val tabs by browserViewModel.tabs.collectAsStateWithLifecycle()
            val activeTabId by browserViewModel.activeTabId.collectAsStateWithLifecycle()
            val isPrivateVisible = tabs.firstOrNull { it.id == activeTabId }?.isPrivate == true
            LaunchedEffect(isPrivateVisible, settings.blockPrivateScreenshots) {
                if (isPrivateVisible && settings.blockPrivateScreenshots) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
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
                    browserViewModel.searchWebFor(query, inNewTab = true)
                }
            }
            Intent.ACTION_PROCESS_TEXT -> {
                val selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()
                if (!selected.isNullOrBlank()) {
                    browserViewModel.searchWebFor(selected, inNewTab = true)
                }
            }
        }
    }

    /**
     * Adds "Search Web" (using active browser search engine) and "Read Aloud" cleanly
     * to the native Android text-selection floating toolbar alongside Copy, Share, and Select All.
     */
    override fun onActionModeStarted(mode: ActionMode?) {
        super.onActionModeStarted(mode)
        if (mode == null) return
        val tab = browserViewModel.activeTab()
        if (UrlHelper.isInternalUrl(tab.url)) return
        val menu = mode.menu ?: return
        if (menu.findItem(SEARCH_WEB_MENU_ID) == null) {
            val searchItem = menu.add(Menu.NONE, SEARCH_WEB_MENU_ID, 99, "Search Web")
            searchItem.setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
            searchItem.setOnMenuItemClickListener {
                browserViewModel.searchSelectedTextFromActiveWebView()
                mode.finish()
                true
            }
        }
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
    }

    override fun onResume() {
        super.onResume()
        runCatching {
            androidx.core.content.ContextCompat.registerReceiver(
                this,
                powerSaveReceiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        browserViewModel.refreshNetworkStatus()
        browserViewModel.refreshPowerSaveMode()
        browserViewModel.refreshDefaultBrowserState()
        browserViewModel.pruneExpiredTabs()
        browserViewModel.webViewPool.resumeActive(browserViewModel.activeTabId.value)
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(powerSaveReceiver) }
        if (isFinishing && browserViewModel.settings.value.wipeCookiesOnExit) {
            browserViewModel.wipeCookiesNow(showToast = false)
        }
        super.onDestroy()
    }

    private companion object {
        private const val SEARCH_WEB_MENU_ID = 0x51A0C
        private const val READ_ALOUD_MENU_ID = 0x51A0D
    }
}
