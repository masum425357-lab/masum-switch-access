# Masum Switch Access

![Android Build](https://github.com/masum425357-lab/masum-switch-access/actions/workflows/android-build.yml/badge.svg)

An Android accessibility app for button phones. It maps physical buttons to:

- Next item
- Previous item
- Scroll forward
- Scroll backward
- Select / Click

## How to use

1. Install and open the app.
2. Tap **Open Accessibility Settings** and enable **Masum Switch Access**.
3. Return to the app.
4. Tap an action, then press the physical button you want to assign.
5. Use the assigned buttons in other apps.

## Automatic release APK

Every push to `main` automatically:

1. Sets a new version from the GitHub run number.
2. Builds `app-release.apk`.
3. Shows success or failure in the Actions tab.
4. Keeps the full build log and uploads it if the build fails.
5. Uploads the release APK as a workflow artifact.
6. Creates a GitHub Release tagged `v1.0.<run_number>`.
7. Deletes older releases and their tags.

You can also start a build manually from **Actions → Android Build & Release → Run workflow**.

## Download APK

Open the **Releases** section of this repository and download the APK from the latest release.

## Notes

- Power, Home, Back, and Recents may be reserved by Android.
- Some device manufacturers block certain key events.
- The app needs the Accessibility Service permission to perform actions in other apps.
- The release APK is currently signed with the Android debug key so it can be installed directly. For Play Store distribution, replace it with a private release keystore.

## Build locally

Open the project in Android Studio and run the `app` configuration.
