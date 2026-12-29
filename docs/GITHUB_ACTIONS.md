# GitHub Actions Direct APK Pipeline

This repository includes an automated workflow at `.github/workflows/build-apk.yml` that compiles **Mobcob Browser** and publishes an installable `.apk` file directly without wrapping it in a `.zip`.

## Why Direct `.apk` via Releases?

GitHub Actions' built-in `actions/upload-artifact` always compresses workflow artifacts into a `.zip` file (for example, `MobcobBrowser.apk.zip`). To give you a **true `.apk` download** ready to open on Android immediately, the workflow publishes `MobcobBrowser.apk` directly to **GitHub Releases**:

- **Direct link on every push to `main` / `master`:**
  `https://github.com/<your-username>/<your-repo>/releases/download/latest/MobcobBrowser.apk`
- **Versioned tags (`v1.0.0`, etc.):**
  `https://github.com/<your-username>/<your-repo>/releases/download/v1.0.0/MobcobBrowser.apk`

## How to Run

1. Push the repository to GitHub (the workflow runs automatically on `main` or `master`).
2. Or go to the **Actions** tab in GitHub, select **Build Mobcob Browser APK**, and click **Run workflow**.
3. Once the job finishes (~2–4 minutes), open the **Releases** tab on the right sidebar of your repository and tap **`MobcobBrowser.apk`** to download the raw APK file.

## Optional: Enable Signed Release APKs

By default, the workflow generates and publishes `MobcobBrowser.apk` (signed with the project debug key from `debug.keystore.base64` so it installs cleanly on any Android device with Unknown Sources enabled).

If you also want a Play Store / upload-key signed **`MobcobBrowser-release.apk`** attached to releases, add these three secrets under **Settings → Secrets and variables → Actions**:

| Secret Name | Value |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64 string of your `.jks` upload keystore (`base64 -w 0 my-upload-key.jks`) |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password for alias `upload` |
