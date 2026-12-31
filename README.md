# Masum Switch Access

![Android Build](https://github.com/masum425357-lab/masum-switch-access/actions/workflows/android-build.yml/badge.svg)

An Android accessibility app for button phones. It maps physical buttons to:

- Next item
- Previous item
- Scroll down
- Scroll forward
- Scroll up / backward
- OK / Select
- Screen reader shortcut (hold)
- Screen reader settings

## Main screen

The main screen has:

- **Switch Access** on/off switch
- **Settings** button

The on/off switch enables or disables the saved physical-button mappings without deleting them.

## Button settings

Open **Settings** and tap an action, then press the physical button you want to use. Mappings are saved in SharedPreferences.

## Screen reader on/off

Use **Screen reader shortcut (hold)** to trigger Android's own accessibility button with a held physical button. First configure it in Android Settings:

1. Open **Settings → Accessibility**.
2. Open **Accessibility shortcuts** or **Accessibility button**.
3. Select the screen reader you want, such as TalkBack.
4. Return to Masum Switch Access and assign a physical button to **Screen reader shortcut (hold)**.

A short press does nothing. Hold the assigned button for about 0.8 seconds and the system accessibility button fires once. Release the button before holding it again.

This works on Android 12 and newer. On older Android versions the app opens Accessibility Settings instead.

## Automatic release APK

Every push to `main` automatically:

1. Sets a new version from the GitHub run number.
2. Builds `app-release.apk`.
3. Shows success or failure in the Actions tab.
4. Keeps the full build log and uploads it if the build fails.
5. Uploads the release APK as a workflow artifact.
6. Creates a GitHub Release tagged `v1.0.<run_number>`.
7. Deletes older releases and their tags.

## Download APK

Open the **Releases** section of this repository and download the APK from the latest release.
