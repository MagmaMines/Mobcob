package com.example.data

import android.graphics.Bitmap
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class ThemePalette(val id: String, val label: String, val previewHex: Long, val accentHex: Long) {
    ALPINE("ALPINE", "Alpine", 0xFF1D4ED8, 0xFF0F766E),
    OBSIDIAN("OBSIDIAN", "Obsidian", 0xFF0D1422, 0xFF38BDF8),
    TERRACOTTA("TERRACOTTA", "Terracotta", 0xFF9A3412, 0xFF57534E),
    BOTANICAL("BOTANICAL", "Botanical", 0xFF15614B, 0xFF3F6212),
    IMPERIAL("IMPERIAL", "Imperial", 0xFF4338CA, 0xFF0F766E)
}

val CURATED_ACCENT_COLORS = listOf(
    0xFF1D4ED8L, // Cobalt
    0xFF0284C7L, // Sky
    0xFF0F766EL, // Teal
    0xFF15803DL, // Forest
    0xFF4338CAL, // Indigo
    0xFF6D28D9L, // Violet
    0xFFBE185DL, // Berry
    0xFFB45309L, // Amber
    0xFF9A3412L, // Sienna
    0xFF334155L, // Slate
    0xFFDC2626L, // Crimson
    0xFF0D9488L  // Emerald
)

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("SYSTEM", "System"),
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark")
}

enum class SearchEngine(val id: String, val label: String, val queryTemplate: String) {
    GOOGLE("GOOGLE", "Google", "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("DUCKDUCKGO", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    BRAVE("BRAVE", "Brave Search", "https://search.brave.com/search?q=%s"),
    STARTPAGE("STARTPAGE", "Startpage", "https://www.startpage.com/sp/search?query=%s"),
    BING("BING", "Bing", "https://www.bing.com/search?q=%s"),
    CUSTOM("CUSTOM", "Custom", "https://duckduckgo.com/?q=%s")
}

enum class ToolbarPosition(val id: String, val label: String) {
    TOP("TOP", "Top bar"),
    BOTTOM("BOTTOM", "Bottom bar")
}

enum class JsPolicy(val id: String, val label: String, val description: String) {
    ON_REQUEST("ON_REQUEST", "On request", "Ask or allow per site (recommended)"),
    ALLOW_ALL("ALLOW_ALL", "Allow all", "Run JavaScript on every website"),
    BLOCK_ALL("BLOCK_ALL", "Block all", "Strict static mode for maximum privacy")
}

enum class TabAutoDelete(val id: String, val label: String, val durationMillis: Long?) {
    NEVER("NEVER", "Never", null),
    ONE_HOUR("1H", "After 1 hour", 3_600_000L),
    ONE_DAY("24H", "After 1 day", 86_400_000L),
    SEVEN_DAYS("7D", "After 7 days", 604_800_000L),
    THIRTY_DAYS("30D", "After 30 days", 2_592_000_000L)
}

enum class HomepageWallpaper(val id: String, val label: String) {
    NONE("NONE", "Clean"),
    AURORA("AURORA", "Aurora"),
    ALPINE("ALPINE", "Alpine"),
    OBSIDIAN("OBSIDIAN", "Glass"),
    CUSTOM_IMAGE("CUSTOM_IMAGE", "Photo"),
    CUSTOM_VIDEO("CUSTOM_VIDEO", "Video")
}

data class PageAudioState(
    val isVisible: Boolean = false,
    val isLoading: Boolean = false,
    val isSpeaking: Boolean = false,
    val isSavingAudio: Boolean = false,
    val title: String = "",
    val url: String = "",
    val text: String = "",
    val speed: Float = 1.0f,
    val statusNote: String = ""
)

data class WebMediaState(
    val hasMedia: Boolean = false,
    val isDismissed: Boolean = false,
    val isPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val isVideo: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val currentTimeSec: Float = 0f,
    val durationSec: Float = 0f,
    val playbackRate: Float = 1.0f
)

enum class PageErrorKind {
    NONE,
    NOT_FOUND_404,
    OFFLINE,
    HTTPS_BLOCKED,
    RENDERER_CRASH,
    GENERIC
}

data class PageErrorState(
    val kind: PageErrorKind = PageErrorKind.NONE,
    val message: String = "",
    val failedUrl: String = "",
    val httpCode: Int = 0
)

data class SiteCertificateInfo(
    val host: String,
    val url: String,
    val connectionLabel: String,
    val isSecure: Boolean,
    val isLocalhost: Boolean,
    val isOffline: Boolean,
    val issuedTo: String = "",
    val issuedBy: String = "",
    val validFrom: String = "",
    val validUntil: String = ""
)

enum class ContextTargetKind {
    LINK,
    BUTTON,
    IMAGE,
    VIDEO,
    AUDIO
}

data class ContextPanelTarget(
    val kind: ContextTargetKind,
    val url: String,
    val pageLinkUrl: String = "",
    val linkText: String = "",
    val isProtectedStream: Boolean = false,
    val cssSelector: String = "",
    val elementTag: String = "",
    val pageUrl: String = "",
    val pageTitle: String = ""
)

const val MOBCOB_HOME_URL = "mobcob://home"
const val MOBCOB_PYTHON_URL = "mobcob://python"
const val MOBCOB_DIAGNOSTICS_URL = "mobcob://diagnostics"
const val MOBCOB_DOCS_URL = "mobcob://docs"

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val url: String = MOBCOB_HOME_URL,
    val title: String = "Start Page",
    val isPrivate: Boolean = false,
    val isPinned: Boolean = false,
    val isDesktopMode: Boolean = false,
    val groupName: String = "General",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val lastUpdated: Long = System.currentTimeMillis(),
    val thumbnail: Bitmap? = null,
    val blockedCount: Int = 0,
    val isOfflineArchive: Boolean = false,
    val errorState: PageErrorState = PageErrorState(),
    val siteJsAllowed: Boolean? = null,
    val siteCookiesAllowed: Boolean? = null,
    val siteAdBlockEnabled: Boolean? = null,
    val isMuted: Boolean = false
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val folder: String = "General",
    val isPinned: Boolean = false,
    val isLocked: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val url: String,
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val downloadManagerId: Long = -1L,
    val status: String = "Queued",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "offline_archives")
