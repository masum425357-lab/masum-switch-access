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

## Automatic build and release

Every push to `main` automatically:

1. Builds the debug APK.
2. Shows success or failure in the Actions tab.
3. Keeps the full build log.
4. Uploads the APK as a workflow artifact.
5. Deletes the previous `latest` release.
6. Creates a new `latest` release with the freshly built APK.

You can also start a build manually from **Actions → Android Build & Release → Run workflow**.

## Notes

- Power, Home, Back, and Recents may be reserved by Android.
- Some device manufacturers block certain key events.
- The app needs the Accessibility Service permission to perform actions in other apps.
- The automatic release currently uses the debug-signed APK so it can be installed directly. For Play Store distribution, add a release keystore in GitHub Secrets.

## Build locally

Open the project in Android Studio and run the `app` configuration.
