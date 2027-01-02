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
    CUSTOM_GRADIENT("CUSTOM_GRADIENT", "Gradient"),
    CUSTOM_IMAGE("CUSTOM_IMAGE", "Photo"),
    CUSTOM_VIDEO("CUSTOM_VIDEO", "Video")
}

enum class BatterySaverMode(val id: String, val label: String) {
    AUTO("AUTO", "Auto (OS)"),
    ON("ON", "On"),
    OFF("OFF", "Off")
}

enum class BrowserEngine(val id: String, val label: String, val description: String) {
    CHROMIUM(
        "CHROMIUM",
        "Mozilla GeckoView",
        "Bundled Gecko/SpiderMonkey engine · Fission Site Isolation, Safe Browsing, Service Workers & native SharedArrayBuffer"
    )
}

enum class PrivacyPreset(val id: String, val label: String, val summary: String) {
    STANDARD(
        "STANDARD",
        "Balanced",
        "Best compatibility · blocks ads, trackers, 3P cookies & LAN probes"
    ),
    STRICT(
        "STRICT",
        "Strict",
        "Adds fingerprint farbling, hardware shield, WebRTC & referrer trim"
    ),
    LOCKDOWN(
        "LOCKDOWN",
        "Lockdown",
        "Adds letterboxing, bounce wipe, autoplay off & cookie wipe on exit"
    )
}

enum class TabContainer(val id: String, val label: String, val profileName: String, val accentHex: Long) {
    PERSONAL("PERSONAL", "Personal", "Default", 0xFF1D4ED8),
    WORK("WORK", "Work", "mobcob_container_work", 0xFF0F766E),
    SHOPPING("SHOPPING", "Shopping", "mobcob_container_shopping", 0xFFB45309),
    BANKING("BANKING", "Banking", "mobcob_container_banking", 0xFF059669)
}

data class MemoryTelemetrySnapshot(
    val appUsedMb: Long = 0L,
    val deviceTotalMb: Long = 0L,
    val deviceAvailableMb: Long = 0L,
    val perTabBudgetMb: Int = 3072,
    val effectivePerTabCapMb: Int = 3072,
    val liveTabWorkers: Int = 1,
    val maxParallelWorkers: Int = 4,
    val isLowMemory: Boolean = false
)

val CURATED_WALLPAPER_GRADIENTS = listOf(
    Pair(0xFF1D4ED8L, 0xFF06B6D4L), // Cobalt -> Cyan
    Pair(0xFF0F172AL, 0xFF2563EBL), // Midnight -> Blue
    Pair(0xFF4F46E5L, 0xFFEC4899L), // Indigo -> Rose
    Pair(0xFF0F766EL, 0xFF38BDF8L), // Teal -> Sky
    Pair(0xFF7C3AEDL, 0xFF06B6D4L), // Violet -> Aqua
    Pair(0xFFEA580CL, 0xFFDB2777L)  // Sunset -> Magenta
)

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

enum class PageErrorKind {
    NONE,
    OFFLINE,
    NOT_FOUND_404,
    HTTPS_BLOCKED,
    RENDERER_CRASH,
    GENERIC
}

