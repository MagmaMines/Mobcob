# Mobcob Browser Architecture

## Package Layout (`app/src/main/java/com/example/`)

| Package | Responsibility |
| :--- | :--- |
| `MainActivity.kt` | Edge-to-edge host activity, custom theme bootstrap, dynamic shortcuts, and view model wiring |
| `data/` | Immutable UI/domain models (`BrowserModels.kt`), `BrowserDatabase` (Room DAOs & entities), encrypted storage helpers, `SettingsStore` (DataStore) |
| `engine/` | `MobcobWebViewFactory` (WebView setup, JS bridges for UI polish, link tap interception, Web API inspector, media state, text-area input bar), `UrlHelper`, `SecurityScanner`, `ContentBlocker`, `ReadabilityExtractor`, `BrowserWorkerPool` |
| `viewmodel/` | `BrowserViewModel` — reactive `StateFlow` state holder managing tabs, omnibox suggestions, undo stack, downloads, vault lock, and split-pane state |
| `ui/` | `BrowserScreen` (responsive navigation, adaptive Chrome/Rail/Desktop tab strip, split-pane layout, omnibox overlay) & modular `ui/components/` (`StartPage`, `BrowserChrome`, `BrowserMenuSheet`, `SettingsSheet`, `DevToolsSheet`, `DiagnosticsSheet`, `DownloadsOfflineSheet`, `BookmarksSheet`, `HistorySheet`, `PasswordsSheet`, `AccountsSheet`, `SiteInfoSheet`, `ReaderModeSheet`, `PythonLabScreen`, `WebNativeOverlays`, `WebMediaBar`, `AnimatedChromeIcons`, `MotionComponents`) |
| `ui/theme/` | Curated `ThemePalette` definitions, OLED pure-black mode, typography, spacing scale (`Space`), and WCAG contrast helper (`contrastOn`) |

## Internal Routes

- `mobcob://home` — Custom start page with wallpapers, draggable/lockable speed dial shortcuts, recent history, and quick navigation pills.
- `mobcob://python` — Client-side Python environment running in WebAssembly.

## Build & Verification

- Verify compilation cleanly with `./gradlew :app:assembleDebug`
- Run Robolectric & JVM tests with `./gradlew :app:testDebugUnitTest`
