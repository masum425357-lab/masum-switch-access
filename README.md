# Masum Switch Access

![Android Build](https://github.com/masum425357-lab/masum-switch-access/actions/workflows/android-build.yml/badge.svg)

An Android accessibility app for button phones. It maps physical buttons to:

- Next item
- Previous item
- Scroll down
- Scroll forward
- Scroll up / backward
- OK / Select
- Toggle selected screen reader (hold)
- System accessibility shortcut (hold)
- Screen reader settings

## Main screen

The main screen has:

- **Switch Access** on/off switch
- **Settings** button

The on/off switch enables or disables the saved physical-button mappings without deleting them.

## Button settings

Open **Settings** and tap an action, then press the physical button you want to use. Mappings are saved in SharedPreferences.

## Screen reader list and direct toggle

Open **Settings → Screen reader** to see installed screen readers. Tap one to select it, then assign a physical button to **Toggle selected screen reader (hold)**.

Holding the assigned button toggles the selected screen reader on or off. A short press is reserved for the button's normal system behavior where the device allows it.

Direct toggling requires a one-time ADB permission:

```bash
adb shell pm grant com.masum.switchaccess android.permission.WRITE_SECURE_SETTINGS
```

After granting this permission, the app can update Android's enabled accessibility service list directly. If the permission is missing, the app shows a toast instead of changing anything.

## System accessibility shortcut

The **System accessibility shortcut (hold)** action triggers Android's own accessibility shortcut, the same mechanism used by holding both volume keys. On Android 12 and newer it toggles the service selected in Android Settings. If the shortcut is not configured, the app opens Accessibility Settings.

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
