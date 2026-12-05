# APK Builder AI — Android starter project

Version 0.1. Native Android application built with Android Gradle Plugin.

## Current prototype
- Native Android interface.
- HTML file picker.
- HTML preview.
- Exports a standalone Android Gradle project ZIP containing the selected HTML as `assets/index.html`.
- Includes the blue hammer launcher icon.
- GitHub Actions workflow builds the APK artifact.

## Build
Requires JDK 17, Android SDK 35 and Gradle 8.9: `gradle assembleDebug`

## Planned next steps
1. Connect the app to a secure build service so it can submit projects and retrieve APKs automatically.
2. Add AI provider configuration and prompt-to-app generation.
3. Add project history, app name/icon configuration and build status.

Do not put a personal GitHub token or AI API key directly in the Android source code.