data class OfflineArchiveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val filePath: String,
    val sizeBytes: Long = 0L,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "site_permissions")
data class SitePermissionEntity(
    @PrimaryKey val key: String,
    val host: String,
    val permissionType: String,
    val granted: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_passwords")
data class SavedPasswordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val siteName: String,
    val siteUrl: String,
    val username: String,
    val encryptedPassword: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "browser_accounts")
data class BrowserAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val email: String = "",
    val avatarColorHex: Long = 0xFF1D4ED8L,
    val themePaletteId: String = ThemePalette.ALPINE.id,
    val createdAt: Long = System.currentTimeMillis()
)

data class ReaderArticle(
    val title: String,
    val byline: String,
    val url: String,
    val paragraphs: List<String>
)

data class BrowserSettings(
    val themePalette: String = ThemePalette.ALPINE.id,
    val themeMode: String = ThemeMode.SYSTEM.id,
    val dynamicColor: Boolean = false,
    val customAccentHex: Long = 0L, // 0L = use palette default
    val searchEngine: String = SearchEngine.DUCKDUCKGO.id,
    val customSearchName: String = "My Search",
    val customSearchTemplate: String = "https://duckduckgo.com/?q=%s",
    val searchSuggestionsEnabled: Boolean = true,
    val bookmarkSuggestionsEnabled: Boolean = true,
    val historySuggestionsEnabled: Boolean = true,
    val toolbarPosition: String = ToolbarPosition.BOTTOM.id,
    val compactToolbar: Boolean = false,
    val showTabStripOnCompact: Boolean = false,
    val javaScriptEnabled: Boolean = true,
    val jsPolicy: String = JsPolicy.ALLOW_ALL.id,
    val acceptCookies: Boolean = true, // First-party session cookies on so sites like YouTube load; third-party stays blocked
    val thirdPartyCookies: Boolean = false,
    val httpsOnlyMode: Boolean = true, // HTTPS-Only by default (localhost allowed)
    val doNotTrack: Boolean = true,
    val blockPopups: Boolean = true,
    val blockAutoplay: Boolean = true,
    val webrtcPrivacyMode: Boolean = true,
    val adBlockerEnabled: Boolean = true,
    val smartViewportLoading: Boolean = true,
    val trackerShield: Boolean = true,
    val offlineFirstMode: Boolean = false,
    val desktopModeDefault: Boolean = false,
    val textZoomPercent: Int = 100,
    val algorithmDarkening: Boolean = false, // Off by default so logos and light backgrounds keep original colors
    val maxLiveWorkers: Int = 4,
    val resourceGuardEnabled: Boolean = true,
    val downloadNotifications: Boolean = true,
    val tabAutoDeleteId: String = TabAutoDelete.NEVER.id,
    val historyLockEnabled: Boolean = false,
    val historyPinHash: String = "",
    val activeAccountId: Long = 1L,
    val homepageWallpaper: String = HomepageWallpaper.AURORA.id,
    val customWallpaperPath: String = "",
    val wallpaperVideoAutoplay: Boolean = true,
    val wallpaperCropScale: Float = 1.0f,
    val wallpaperCropOffsetX: Float = 0f,
    val wallpaperCropOffsetY: Float = 0f,
    val wallpaperDimAlpha: Float = 0.28f,
    val offscreenPreRaster: Boolean = true,
    val dnsPreconnect: Boolean = true,
    val liteDataSaver: Boolean = false,
    val encryptHistoryAtRest: Boolean = true,
    val wipeCookiesOnExit: Boolean = false,
    val stripTrackingOnCopy: Boolean = true,
    val oledDarkMode: Boolean = false,
    val blockThirdPartyScripts: Boolean = false,
    val grayscaleMode: Boolean = false,
    val linkClickPanelEnabled: Boolean = false
)

