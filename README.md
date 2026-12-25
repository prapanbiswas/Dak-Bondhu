# Dak Bondhu (ডাক বন্ধু)

![Build and Release APK](../../actions/workflows/release.yml/badge.svg)

A vintage postcard-themed Android tracker for Bangladesh Post international and domestic mail, built with Kotlin, Jetpack Compose, Room, WorkManager, and Jsoup.

## Download and install

1. **Find the APK:** Open the **Releases** tab of this repository on GitHub and select the **Latest** release.
2. **Download the files:** Under **Assets**, download `DakBondhu-v<version>-build<number>.apk` and `SHA256SUMS.txt`.
3. **Verify the checksum (recommended):**
   - **Linux / macOS:**
     ```bash
     sha256sum -c SHA256SUMS.txt
     ```
     (On macOS, if `sha256sum` is not installed, run `shasum -a 256 -c SHA256SUMS.txt`.)
   - **Windows (PowerShell):**
     ```powershell
     Get-FileHash .\DakBondhu-v<version>-build<number>.apk -Algorithm SHA256
     ```
     Compare the printed hash with the value in `SHA256SUMS.txt`.
4. **Install on Android:**
   - Open the downloaded `.apk` file on your Android device (Android 8.0 / API 26 or newer).
   - If prompted, tap **Settings** and enable **Allow from this source** for your browser or file manager.
   - Return and tap **Install**.

> **Updating over an existing install:** Android only installs an update on top of an older version if both APKs were signed with the **same signing key**. The repository includes a persistent signing certificate (`debug.keystore.base64`, valid through 2054) so all GitHub Releases update seamlessly over previous builds without needing to uninstall or losing saved data. If you configure custom `KEYSTORE_BASE64` production secrets in GitHub repository settings, releases signed with your production key will update smoothly across all your releases.

## Automated releases

- Every push to `main` (except changes limited to `*.md`, `docs/**`, or `LICENSE`) and every pushed tag matching `v*` runs the **Build and Release APK** workflow, which executes unit tests and lint before publishing a signed release APK and `SHA256SUMS.txt`.
- Tags ending in `-alpha`, `-beta`, or `-rc` are published as pre-releases.
- Every pull request to `main` runs **Pull Request Build Check** (unit tests, lint, and debug build) without creating a release.
