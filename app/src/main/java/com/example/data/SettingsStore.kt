package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mobcobDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mobcob_settings"
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val CUSTOM_ACCENT_HEX = longPreferencesKey("custom_accent_hex")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val CUSTOM_SEARCH_NAME = stringPreferencesKey("custom_search_name")
        val CUSTOM_SEARCH_TEMPLATE = stringPreferencesKey("custom_search_template")
        val SEARCH_SUGGESTIONS = booleanPreferencesKey("search_suggestions")
        val BOOKMARK_SUGGESTIONS = booleanPreferencesKey("bookmark_suggestions")
        val HISTORY_SUGGESTIONS = booleanPreferencesKey("history_suggestions")
        val TOOLBAR_POSITION = stringPreferencesKey("toolbar_position")
        val COMPACT_TOOLBAR = booleanPreferencesKey("compact_toolbar")
        val SHOW_TAB_STRIP_COMPACT = booleanPreferencesKey("show_tab_strip_compact")
        val JAVASCRIPT_ENABLED = booleanPreferencesKey("javascript_enabled")
        val JS_POLICY = stringPreferencesKey("js_policy")
        val ACCEPT_COOKIES = booleanPreferencesKey("accept_cookies")
        val THIRD_PARTY_COOKIES = booleanPreferencesKey("third_party_cookies")
        val HTTPS_ONLY_MODE = booleanPreferencesKey("https_only_mode")
        val DO_NOT_TRACK = booleanPreferencesKey("do_not_track")
        val BLOCK_POPUPS = booleanPreferencesKey("block_popups")
        val BLOCK_AUTOPLAY = booleanPreferencesKey("block_autoplay")
        val WEBRTC_PRIVACY_MODE = booleanPreferencesKey("webrtc_privacy_mode")
        val AD_BLOCKER_ENABLED = booleanPreferencesKey("ad_blocker_enabled")
        val TRACKER_SHIELD = booleanPreferencesKey("tracker_shield")
        val OFFLINE_FIRST_MODE = booleanPreferencesKey("offline_first_mode")
        val DESKTOP_MODE_DEFAULT = booleanPreferencesKey("desktop_mode_default")
        val TEXT_ZOOM_PERCENT = intPreferencesKey("text_zoom_percent")
        val ALGORITHM_DARKENING = booleanPreferencesKey("algorithm_darkening")
        val MAX_LIVE_WORKERS = intPreferencesKey("max_live_workers")
        val RESOURCE_GUARD_ENABLED = booleanPreferencesKey("resource_guard_enabled")
        val DOWNLOAD_NOTIFICATIONS = booleanPreferencesKey("download_notifications")
        val TAB_AUTO_DELETE_ID = stringPreferencesKey("tab_auto_delete_id")
        val HISTORY_LOCK_ENABLED = booleanPreferencesKey("history_lock_enabled")
        val HISTORY_PIN_HASH = stringPreferencesKey("history_pin_hash")
        val ACTIVE_ACCOUNT_ID = longPreferencesKey("active_account_id")
        val JS_POLICY_V2_MIGRATED = booleanPreferencesKey("js_policy_v2_migrated")
        val RENDER_COMPAT_V2_MIGRATED = booleanPreferencesKey("render_compat_v2_migrated")
        val HOMEPAGE_WALLPAPER = stringPreferencesKey("homepage_wallpaper")
        val CUSTOM_WALLPAPER_PATH = stringPreferencesKey("custom_wallpaper_path")
        val WALLPAPER_VIDEO_AUTOPLAY = booleanPreferencesKey("wallpaper_video_autoplay")
        val WALLPAPER_CROP_SCALE = androidx.datastore.preferences.core.floatPreferencesKey("wallpaper_crop_scale")
        val WALLPAPER_CROP_OFFSET_X = androidx.datastore.preferences.core.floatPreferencesKey("wallpaper_crop_offset_x")
        val WALLPAPER_CROP_OFFSET_Y = androidx.datastore.preferences.core.floatPreferencesKey("wallpaper_crop_offset_y")
        val WALLPAPER_DIM_ALPHA = androidx.datastore.preferences.core.floatPreferencesKey("wallpaper_dim_alpha")
        val OFFSCREEN_PRE_RASTER = booleanPreferencesKey("offscreen_pre_raster")
        val LITE_DATA_SAVER = booleanPreferencesKey("lite_data_saver")
        val ENCRYPT_HISTORY_AT_REST = booleanPreferencesKey("encrypt_history_at_rest")
        val WIPE_COOKIES_ON_EXIT = booleanPreferencesKey("wipe_cookies_on_exit")
        val STRIP_TRACKING_ON_COPY = booleanPreferencesKey("strip_tracking_on_copy")
        val OLED_DARK_MODE = booleanPreferencesKey("oled_dark_mode")
        val GRAYSCALE_MODE = booleanPreferencesKey("grayscale_mode")
        val SAFETY_ALERTS_ENABLED = booleanPreferencesKey("safety_alerts_enabled")
        val OPEN_LINKS_IN_APPS = booleanPreferencesKey("open_links_in_apps")
        val WALLPAPER_GRADIENT_START = longPreferencesKey("wallpaper_gradient_start")
        val WALLPAPER_GRADIENT_END = longPreferencesKey("wallpaper_gradient_end")
        val WALLPAPER_GRADIENT_ANGLE = androidx.datastore.preferences.core.floatPreferencesKey("wallpaper_gradient_angle")
        val WALLPAPER_GRADIENT_BLEND_MEDIA = booleanPreferencesKey("wallpaper_gradient_blend_media")
        val WALLPAPER_APP_WIDE = booleanPreferencesKey("wallpaper_app_wide")
        val PER_TAB_RAM_LIMIT_MB = intPreferencesKey("per_tab_ram_limit_mb")
        val BATTERY_SAVER_MODE = stringPreferencesKey("battery_saver_mode")
        val BROWSER_ENGINE = stringPreferencesKey("browser_engine")
        val DOH_ENABLED = booleanPreferencesKey("doh_enabled")
        val DOH_PROVIDER_URL = stringPreferencesKey("doh_provider_url")
        val FINGERPRINT_SHIELD = booleanPreferencesKey("fingerprint_shield")
        val BLOCK_WIFI_CONNECTION_API = booleanPreferencesKey("block_wifi_connection_api")
        val AUTO_SANDBOX_SUSPICIOUS = booleanPreferencesKey("auto_sandbox_suspicious_urls")
        val ASK_BEFORE_UNSAFE_URL = booleanPreferencesKey("ask_before_unsafe_url")
        val CROSS_ORIGIN_ISOLATED_ORIGINS = stringSetPreferencesKey("cross_origin_isolated_origins")
        val PRIVACY_PRESET = stringPreferencesKey("privacy_preset")
        val STRIP_TRACKING_ON_NAV = booleanPreferencesKey("strip_tracking_on_navigate")
        val TRIM_REFERRER_HEADER = booleanPreferencesKey("trim_referrer_header")
        val FARBLING_ENABLED = booleanPreferencesKey("farbling_enabled")
        val BLOCK_HARDWARE_APIS = booleanPreferencesKey("block_hardware_apis")
        val LETTERBOXING_ENABLED = booleanPreferencesKey("letterboxing_enabled")
        val BLOCK_LOCAL_NETWORK = booleanPreferencesKey("block_local_network_access")
        val CUSTOM_PROXY_RULE = stringPreferencesKey("custom_proxy_rule")
        val BLOCK_PRIVATE_SCREENSHOTS = booleanPreferencesKey("block_private_screenshots")
        val BOUNCE_TRACKING_MITIGATION = booleanPreferencesKey("bounce_tracking_mitigation")
        val PULL_TO_REFRESH_ENABLED = booleanPreferencesKey("pull_to_refresh_enabled")
        val SEARCH_BAR_GRADIENT_MATCH = booleanPreferencesKey("search_bar_gradient_match")
        val SEARCH_BAR_CUSTOM_COLOR = longPreferencesKey("search_bar_custom_color")
        val EXPERIMENTAL_DESKTOP_CONTROLS = booleanPreferencesKey("experimental_desktop_controls")
        val CUSTOM_SANDBOX_SITES = stringSetPreferencesKey("custom_sandbox_sites")
        val COMPAT_SITES = stringSetPreferencesKey("compat_sites")
        val AUTOPILOT_MODE = booleanPreferencesKey("autopilot_mode")
        val DEFAULT_APPROX_LOCATION = booleanPreferencesKey("default_approx_location")
        val ENABLE_CHROMIUM_DRAFT_APIS = booleanPreferencesKey("enable_chromium_draft_apis")
        val UX_V3_DEFAULTS_MIGRATED = booleanPreferencesKey("ux_v3_defaults_migrated")
    }

    private fun readSettings(prefs: Preferences): BrowserSettings = BrowserSettings(
        themePalette = prefs[Keys.THEME_PALETTE] ?: ThemePalette.ALPINE.id,
        themeMode = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.id,
        dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
        customAccentHex = prefs[Keys.CUSTOM_ACCENT_HEX] ?: 0L,
        searchEngine = prefs[Keys.SEARCH_ENGINE] ?: SearchEngine.DUCKDUCKGO.id,
        customSearchName = prefs[Keys.CUSTOM_SEARCH_NAME] ?: "My Search",
        customSearchTemplate = prefs[Keys.CUSTOM_SEARCH_TEMPLATE] ?: "https://duckduckgo.com/?q=%s",
        searchSuggestionsEnabled = prefs[Keys.SEARCH_SUGGESTIONS] ?: true,
        bookmarkSuggestionsEnabled = prefs[Keys.BOOKMARK_SUGGESTIONS] ?: true,
        historySuggestionsEnabled = prefs[Keys.HISTORY_SUGGESTIONS] ?: true,
        toolbarPosition = prefs[Keys.TOOLBAR_POSITION] ?: ToolbarPosition.BOTTOM.id,
        compactToolbar = prefs[Keys.COMPACT_TOOLBAR] ?: false,
        showTabStripOnCompact = prefs[Keys.SHOW_TAB_STRIP_COMPACT] ?: false,
        javaScriptEnabled = prefs[Keys.JAVASCRIPT_ENABLED] ?: true,
        jsPolicy = if (prefs[Keys.JS_POLICY_V2_MIGRATED] == true) {
            prefs[Keys.JS_POLICY] ?: JsPolicy.ALLOW_ALL.id
        } else {
            JsPolicy.ALLOW_ALL.id
        },
        acceptCookies = if (prefs[Keys.RENDER_COMPAT_V2_MIGRATED] == true) {
            prefs[Keys.ACCEPT_COOKIES] ?: true
        } else {
            true
        },
        thirdPartyCookies = prefs[Keys.THIRD_PARTY_COOKIES] ?: false,
        httpsOnlyMode = prefs[Keys.HTTPS_ONLY_MODE] ?: true,
        doNotTrack = prefs[Keys.DO_NOT_TRACK] ?: true,
        blockPopups = if (prefs[Keys.UX_V3_DEFAULTS_MIGRATED] == true) {
            prefs[Keys.BLOCK_POPUPS] ?: false
        } else false,
        blockAutoplay = prefs[Keys.BLOCK_AUTOPLAY] ?: true,
        webrtcPrivacyMode = prefs[Keys.WEBRTC_PRIVACY_MODE] ?: true,
        adBlockerEnabled = prefs[Keys.AD_BLOCKER_ENABLED] ?: true,
        trackerShield = prefs[Keys.TRACKER_SHIELD] ?: true,
        offlineFirstMode = prefs[Keys.OFFLINE_FIRST_MODE] ?: false,
        desktopModeDefault = prefs[Keys.DESKTOP_MODE_DEFAULT] ?: false,
        textZoomPercent = prefs[Keys.TEXT_ZOOM_PERCENT] ?: 100,
        algorithmDarkening = if (prefs[Keys.RENDER_COMPAT_V2_MIGRATED] == true) {
            prefs[Keys.ALGORITHM_DARKENING] ?: false
        } else {
            false
        },
        maxLiveWorkers = prefs[Keys.MAX_LIVE_WORKERS] ?: 4,
        resourceGuardEnabled = prefs[Keys.RESOURCE_GUARD_ENABLED] ?: true,
        downloadNotifications = prefs[Keys.DOWNLOAD_NOTIFICATIONS] ?: true,
        tabAutoDeleteId = prefs[Keys.TAB_AUTO_DELETE_ID] ?: TabAutoDelete.NEVER.id,
        historyLockEnabled = prefs[Keys.HISTORY_LOCK_ENABLED] ?: false,
        historyPinHash = prefs[Keys.HISTORY_PIN_HASH] ?: "",
        activeAccountId = prefs[Keys.ACTIVE_ACCOUNT_ID] ?: 1L,
        homepageWallpaper = prefs[Keys.HOMEPAGE_WALLPAPER] ?: HomepageWallpaper.AURORA.id,
        customWallpaperPath = prefs[Keys.CUSTOM_WALLPAPER_PATH] ?: "",
        wallpaperVideoAutoplay = prefs[Keys.WALLPAPER_VIDEO_AUTOPLAY] ?: true,
        wallpaperCropScale = prefs[Keys.WALLPAPER_CROP_SCALE] ?: 1.0f,
        wallpaperCropOffsetX = prefs[Keys.WALLPAPER_CROP_OFFSET_X] ?: 0f,
        wallpaperCropOffsetY = prefs[Keys.WALLPAPER_CROP_OFFSET_Y] ?: 0f,
        wallpaperDimAlpha = prefs[Keys.WALLPAPER_DIM_ALPHA] ?: 0.28f,
        offscreenPreRaster = prefs[Keys.OFFSCREEN_PRE_RASTER] ?: true,
        liteDataSaver = prefs[Keys.LITE_DATA_SAVER] ?: false,
        encryptHistoryAtRest = prefs[Keys.ENCRYPT_HISTORY_AT_REST] ?: true,
        wipeCookiesOnExit = prefs[Keys.WIPE_COOKIES_ON_EXIT] ?: false,
        stripTrackingOnCopy = prefs[Keys.STRIP_TRACKING_ON_COPY] ?: true,
        oledDarkMode = prefs[Keys.OLED_DARK_MODE] ?: false,
        grayscaleMode = prefs[Keys.GRAYSCALE_MODE] ?: false,
        safetyAlertsEnabled = prefs[Keys.SAFETY_ALERTS_ENABLED] ?: false,
        openLinksInApps = prefs[Keys.OPEN_LINKS_IN_APPS] ?: false,
        wallpaperGradientStartHex = prefs[Keys.WALLPAPER_GRADIENT_START] ?: 0xFF1D4ED8L,
        wallpaperGradientEndHex = prefs[Keys.WALLPAPER_GRADIENT_END] ?: 0xFF06B6D4L,
        wallpaperGradientAngle = prefs[Keys.WALLPAPER_GRADIENT_ANGLE] ?: 135f,
        wallpaperGradientBlendOnMedia = prefs[Keys.WALLPAPER_GRADIENT_BLEND_MEDIA] ?: true,
        wallpaperAppWideEnabled = prefs[Keys.WALLPAPER_APP_WIDE] ?: false,
        perTabRamLimitMb = (prefs[Keys.PER_TAB_RAM_LIMIT_MB] ?: 3072).coerceIn(512, 4096),
        batterySaverMode = prefs[Keys.BATTERY_SAVER_MODE] ?: BatterySaverMode.AUTO.id,
        browserEngine = BrowserEngine.CHROMIUM.id,
        dohEnabled = prefs[Keys.DOH_ENABLED] ?: true,
        dohProviderUrl = prefs[Keys.DOH_PROVIDER_URL] ?: "https://mozilla.cloudflare-dns.com/dns-query",
        fingerprintShield = prefs[Keys.FINGERPRINT_SHIELD] ?: true,
        blockWifiConnectionApi = prefs[Keys.BLOCK_WIFI_CONNECTION_API] ?: true,
        autoSandboxSuspiciousUrls = if (prefs[Keys.UX_V3_DEFAULTS_MIGRATED] == true) {
            prefs[Keys.AUTO_SANDBOX_SUSPICIOUS] ?: false
        } else false,
        askBeforeUnsafeUrl = if (prefs[Keys.UX_V3_DEFAULTS_MIGRATED] == true) {
            prefs[Keys.ASK_BEFORE_UNSAFE_URL] ?: false
        } else false,
        crossOriginIsolatedOrigins = prefs[Keys.CROSS_ORIGIN_ISOLATED_ORIGINS]
            ?.filter { it.isNotBlank() && it != "*" }
            ?.toSet()
            ?: emptySet(),
        privacyPreset = prefs[Keys.PRIVACY_PRESET] ?: PrivacyPreset.STANDARD.id,
        stripTrackingOnNavigate = prefs[Keys.STRIP_TRACKING_ON_NAV] ?: true,
        trimReferrerHeader = prefs[Keys.TRIM_REFERRER_HEADER] ?: true,
        farblingEnabled = prefs[Keys.FARBLING_ENABLED] ?: false,
        blockHardwareApis = prefs[Keys.BLOCK_HARDWARE_APIS] ?: false,
        letterboxingEnabled = prefs[Keys.LETTERBOXING_ENABLED] ?: false,
        blockLocalNetworkAccess = prefs[Keys.BLOCK_LOCAL_NETWORK] ?: true,
        customProxyRule = prefs[Keys.CUSTOM_PROXY_RULE].orEmpty().trim(),
        blockPrivateScreenshots = prefs[Keys.BLOCK_PRIVATE_SCREENSHOTS] ?: true,
        bounceTrackingMitigation = prefs[Keys.BOUNCE_TRACKING_MITIGATION] ?: true,
        pullToRefreshEnabled = prefs[Keys.PULL_TO_REFRESH_ENABLED] ?: false,
        searchBarGradientMatch = prefs[Keys.SEARCH_BAR_GRADIENT_MATCH] ?: true,
        searchBarCustomColorHex = prefs[Keys.SEARCH_BAR_CUSTOM_COLOR] ?: 0L,
        experimentalDesktopControls = prefs[Keys.EXPERIMENTAL_DESKTOP_CONTROLS] ?: false,
        customSandboxSites = prefs[Keys.CUSTOM_SANDBOX_SITES]
            ?.map { it.trim().lowercase() }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet(),
        compatSites = prefs[Keys.COMPAT_SITES]
            ?.map { it.trim().lowercase() }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet(),
        autopilotMode = prefs[Keys.AUTOPILOT_MODE] ?: false,
        defaultApproximateLocation = prefs[Keys.DEFAULT_APPROX_LOCATION] ?: true,
        enableChromiumDraftApis = prefs[Keys.ENABLE_CHROMIUM_DRAFT_APIS] ?: true
    )

    val settingsFlow: Flow<BrowserSettings> = context.mobcobDataStore.data.map { readSettings(it) }

    suspend fun update(transform: (BrowserSettings) -> BrowserSettings) {
        context.mobcobDataStore.edit { prefs ->
            val next = transform(readSettings(prefs))
            prefs[Keys.THEME_PALETTE] = next.themePalette
            prefs[Keys.THEME_MODE] = next.themeMode
            prefs[Keys.DYNAMIC_COLOR] = next.dynamicColor
            prefs[Keys.CUSTOM_ACCENT_HEX] = next.customAccentHex
            prefs[Keys.SEARCH_ENGINE] = next.searchEngine
            prefs[Keys.CUSTOM_SEARCH_NAME] = next.customSearchName
            prefs[Keys.CUSTOM_SEARCH_TEMPLATE] = next.customSearchTemplate
            prefs[Keys.SEARCH_SUGGESTIONS] = next.searchSuggestionsEnabled
            prefs[Keys.BOOKMARK_SUGGESTIONS] = next.bookmarkSuggestionsEnabled
            prefs[Keys.HISTORY_SUGGESTIONS] = next.historySuggestionsEnabled
            prefs[Keys.TOOLBAR_POSITION] = next.toolbarPosition
            prefs[Keys.COMPACT_TOOLBAR] = next.compactToolbar
            prefs[Keys.SHOW_TAB_STRIP_COMPACT] = next.showTabStripOnCompact
            prefs[Keys.JAVASCRIPT_ENABLED] = next.javaScriptEnabled
            prefs[Keys.JS_POLICY] = next.jsPolicy
            prefs[Keys.ACCEPT_COOKIES] = next.acceptCookies
            prefs[Keys.THIRD_PARTY_COOKIES] = next.thirdPartyCookies
            prefs[Keys.HTTPS_ONLY_MODE] = next.httpsOnlyMode
            prefs[Keys.DO_NOT_TRACK] = next.doNotTrack
            prefs[Keys.BLOCK_POPUPS] = next.blockPopups
            prefs[Keys.BLOCK_AUTOPLAY] = next.blockAutoplay
            prefs[Keys.WEBRTC_PRIVACY_MODE] = next.webrtcPrivacyMode
            prefs[Keys.AD_BLOCKER_ENABLED] = next.adBlockerEnabled
            prefs[Keys.TRACKER_SHIELD] = next.trackerShield
            prefs[Keys.OFFLINE_FIRST_MODE] = next.offlineFirstMode
            prefs[Keys.DESKTOP_MODE_DEFAULT] = next.desktopModeDefault
            prefs[Keys.TEXT_ZOOM_PERCENT] = next.textZoomPercent.coerceIn(75, 160)
            prefs[Keys.ALGORITHM_DARKENING] = next.algorithmDarkening
            prefs[Keys.MAX_LIVE_WORKERS] = next.maxLiveWorkers.coerceIn(2, 8)
            prefs[Keys.RESOURCE_GUARD_ENABLED] = next.resourceGuardEnabled
            prefs[Keys.DOWNLOAD_NOTIFICATIONS] = next.downloadNotifications
            prefs[Keys.TAB_AUTO_DELETE_ID] = next.tabAutoDeleteId
            prefs[Keys.HISTORY_LOCK_ENABLED] = next.historyLockEnabled
            prefs[Keys.HISTORY_PIN_HASH] = next.historyPinHash
            prefs[Keys.ACTIVE_ACCOUNT_ID] = next.activeAccountId
            prefs[Keys.JS_POLICY_V2_MIGRATED] = true
            prefs[Keys.RENDER_COMPAT_V2_MIGRATED] = true
            prefs[Keys.HOMEPAGE_WALLPAPER] = next.homepageWallpaper
            prefs[Keys.CUSTOM_WALLPAPER_PATH] = next.customWallpaperPath
            prefs[Keys.WALLPAPER_VIDEO_AUTOPLAY] = next.wallpaperVideoAutoplay
            prefs[Keys.WALLPAPER_CROP_SCALE] = next.wallpaperCropScale.coerceIn(1.0f, 2.6f)
            prefs[Keys.WALLPAPER_CROP_OFFSET_X] = next.wallpaperCropOffsetX.coerceIn(-1f, 1f)
            prefs[Keys.WALLPAPER_CROP_OFFSET_Y] = next.wallpaperCropOffsetY.coerceIn(-1f, 1f)
            prefs[Keys.WALLPAPER_DIM_ALPHA] = next.wallpaperDimAlpha.coerceIn(0.05f, 0.78f)
            prefs[Keys.OFFSCREEN_PRE_RASTER] = next.offscreenPreRaster
            prefs[Keys.LITE_DATA_SAVER] = next.liteDataSaver
            prefs[Keys.ENCRYPT_HISTORY_AT_REST] = next.encryptHistoryAtRest
            prefs[Keys.WIPE_COOKIES_ON_EXIT] = next.wipeCookiesOnExit
            prefs[Keys.STRIP_TRACKING_ON_COPY] = next.stripTrackingOnCopy
            prefs[Keys.OLED_DARK_MODE] = next.oledDarkMode
            prefs[Keys.GRAYSCALE_MODE] = next.grayscaleMode
            prefs[Keys.SAFETY_ALERTS_ENABLED] = next.safetyAlertsEnabled
            prefs[Keys.OPEN_LINKS_IN_APPS] = next.openLinksInApps
            prefs[Keys.WALLPAPER_GRADIENT_START] = next.wallpaperGradientStartHex
            prefs[Keys.WALLPAPER_GRADIENT_END] = next.wallpaperGradientEndHex
            prefs[Keys.WALLPAPER_GRADIENT_ANGLE] = next.wallpaperGradientAngle.coerceIn(0f, 360f)
            prefs[Keys.WALLPAPER_GRADIENT_BLEND_MEDIA] = next.wallpaperGradientBlendOnMedia
            prefs[Keys.WALLPAPER_APP_WIDE] = next.wallpaperAppWideEnabled
            prefs[Keys.PER_TAB_RAM_LIMIT_MB] = next.perTabRamLimitMb.coerceIn(512, 4096)
            prefs[Keys.BATTERY_SAVER_MODE] = next.batterySaverMode
            prefs[Keys.BROWSER_ENGINE] = next.browserEngine
            prefs[Keys.DOH_ENABLED] = next.dohEnabled
            prefs[Keys.DOH_PROVIDER_URL] = next.dohProviderUrl
            prefs[Keys.FINGERPRINT_SHIELD] = next.fingerprintShield
            prefs[Keys.BLOCK_WIFI_CONNECTION_API] = next.blockWifiConnectionApi
            prefs[Keys.AUTO_SANDBOX_SUSPICIOUS] = next.autoSandboxSuspiciousUrls
            prefs[Keys.ASK_BEFORE_UNSAFE_URL] = next.askBeforeUnsafeUrl
            prefs[Keys.CROSS_ORIGIN_ISOLATED_ORIGINS] = next.crossOriginIsolatedOrigins
                .filter { it.isNotBlank() && it != "*" }
                .toSet()
            prefs[Keys.PRIVACY_PRESET] = next.privacyPreset
            prefs[Keys.STRIP_TRACKING_ON_NAV] = next.stripTrackingOnNavigate
            prefs[Keys.TRIM_REFERRER_HEADER] = next.trimReferrerHeader
            prefs[Keys.FARBLING_ENABLED] = next.farblingEnabled
            prefs[Keys.BLOCK_HARDWARE_APIS] = next.blockHardwareApis
            prefs[Keys.LETTERBOXING_ENABLED] = next.letterboxingEnabled
            prefs[Keys.BLOCK_LOCAL_NETWORK] = next.blockLocalNetworkAccess
            prefs[Keys.CUSTOM_PROXY_RULE] = next.customProxyRule.trim()
            prefs[Keys.BLOCK_PRIVATE_SCREENSHOTS] = next.blockPrivateScreenshots
            prefs[Keys.BOUNCE_TRACKING_MITIGATION] = next.bounceTrackingMitigation
            prefs[Keys.PULL_TO_REFRESH_ENABLED] = next.pullToRefreshEnabled
            prefs[Keys.SEARCH_BAR_GRADIENT_MATCH] = next.searchBarGradientMatch
            prefs[Keys.SEARCH_BAR_CUSTOM_COLOR] = next.searchBarCustomColorHex
            prefs[Keys.EXPERIMENTAL_DESKTOP_CONTROLS] = next.experimentalDesktopControls
            prefs[Keys.CUSTOM_SANDBOX_SITES] = next.customSandboxSites
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .toSet()
            prefs[Keys.COMPAT_SITES] = next.compatSites
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .toSet()
            prefs[Keys.AUTOPILOT_MODE] = next.autopilotMode
            prefs[Keys.DEFAULT_APPROX_LOCATION] = next.defaultApproximateLocation
            prefs[Keys.ENABLE_CHROMIUM_DRAFT_APIS] = next.enableChromiumDraftApis
            prefs[Keys.UX_V3_DEFAULTS_MIGRATED] = true
        }
    }
}