enum class WebJsDialogKind { ALERT, CONFIRM, PROMPT, BEFORE_UNLOAD }

data class WebJsDialogState(
    val id: Long = System.nanoTime(),
    val tabId: String,
    val kind: WebJsDialogKind,
    val originHost: String,
    val message: String,
    val defaultValue: String = ""
)

data class WebSelectOption(
    val index: Int,
    val label: String,
    val group: String = "",
    val selected: Boolean = false,
    val disabled: Boolean = false
)

data class WebSelectPickerState(
    val token: String,
    val tabId: String,
    val title: String,
    val host: String,
    val options: List<WebSelectOption>
)

data class WebInputFocusState(
    val isFocused: Boolean = false,
    val tabId: String = "",
    val inputType: String = "text",
    val fieldLabel: String = "",
    val hasPrev: Boolean = false,
    val hasNext: Boolean = false
)

data class PendingDownloadWarning(
    val url: String,
    val fileName: String,
    val mimeType: String,
    val contentDisposition: String,
    val contentLength: Long,
    val assessment: com.example.engine.SecurityAssessment
)

data class ApiDiagnosticItem(
    val name: String,
    val category: String,
    val supported: Boolean,
    val detail: String
)

data class WindowInterfaceEntry(
    val name: String,
    val kind: String, // "Constructor", "Object", "Function", "Property"
    val category: String
)

data class WebApiDiagnosticsReport(
    val apiItems: List<ApiDiagnosticItem> = emptyList(),
    val windowInterfaces: List<WindowInterfaceEntry> = emptyList(),
    val totalWindowProps: Int = 0
)

data class PendingPermissionPrompt(
    val host: String,
    val permissionType: String,
    val label: String,
    val onDecision: (allow: Boolean, remember: Boolean) -> Unit
)

data class OmniboxSuggestion(
    val title: String,
    val url: String,
    val subtitle: String,
    val type: String // "SEARCH", "LIVE", "URL", "BOOKMARK", "HISTORY", "INTERNAL"
)

sealed interface ActiveOverlay {
    data object None : ActiveOverlay
    data object Tabs : ActiveOverlay
    data object Bookmarks : ActiveOverlay
    data object History : ActiveOverlay
    data object DownloadsOffline : ActiveOverlay
    data object PythonLab : ActiveOverlay
    data object Diagnostics : ActiveOverlay
    data object Docs : ActiveOverlay
    data object Settings : ActiveOverlay
    data object Menu : ActiveOverlay
    data object About : ActiveOverlay
    data object SiteInfo : ActiveOverlay
    data object Passwords : ActiveOverlay
    data object Accounts : ActiveOverlay
    data object Reader : ActiveOverlay
    data object Licenses : ActiveOverlay
    data object DevTools : ActiveOverlay
}

data class ConsoleLogEntry(
    val id: Long = System.nanoTime(),
    val level: String, // "LOG", "INFO", "WARN", "ERROR", "EVAL"
    val message: String,
    val source: String = "",
    val lineNumber: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

data class DomNodeSnapshot(
    val tag: String,
    val id: String = "",
    val className: String = "",
    val textPreview: String = "",
    val selector: String = "",
    val childCount: Int = 0
)

data class StorageItem(
    val key: String,
    val value: String,
    val scope: String // "LOCAL", "SESSION", "COOKIE"
)

data class PagePerfSnapshot(
    val ttfbMs: Long = 0L,
    val domReadyMs: Long = 0L,
    val loadMs: Long = 0L,
    val domNodes: Int = 0,
    val scriptsCount: Int = 0,
    val imagesCount: Int = 0,
    val stylesheetsCount: Int = 0,
    val transferNote: String = ""
)
