package com.example

import android.content.Intent
import android.os.Bundle
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.UrlHelper
import com.example.ui.BrowserScreen
import com.example.ui.theme.MobcobBrowserTheme
import com.example.viewmodel.BrowserViewModel

class MainActivity : ComponentActivity() {

    private val browserViewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
                BrowserScreen(viewModel = browserViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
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

    override fun onPause() {
        super.onPause()
        browserViewModel.captureActiveTabThumbnail()
        browserViewModel.webViewPool.pauseAll(keepMediaAlive = false)
    }

    override fun onResume() {
        super.onResume()
        browserViewModel.refreshNetworkStatus()
        browserViewModel.pruneExpiredTabs()
        browserViewModel.webViewPool.resumeActive(browserViewModel.activeTabId.value)
    }

    override fun onDestroy() {
        if (isFinishing && browserViewModel.settings.value.wipeCookiesOnExit) {
            browserViewModel.wipeCookiesNow(showToast = false)
        }
        super.onDestroy()
    }

    private companion object {
        private const val READ_ALOUD_MENU_ID = 0x51A0D
    }
}
