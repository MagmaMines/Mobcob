<p align="center">
  <img src="app/src/main/res/drawable/ic_mobcob_logo.png" alt="Mobcob Browser Logo" width="88" />
</p>

<h1 align="center">Mobcob Browser</h1>

<p align="center">
  <strong>Fast, private, developer-ready Android web browser by Fons Publicus Org</strong><br/>
  Built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, and Chromium WebView.
</p>

---

## Direct APK Download (No ZIP)

Every push to `main` / `master` or tag `v*` automatically builds the installable Android APK via **GitHub Actions** and publishes it directly to **GitHub Releases** as an uncompressed `.apk` file:

- Open **Releases** in this repository and download **`MobcobBrowser.apk`** directly (not wrapped in `.zip`).
- You can also trigger a build manually anytime under **Actions → Build Mobcob Browser APK → Run workflow**.

> **Why Releases instead of workflow Artifacts?**
> GitHub Actions' workflow Artifacts endpoint always forces downloads into a `.zip` archive. Publishing to **GitHub Releases** serves the raw **`MobcobBrowser.apk`** file directly so Android can install it immediately.

---

## Key Features

- **Fast Browsing & Multi-Tab Pool:** Swipeable omnibox tab switching, responsive phone/tablet layouts, split-pane side docking, and desktop mode toggle.
- **Home Speed Dial Controls:** Drag-and-drop shortcut reordering, drag-to-remove with undo, plus touch menu options to **Rename**, **Lock Position**, or **Delete**.
- **Privacy & Security:**
  - Ad, tracker, popup, and 3rd-party cookie blocking with per-site toggles.
  - Pre-download & URL heuristic security scanner (`SecurityScanner`) plus verified `mobcob://home` start page badge.
  - **Private Mode** sessions, instant **Panic Burn**, 4-digit **History Vault Lock** with decoy mode, AES-256 history encryption at rest, and tracking parameter stripping (`utm_*`, `fbclid`, `gclid`, `si`, `igshid`) on copy/share.
- **Chrome-Grade Page Tools:**
  - Live page zoom stepper (`75%–160%`), Find in Page, Reader Mode, Read Aloud (with text-selection action + WAV export), Active Tab Media bar, Mute Page, Translate, Print/PDF, Save Offline, and Optional Link Long-Press / Click Action Panel.
  - Instant 1-tap **Undo** across closed tabs, deleted shortcuts, history, offline pages, downloads, and password vault entries.
- **Appearance & Customization:**
  - Curated theme palettes, custom accent color picker, **True OLED `#000000` Dark Mode** (preserving webpage media), **Black & White (Grayscale)** mode, and custom photo/video homepage wallpapers with framing & dim scrim controls.
- **Built-In Developer Tools (`DevTools`) & Diagnostics:**
  - Split-pane JavaScript console, DOM inspector/highlighter, storage & cookie editor, live **155+ Web API specs** & **1,000+ global `window` object** inspector.
  - **`mobcob://python` Lab:** Run Python packages (`NumPy`, `Pandas`, `Polars`) in WebAssembly inside a browser tab.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| Language | Kotlin |
| UI Framework | Jetpack Compose & Material Design 3 |
| Local Persistence | Room (`History`, `Bookmarks`, `Downloads`, `SitePermissions`, `Vault`) & DataStore (`Settings`) |
| Web Engine | Android `WebView` + custom JS bridges (`MobcobWebViewFactory`) |
| Image Loading | Coil (`SubcomposeAsyncImage` with DuckDuckGo favicon lookup) |
| Build Toolchain | Android Gradle Plugin `9.1.1`, Gradle `9.3.1`, `compileSdk 37`, `minSdk 24` |

---

## Building Locally

### Prerequisites
- JDK 21
- Android SDK (compileSdk `37`, `minSdk 24`)

### Debug APK
```bash
# Ensure debug.keystore and .env exist
base64 -d debug.keystore.base64 > debug.keystore   # only if debug.keystore is not present
cp -n .env.example .env

# Build APK
./gradlew :app:assembleDebug
```
Output APK:
`app/build/outputs/apk/debug/app-debug.apk`

### Signed Release APK (CI or Local)
Set the following environment variables (or configure them as GitHub Repository Secrets for CI):
- `KEYSTORE_BASE64` (base64-encoded `.jks` keystore; CI writes it to `my-upload-key.jks`)
- `STORE_PASSWORD`
- `KEY_PASSWORD`

Then run:
```bash
./gradlew :app:assembleRelease
```
Output APK:
`app/build/outputs/apk/release/app-release.apk`

---

## Documentation

- [GitHub Actions & Direct APK Guide](docs/GITHUB_ACTIONS.md)
- [Project Architecture & Modules](docs/ARCHITECTURE.md)

---

*Mobcob Browser · Fons Publicus Org*
