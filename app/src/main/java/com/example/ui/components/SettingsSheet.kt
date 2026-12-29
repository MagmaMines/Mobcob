package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FilterBAndW
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Https
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.ViewCompact
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BrowserSettings
import com.example.data.CURATED_ACCENT_COLORS
import com.example.data.HomepageWallpaper
import com.example.data.JsPolicy
import com.example.data.SearchEngine
import com.example.data.SitePermissionEntity
import com.example.data.TabAutoDelete
import com.example.data.ThemeMode
import com.example.data.ThemePalette
import com.example.data.ToolbarPosition
import com.example.engine.BrowserWorkerPool
import com.example.ui.theme.Space
import com.example.ui.theme.contrastOn

@Composable
fun SettingsSheet(
    settings: BrowserSettings,
    activeAccountName: String,
    activeAccountColorHex: Long,
    activeWorkers: Int,
    sitePermissions: List<SitePermissionEntity>,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onPickWallpaperImage: () -> Unit,
    onPickWallpaperVideo: () -> Unit,
    onOpenWallpaperCrop: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenPasswords: () -> Unit,
    onSetupHistoryPin: (String) -> Unit,
    onDisableHistoryLock: () -> Unit,
    onDeleteSitePermission: (String) -> Unit,
    onWipeCookiesNow: () -> Unit = {},
    onClearBrowsingData: (Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onOpenDocs: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDevTools: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    var showClearDataDialog by remember { mutableStateOf(false) }
    var showCustomSearchDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("All") }
    var settingsQuery by remember { mutableStateOf("") }

    val categories = listOf("All", "Wallpaper", "Search", "Appearance", "Privacy", "Speed", "DevTools", "About")
    val categoryKeywords = remember {
        mapOf(
            "Wallpaper" to "wallpaper video photo crop background autoplay theme",
            "Search" to "search engine duckduckgo google bing brave custom suggestions",
            "Appearance" to "color palette theme dark light toolbar url bar density font zoom accent",
            "Privacy" to "privacy security cookie https ad blocker tracker lock pin vault wipe history",
            "Speed" to "speed worker pool dns lite data saver offline desktop notification link panel button popup",
            "DevTools" to "dev tools console dom storage oled black white grayscale monochrome",
            "About" to "about docs python api license credits fons publicus"
        )
    }

    MobcobAmbientBackdrop(
        isPrivate = false,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GlassSheetHeader(
                title = stringResource(R.string.section_settings),
                subtitle = "Customize look, privacy & speed",
                icon = Icons.Outlined.Palette,
                iconAccent = MaterialTheme.colorScheme.primary,
                onClose = onDismiss,
                modifier = Modifier.widthIn(max = 680.dp)
            )

            GlassSearchPill(
                value = settingsQuery,
                onValueChange = { q ->
                    settingsQuery = q
                    val clean = q.trim().lowercase()
                    if (clean.isNotEmpty()) {
                        val hit = categoryKeywords.entries.firstOrNull { (cat, kw) ->
                            cat.lowercase().contains(clean) || kw.contains(clean)
                        }?.key
                        if (hit != null) selectedCategory = hit
                    } else {
                        selectedCategory = "All"
                    }
                },
                placeholder = "Find any setting (dark, cookie, link panel…)",
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .padding(horizontal = Space.md)
                    .testTag("settings_search_input")
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Space.md, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                categories.forEach { cat ->
                    val selected = selectedCategory == cat
                    val pillBg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow
                    val pillFg = if (selected) contrastOn(pillBg) else MaterialTheme.colorScheme.onSurface
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = pillBg,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(42.dp)
                            .border(
                                width = 0.75.dp,
                                color = if (selected) pillBg else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(99.dp)
                            )
                            .clip(RoundedCornerShape(99.dp))
                            .bouncePress(pressedScale = 0.94f) {
                                selectedCategory = cat
                                settingsQuery = ""
                            }
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelLarge,
                                color = pillFg
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(Space.md)
            ) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
                        verticalArrangement = Arrangement.spacedBy(Space.md)
                    ) {
                        // Profile & Sign-In Card
                        if (selectedCategory == "All") {
                            StaggeredEntrance(0) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                                        .bouncePress(pressedScale = 0.98f, enableHaptic = true, onClick = onOpenAccounts)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(Space.item),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Space.sm)
                                    ) {
                                        Box(
                                            modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(activeAccountColorHex)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                activeAccountName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "P",
                                                color = contrastOn(Color(activeAccountColorHex)),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                activeAccountName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                "Profile & logins",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            )
                                        }
                                        TextButton(onClick = onOpenPasswords) {
                                            Text("Passwords", color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        }
                                    }
                                }
                            }
                        }

                        // Wallpaper & Video Background Studio
                        if (selectedCategory == "All" || selectedCategory == "Wallpaper") {
                            StaggeredEntrance(1) {
                                SettingsSectionCard(Icons.Outlined.Wallpaper, Color(0xFFBE185D), "Homepage Wallpaper & Video") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(Space.sm)
                                    ) {
                                        listOf(
                                            HomepageWallpaper.AURORA,
                                            HomepageWallpaper.ALPINE,
                                            HomepageWallpaper.OBSIDIAN,
                                            HomepageWallpaper.NONE
                                        ).forEach { wp ->
                                            val selected = settings.homepageWallpaper == wp.id
                                            val res = builtinWallpaperRes(wp.id)
                                            Box(
                                                modifier = Modifier
                                                    .width(86.dp)
                                                    .height(112.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                    .border(
                                                        width = if (selected) 2.5.dp else 1.dp,
                                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                        shape = RoundedCornerShape(16.dp)
                                                    )
                                                    .bouncePress(pressedScale = 0.92f, enableHaptic = true) {
                                                        onUpdateSettings { it.copy(homepageWallpaper = wp.id) }
                                                    }
                                            ) {
                                                if (res != null) {
                                                    AsyncImage(
                                                        model = res,
                                                        contentDescription = wp.label,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .fillMaxWidth()
                                                        .background(Color.Black.copy(alpha = 0.45f))
                                                        .padding(vertical = 5.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(wp.label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                                }
                                                if (selected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(6.dp)
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                        OutlinedButton(onClick = onPickWallpaperImage, modifier = Modifier.weight(1f).height(48.dp)) {
                                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Photo", maxLines = 1)
                                        }
                                        OutlinedButton(onClick = onPickWallpaperVideo, modifier = Modifier.weight(1f).height(48.dp)) {
                                            Icon(Icons.Outlined.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Video", maxLines = 1)
                                        }
                                    }

                                    if (settings.homepageWallpaper == HomepageWallpaper.CUSTOM_IMAGE.id ||
                                        settings.homepageWallpaper == HomepageWallpaper.CUSTOM_VIDEO.id
                                    ) {
                                        Button(onClick = onOpenWallpaperCrop, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                            Icon(Icons.Outlined.Crop, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Crop, Zoom & Adjust Framing")
                                        }
                                    }

                                    if (settings.homepageWallpaper == HomepageWallpaper.CUSTOM_VIDEO.id) {
                                        SettingsSwitchRow(
                                            icon = Icons.Outlined.PlayCircleOutline,
                                            accent = Color(0xFFBE185D),
                                            title = "Autoplay video wallpaper",
                                            subtitle = "Loop imported video silently behind homepage",
                                            checked = settings.wallpaperVideoAutoplay,
                                            onCheckedChange = { v -> onUpdateSettings { it.copy(wallpaperVideoAutoplay = v) } }
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Wallpaper readability scrim", style = MaterialTheme.typography.bodyMedium)
                                            Text("${(settings.wallpaperDimAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Slider(
                                            value = settings.wallpaperDimAlpha,
                                            onValueChange = { v -> onUpdateSettings { it.copy(wallpaperDimAlpha = v) } },
                                            valueRange = 0.05f..0.75f
                                        )
                                    }
                                }
                            }
                        }

                        // Search Engines with Rich Brand Logos
                        if (selectedCategory == "All" || selectedCategory == "Search") {
                            StaggeredEntrance(2) {
                                SettingsSectionCard(Icons.Outlined.Search, Color(0xFF0284C7), "Search Engines & Suggestions") {
                                    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                                        SearchEngine.entries.chunked(2).forEach { pair ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                                pair.forEach { engine ->
                                                    val selected = settings.searchEngine == engine.id
                                                    val label = if (engine == SearchEngine.CUSTOM) settings.customSearchName else engine.label
                                                    val cardBg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
                                                    val cardFg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                                    Surface(
                                                        shape = RoundedCornerShape(16.dp),
                                                        color = cardBg,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(56.dp)
                                                            .border(
                                                                width = if (selected) 1.8.dp else 1.dp,
                                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                                shape = RoundedCornerShape(16.dp)
                                                            )
                                                            .bouncePress(pressedScale = 0.94f, enableHaptic = true) {
                                                                onUpdateSettings { it.copy(searchEngine = engine.id) }
                                                            }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                        ) {
                                                            SearchEngineLogo(engine = engine, size = 32.dp)
                                                            Text(
                                                                text = label,
                                                                style = MaterialTheme.typography.labelLarge,
                                                                color = cardFg,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            if (selected) {
                                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = cardFg, modifier = Modifier.size(18.dp))
                                                            }
                                                        }
                                                    }
                                                }
                                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                                            }
                                        }
                                    }

                                    OutlinedButton(onClick = { showCustomSearchDialog = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                        Text("Configure Custom Search URL")
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    SettingsSwitchRow(Icons.Outlined.Search, Color(0xFF0284C7), "Live search suggestions", "Autocomplete queries as you type", settings.searchSuggestionsEnabled) { v ->
                                        onUpdateSettings { it.copy(searchSuggestionsEnabled = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.BookmarkBorder, Color(0xFFD97706), "Bookmark suggestions", "Show saved sites in address bar", settings.bookmarkSuggestionsEnabled) { v ->
                                        onUpdateSettings { it.copy(bookmarkSuggestionsEnabled = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.History, Color(0xFF0369A1), "History suggestions", "Include visited sites while typing", settings.historySuggestionsEnabled) { v ->
                                        onUpdateSettings { it.copy(historySuggestionsEnabled = v) }
                                    }
                                }
                            }
                        }

                        // Appearance & Layout
                        if (selectedCategory == "All" || selectedCategory == "Appearance") {
                            StaggeredEntrance(3) {
                                SettingsSectionCard(Icons.Outlined.Palette, Color(0xFF1D4ED8), "Appearance & Layout") {
                                    Text("URL / Address bar position", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                        ToolbarPosition.entries.forEach { pos ->
                                            FilterChip(
                                                selected = settings.toolbarPosition == pos.id,
                                                onClick = { onUpdateSettings { it.copy(toolbarPosition = pos.id) } },
                                                label = { Text(pos.label) }
                                            )
                                        }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.ViewCompact, Color(0xFF4338CA), "Compact toolbar density", "More vertical room for webpages", settings.compactToolbar) { v ->
                                        onUpdateSettings { it.copy(compactToolbar = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.Tab, Color(0xFF0284C7), "Show tab strip on phones", "Keep open tab pills visible above pages", settings.showTabStripOnCompact) { v ->
                                        onUpdateSettings { it.copy(showTabStripOnCompact = v) }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    Text("Theme Palette", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                        ThemePalette.entries.forEach { palette ->
                                            val selected = settings.themePalette == palette.id && !settings.dynamicColor
                                            val palBg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
                                            val palFg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            Surface(
                                                onClick = { onUpdateSettings { it.copy(themePalette = palette.id, dynamicColor = false) } },
                                                shape = RoundedCornerShape(14.dp),
                                                color = palBg,
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .border(if (selected) 1.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                            ) {
                                                Row(modifier = Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(Color(palette.previewHex)), contentAlignment = Alignment.Center) {
                                                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = contrastOn(Color(palette.previewHex)), modifier = Modifier.size(13.dp))
                                                    }
                                                    Text(palette.label, style = MaterialTheme.typography.labelLarge, color = palFg)
                                                }
                                            }
                                        }
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Custom Accent Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (settings.customAccentHex != 0L) {
                                            TextButton(onClick = { onUpdateSettings { it.copy(customAccentHex = 0L) } }) { Text("Reset") }
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                                        CURATED_ACCENT_COLORS.forEach { hex ->
                                            val isSelected = settings.customAccentHex == hex
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .bouncePress(pressedScale = 0.85f) { onUpdateSettings { it.copy(customAccentHex = hex, dynamicColor = false) } },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(if (isSelected) 36.dp else 30.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(hex))
                                                        .border(if (isSelected) 2.5.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }

                                    Text("Brightness Mode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                        ThemeMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = settings.themeMode == mode.id,
                                                onClick = { onUpdateSettings { it.copy(themeMode = mode.id) } },
                                                label = { Text(mode.label) }
                                            )
                                        }
                                    }

                                    SettingsSwitchRow(Icons.Outlined.AutoAwesome, Color(0xFF7C3AED), "Dynamic colors", "Match system wallpaper", settings.dynamicColor) { v ->
                                        onUpdateSettings { it.copy(dynamicColor = v, customAccentHex = 0L) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.DarkMode, Color(0xFF0F172A), "True OLED Dark Mode", "Pure #000000 · keeps media", settings.oledDarkMode) { v ->
                                        onUpdateSettings { it.copy(oledDarkMode = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.DarkMode, Color(0xFF334155), "Webpage auto dark", "System darkening", settings.algorithmDarkening) { v ->
                                        onUpdateSettings { it.copy(algorithmDarkening = v) }
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                            IconBadge(Icons.Outlined.TextFields, Color(0xFF0F766E), badgeSize = 32.dp, iconSize = 17.dp)
                                            Text("Text zoom", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        Text("${settings.textZoomPercent}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Slider(
                                        value = settings.textZoomPercent.toFloat(),
                                        onValueChange = { v -> onUpdateSettings { it.copy(textZoomPercent = v.toInt()) } },
                                        valueRange = 75f..150f,
                                        steps = 14
                                    )
                                }
                            }
                        }

                        // Privacy & Security
                        if (selectedCategory == "All" || selectedCategory == "Privacy") {
                            StaggeredEntrance(4) {
                                SettingsSectionCard(Icons.Outlined.Shield, Color(0xFF059669), "Privacy & Security") {
                                    SettingsSwitchRow(Icons.Outlined.Https, Color(0xFF059669), "HTTPS-Only", "Block insecure HTTP", settings.httpsOnlyMode) { v ->
                                        onUpdateSettings { it.copy(httpsOnlyMode = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.Block, Color(0xFFDC2626), "Ad & Tracker Blocker", "Faster, cleaner pages", settings.adBlockerEnabled) { v ->
                                        onUpdateSettings { it.copy(adBlockerEnabled = v, trackerShield = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.Code, Color(0xFFB45309), "Block 3rd-party scripts", "Stop external trackers", settings.blockThirdPartyScripts) { v ->
                                        onUpdateSettings { it.copy(blockThirdPartyScripts = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.Cookie, Color(0xFFB45309), "First-party cookies", "Needed for sign-ins", settings.acceptCookies) { v ->
                                        onUpdateSettings { it.copy(acceptCookies = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.Security, Color(0xFF9333EA), "Third-party cookies", "Blocked by default", settings.thirdPartyCookies) { v ->
                                        onUpdateSettings { it.copy(thirdPartyCookies = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.Layers, Color(0xFF0369A1), "Block pop-ups", "Stop auto windows", settings.blockPopups) { v ->
                                        onUpdateSettings { it.copy(blockPopups = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.PlayCircleOutline, Color(0xFFBE185D), "Block autoplay", "Tap to play media", settings.blockAutoplay) { v ->
                                        onUpdateSettings { it.copy(blockAutoplay = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.VisibilityOff, Color(0xFF475569), "Do Not Track", "Send privacy header", settings.doNotTrack) { v ->
                                        onUpdateSettings { it.copy(doNotTrack = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.Lock, Color(0xFF059669), "Encrypt history", "AES-256-GCM at rest", settings.encryptHistoryAtRest) { v ->
                                        onUpdateSettings { it.copy(encryptHistoryAtRest = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.AutoDelete, Color(0xFFDC2626), "Wipe cookies on exit", "Auto-clear on close", settings.wipeCookiesOnExit) { v ->
                                        onUpdateSettings { it.copy(wipeCookiesOnExit = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.LinkOff, Color(0xFF0284C7), "Clean tracking links", "Strip utm_, fbclid, gclid, si & igshid on copy/share", settings.stripTrackingOnCopy) { v ->
                                        onUpdateSettings { it.copy(stripTrackingOnCopy = v) }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                        IconBadge(Icons.Outlined.Code, Color(0xFF4338CA), badgeSize = 32.dp, iconSize = 17.dp)
                                        Text("JavaScript Policy", style = MaterialTheme.typography.labelLarge)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                        JsPolicy.entries.forEach { policy ->
                                            FilterChip(
                                                selected = settings.jsPolicy == policy.id,
                                                onClick = { onUpdateSettings { it.copy(jsPolicy = policy.id) } },
                                                label = { Text(policy.label) }
                                            )
                                        }
                                    }

                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            IconBadge(Icons.Outlined.Lock, Color(0xFF1D4ED8))
                                            Column {
                                                Text("History Vault Lock", style = MaterialTheme.typography.bodyMedium)
                                                Text(
                                                    if (settings.historyLockEnabled) "4-digit code active · decoy shown when locked" else "Hide real history behind a 4-digit code",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        TextButton(onClick = { showSetPinDialog = true }) {
                                            Text(if (settings.historyLockEnabled) "Change" else "Set Code")
                                        }
                                    }
                                    if (settings.historyLockEnabled) {
                                        TextButton(onClick = onDisableHistoryLock) {
                                            Text("Turn off History Lock", color = MaterialTheme.colorScheme.error)
                                        }
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                        OutlinedButton(
                                            onClick = onWipeCookiesNow,
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Outlined.Cookie, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.size(6.dp))
                                            Text("Clear cookies", maxLines = 1)
                                        }
                                        Button(
                                            onClick = { showClearDataDialog = true },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                                            ),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_clear_data_button")
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.size(6.dp))
                                            Text("Clear data", maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }

                        // Speed, Tabs & Performance Boost
                        if (selectedCategory == "All" || selectedCategory == "Speed") {
                            StaggeredEntrance(5) {
                                SettingsSectionCard(Icons.Outlined.Speed, Color(0xFF0284C7), "Speed, Tabs & Performance") {
                                    SettingsSwitchRow(Icons.Outlined.Speed, Color(0xFF0284C7), "Offscreen pre-rasterization", "Pre-draw upcoming areas for ultra-smooth scrolling", settings.offscreenPreRaster) { v ->
                                        onUpdateSettings { it.copy(offscreenPreRaster = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.Dns, Color(0xFF0F766E), "DNS preconnect hints", "Resolve outgoing page domains ahead of taps", settings.dnsPreconnect) { v ->
                                        onUpdateSettings { it.copy(dnsPreconnect = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.DataSaverOn, Color(0xFF15803D), "Lite data saver mode", "Skip heavy network images for fastest loading", settings.liteDataSaver) { v ->
                                        onUpdateSettings { it.copy(liteDataSaver = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.Memory, Color(0xFF4338CA), "Chunked viewport loading", "Lazy-load offscreen images & iframes", settings.smartViewportLoading) { v ->
                                        onUpdateSettings { it.copy(smartViewportLoading = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.Shield, Color(0xFF6D28D9), "Resource stability guard", "Suspend oldest background tabs to stop crashes", settings.resourceGuardEnabled) { v ->
                                        onUpdateSettings { it.copy(resourceGuardEnabled = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.CloudOff, Color(0xFF475569), "Offline-first cache mode", "Prefer locally cached assets before network", settings.offlineFirstMode) { v ->
                                        onUpdateSettings { it.copy(offlineFirstMode = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.NotificationsActive, Color(0xFFD97706), "Download notifications", "Notify when files or audio finish saving", settings.downloadNotifications) { v ->
                                        onUpdateSettings { it.copy(downloadNotifications = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.DesktopWindows, Color(0xFF0369A1), "Desktop mode by default", "Open new tabs with desktop layout", settings.desktopModeDefault) { v ->
                                        onUpdateSettings { it.copy(desktopModeDefault = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.TouchApp, Color(0xFF7C3AED), "Ask before opening links", "Off = normal taps redirect directly (long-press always opens actions)", settings.linkClickPanelEnabled) { v ->
                                        onUpdateSettings { it.copy(linkClickPanelEnabled = v) }
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                            IconBadge(Icons.Outlined.Memory, Color(0xFF1D4ED8), badgeSize = 32.dp, iconSize = 17.dp)
                                            Text("Background worker pool", style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Text("$activeWorkers/${settings.maxLiveWorkers} · ${BrowserWorkerPool.cpuCores}c", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Slider(
                                        value = settings.maxLiveWorkers.toFloat(),
                                        onValueChange = { v -> onUpdateSettings { it.copy(maxLiveWorkers = v.toInt()) } },
                                        valueRange = 2f..8f,
                                        steps = 5
                                    )

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                        IconBadge(Icons.Outlined.AutoDelete, Color(0xFFDC2626), badgeSize = 32.dp, iconSize = 17.dp)
                                        Text("Auto-delete inactive tabs", style = MaterialTheme.typography.labelLarge)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                                        TabAutoDelete.entries.forEach { timer ->
                                            FilterChip(
                                                selected = settings.tabAutoDeleteId == timer.id,
                                                onClick = { onUpdateSettings { it.copy(tabAutoDeleteId = timer.id) } },
                                                label = { Text(timer.label) }
                                            )
                                        }
                                    }

                                    OutlinedButton(onClick = onOpenDownloads, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                        Text("Open Downloads & Offline Pages")
                                    }
                                }
                            }
                        }

                        if ((selectedCategory == "All" || selectedCategory == "Privacy") && sitePermissions.isNotEmpty()) {
                            SettingsSectionCard(Icons.Outlined.Lock, Color(0xFF0F766E), "Saved Site Permissions") {
                                sitePermissions.forEach { perm ->
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(perm.host, style = MaterialTheme.typography.bodyMedium)
                                            Text("${perm.permissionType} · ${if (perm.granted) "Allowed" else "Blocked"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        SpringIconButton(onClick = { onDeleteSitePermission(perm.key) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Reset site permission")
                                        }
                                    }
                                }
                            }
                        }

                        // Dev Tools, Storage Inspector & Media Playback
                        if (selectedCategory == "All" || selectedCategory == "DevTools") {
                            StaggeredEntrance(6) {
                                SettingsSectionCard(Icons.Outlined.Code, Color(0xFF0284C7), "Developer Tools & Display") {
                                    SettingsLinkRow(Icons.Outlined.Code, Color(0xFF0284C7), "Open DevTools (Console, DOM, Storage)", onOpenDevTools)
                                    SettingsSwitchRow(Icons.Outlined.DarkMode, Color(0xFF334155), "True OLED black mode", "Force #000000 dark canvas across sites & menus", settings.oledDarkMode) { v ->
                                        onUpdateSettings { it.copy(oledDarkMode = v) }
                                    }
                                    SettingsSwitchRow(Icons.Outlined.FilterBAndW, Color(0xFF475569), "Black & White mode", "Display webpages in crisp monochrome grayscale", settings.grayscaleMode) { v ->
                                        onUpdateSettings { it.copy(grayscaleMode = v) }
                                    }
                                }
                            }
                        }

                        // Docs, Licenses & About
                        if (selectedCategory == "All" || selectedCategory == "About") {
                            StaggeredEntrance(6) {
                                SettingsSectionCard(Icons.Outlined.Info, Color(0xFFB45309), "Docs, Licenses & About") {
                                    SettingsLinkRow(Icons.Outlined.MenuBook, Color(0xFF0F766E), "Architecture, APIs & Python Docs", onOpenDocs)
                                    SettingsLinkRow(Icons.Outlined.Gavel, Color(0xFFB45309), "Open-Source, Fonts & Media Licenses", onOpenLicenses)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .bouncePress(pressedScale = 0.97f, onClick = onOpenAbout)
                                            .padding(horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Space.sm)
                                    ) {
                                        MobcobLogoBadge(badgeSize = 34.dp, cornerRadius = 10.dp)
                                        Text(
                                            "${stringResource(R.string.app_name)} · Fons Publicus Org",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(Space.lg))
                    }
                }
            }
        }
    }

    if (showCustomSearchDialog) {
        var name by remember { mutableStateOf(settings.customSearchName) }
        var template by remember { mutableStateOf(settings.customSearchTemplate) }
        AlertDialog(
            onDismissRequest = { showCustomSearchDialog = false },
            title = { Text("Custom Search Engine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text("Use %s where your search query should be placed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = template, onValueChange = { template = it }, label = { Text("Search URL template") }, placeholder = { Text("https://search.example.com/?q=%s") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (template.contains("%s") || template.startsWith("https://")) {
                        onUpdateSettings {
                            it.copy(
                                searchEngine = SearchEngine.CUSTOM.id,
                                customSearchName = name.trim().ifBlank { "Custom" },
                                customSearchTemplate = template.trim()
                            )
                        }
                        showCustomSearchDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCustomSearchDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSetPinDialog) {
        var pin by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showSetPinDialog = false },
            title = { Text(if (settings.historyLockEnabled) "Change History PIN" else "Enable History Lock") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text("Enter a 4-digit code to lock real history behind harmless sample entries.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) { pin = it; err = null } },
                        label = { Text("4-digit code") },
                        isError = err != null,
                        supportingText = err?.let { m -> { Text(m) } },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (pin.length != 4) err = "Enter exactly 4 digits"
                    else { onSetupHistoryPin(pin); showSetPinDialog = false }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSetPinDialog = false }) { Text("Cancel") } }
        )
    }

    if (showClearDataDialog) {
        var clearCookies by remember { mutableStateOf(true) }
        var clearCache by remember { mutableStateOf(true) }
        var clearHistory by remember { mutableStateOf(true) }
        var clearStorage by remember { mutableStateOf(false) }
        var clearPermissions by remember { mutableStateOf(false) }
        var clearArchives by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("Clear browsing data") },
            text = {
                Column {
                    ClearDataCheckRow("Cookies & sign-ins", clearCookies) { clearCookies = it }
                    ClearDataCheckRow("Cache & form data", clearCache) { clearCache = it }
                    ClearDataCheckRow("Browsing history", clearHistory) { clearHistory = it }
                    ClearDataCheckRow("Web storage & IndexedDB", clearStorage) { clearStorage = it }
                    ClearDataCheckRow("Site permissions", clearPermissions) { clearPermissions = it }
                    ClearDataCheckRow("Saved offline pages", clearArchives) { clearArchives = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onClearBrowsingData(clearCookies, clearCache, clearHistory, clearStorage, clearPermissions, clearArchives)
                    showClearDataDialog = false
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showClearDataDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AboutMobcobDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = { MobcobLogoBadge(badgeSize = 54.dp, cornerRadius = 16.dp) },
        title = {
            Text(
                "Mobcob Browser",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "By Fons Publicus Org · v2.0",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Fast, private browser with Split-Pane DevTools, 1,000+ Web APIs, True OLED & B&W modes, and AES-256 history vault.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = MaterialTheme.colorScheme.primary)
            }
        }
    )
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                IconBadge(icon, accent, badgeSize = 32.dp, iconSize = 18.dp)
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .bouncePress(pressedScale = 0.98f) { onCheckedChange(!checked) }
            .padding(vertical = 3.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm)
    ) {
        IconBadge(icon, accent, badgeSize = 34.dp, iconSize = 18.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsLinkRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .bouncePress(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm)
    ) {
        IconBadge(icon, accent, badgeSize = 34.dp, iconSize = 18.dp)
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ClearDataCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