data class PageErrorState(
    val kind: PageErrorKind = PageErrorKind.NONE,
    val message: String = "",
    val failedUrl: String = "",
    val httpCode: Int = 0,
    val isRetrying: Boolean = false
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
    val isSandboxed: Boolean = false,
    val sandboxReasons: List<String> = emptyList(),
    val sandboxActions: List<String> = emptyList(),
    val isAtTop: Boolean = true,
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
    val isMuted: Boolean = false,
    val containerId: String = TabContainer.PERSONAL.id,
    val sandboxPersonaLabel: String = ""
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

@Entity(tableName = "security_audits")
data class SecurityAuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val host: String,
    val title: String = "",
    val riskLevel: String = "CAUTION", // "SAFE", "CAUTION", "DANGER"
    val summary: String = "",
    val reasons: String = "",
    val sandboxActions: String = "",
    val status: String = "Sandboxed", // "Sandboxed", "Allowed", "Blocked"
    val timestamp: Long = System.currentTimeMillis()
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
    val blockPopups: Boolean = false,
    val blockAutoplay: Boolean = true,
    val webrtcPrivacyMode: Boolean = true,
    val dohEnabled: Boolean = true,
    val dohProviderUrl: String = "https://mozilla.cloudflare-dns.com/dns-query",
    val fingerprintShield: Boolean = true,
    val blockWifiConnectionApi: Boolean = true,
    val autoSandboxSuspiciousUrls: Boolean = false,
    val askBeforeUnsafeUrl: Boolean = false,
    val adBlockerEnabled: Boolean = true,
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
    val wallpaperGradientStartHex: Long = 0xFF1D4ED8L,
    val wallpaperGradientEndHex: Long = 0xFF06B6D4L,
    val wallpaperGradientAngle: Float = 135f,
    val wallpaperGradientBlendOnMedia: Boolean = true,
    val wallpaperAppWideEnabled: Boolean = false,
    val offscreenPreRaster: Boolean = true,
    val liteDataSaver: Boolean = false,
    val encryptHistoryAtRest: Boolean = true,
    val wipeCookiesOnExit: Boolean = false,
    val stripTrackingOnCopy: Boolean = true,
    val oledDarkMode: Boolean = false,
    val grayscaleMode: Boolean = false,
    val safetyAlertsEnabled: Boolean = false,
    val openLinksInApps: Boolean = false,
    val perTabRamLimitMb: Int = 3072,
    val batterySaverMode: String = BatterySaverMode.AUTO.id,
    val browserEngine: String = BrowserEngine.CHROMIUM.id,
    val crossOriginIsolatedOrigins: Set<String> = emptySet(),
    val privacyPreset: String = PrivacyPreset.STANDARD.id,
    val stripTrackingOnNavigate: Boolean = true,
    val trimReferrerHeader: Boolean = true,
    val farblingEnabled: Boolean = false,
    val blockHardwareApis: Boolean = false,
    val letterboxingEnabled: Boolean = false,
    val blockLocalNetworkAccess: Boolean = true,
    val customProxyRule: String = "",
    val blockPrivateScreenshots: Boolean = true,
    val bounceTrackingMitigation: Boolean = true,
    val pullToRefreshEnabled: Boolean = false,
    val searchBarGradientMatch: Boolean = true,
    val searchBarCustomColorHex: Long = 0L,
    val experimentalDesktopControls: Boolean = false,
    val customSandboxSites: Set<String> = emptySet(),
    val compatSites: Set<String> = emptySet(),
    val autopilotMode: Boolean = false,
    val defaultApproximateLocation: Boolean = true,
    val enableChromiumDraftApis: Boolean = true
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

enum class UnsafeUrlDecision { CANCEL, OPEN_SANDBOX, OPEN_NORMALLY }

data class PendingUnsafeUrlPrompt(
    val id: Long = System.nanoTime(),
    val url: String,
    val host: String,
    val assessment: com.example.engine.SecurityAssessment,
    val isPopup: Boolean = false,
    val onDecision: (UnsafeUrlDecision) -> Unit
)

data class PendingPopupPrompt(
    val id: Long = System.nanoTime(),
    val url: String,
    val host: String,
    val assessment: com.example.engine.SecurityAssessment,
    val onDecision: (allow: Boolean, inSandbox: Boolean) -> Unit
)

data class ChoicePromptOption(
    val id: String,
    val label: String,
    val selected: Boolean,
    val disabled: Boolean,
    val isSeparator: Boolean = false
)

data class PendingChoicePrompt(
    val id: Long = System.nanoTime(),
    val title: String,
    val message: String,
    val multiple: Boolean,
    val options: List<ChoicePromptOption>,
    val onConfirm: (List<String>) -> Unit,
    val onCancel: () -> Unit
)

data class PendingDateTimePrompt(
    val id: Long = System.nanoTime(),
    val title: String,
    val kindLabel: String,
    val inputHint: String,
    val defaultValue: String,
    val onConfirm: (String) -> Unit,
    val onCancel: () -> Unit
)

data class PendingColorPrompt(
    val id: Long = System.nanoTime(),
    val title: String,
    val defaultColorHex: String,
    val predefined: List<String>,
    val onConfirm: (String) -> Unit,
    val onCancel: () -> Unit
)

data class PendingAuthPrompt(
    val id: Long = System.nanoTime(),
    val title: String,
    val message: String,
    val passwordOnly: Boolean,
    val onConfirm: (username: String, password: String) -> Unit,
    val onCancel: () -> Unit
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
    val warningReason: String = "",
    val isSuspicious: Boolean = false,
    val confirmLabel: String? = null,
    val secondaryConfirmLabel: String? = null,
    val onSecondaryConfirm: ((remember: Boolean) -> Unit)? = null,
    val onSandboxInstead: (() -> Unit)? = null,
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
