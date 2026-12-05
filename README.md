# APK Builder AI

Android app for importing HTML, previewing it and exporting a ready-to-build Android Gradle project.

## Current features
- Native Android interface (not a WebView wrapper for the builder itself).
- Select an HTML file and preview it.
- Export a Gradle project ZIP with the HTML bundled as `app/src/main/assets/index.html`.
- Blue hammer launcher icon.
- GitHub Actions build for APK Builder AI itself.
- Separate GitHub Actions workflow for building an imported project ZIP.

## Build APK from an exported project

1. In APK Builder AI, choose an HTML file and export the Gradle project ZIP.
2. In this GitHub repository, create the folder `build-input` if it does not exist.
3. Upload the exported ZIP into that folder and name it exactly `project.zip`.
4. Commit the upload to the default branch. The workflow **Build Android APK from uploaded project** starts automatically.
5. Open the Actions tab, open the latest run, wait for it to finish, and download the `generated-android-apk` artifact ZIP.
6. Extract that artifact ZIP; it contains the installable debug APK.

You can also start the workflow manually from Actions, but `build-input/project.zip` must already be present.

## Requirements
The cloud workflow uses JDK 17, Android SDK 35 and Gradle 8.9. No AI API key is needed for HTML-to-APK builds.

## Security
Do not put GitHub personal access tokens, passwords, or AI API keys into the Android app or source code. This first cloud-build flow uses GitHub's own repository upload and Actions permissions rather than embedding credentials in the APK.

## Not implemented yet
- One-tap upload/build/download directly inside the Android app.
- AI generation from a text description.
- Custom app name, icon and version editor.
