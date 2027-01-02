# Masum Switch Access

An Android accessibility app for button phones. It has no launcher icon and is opened from Android Accessibility settings.

## Open the app

1. Open Android **Settings**.
2. Open **Accessibility**.
3. Open **Installed apps** or **Downloaded apps**.
4. Tap **Masum Switch Access**.
5. Tap **Settings** to assign buttons.

The accessibility service must be enabled before the app can capture physical buttons.

## Screen reader toggle

In **Settings**, the **Screen reader** section lists installed screen readers. Tap one to select it.

Assign a physical button to **Toggle selected screen reader (hold)**. A short press passes through to the phone's normal button action. Holding the button for about 0.8 seconds opens the selected reader's accessibility details page and presses its toggle switch. Holding it again reverses the state.

Because the key-down event is passed through, a long press may also trigger the button's normal action on some devices.

Android may show an **Allow** confirmation when turning a screen reader on. The app tries to press the positive button automatically. If the system blocks it, confirm once manually.

## Button mappings

- Next item
- Previous item
- Scroll down
- Scroll forward
- Scroll up / backward
- OK / Select
- Toggle selected screen reader (hold)
- System accessibility shortcut (hold)
- Screen reader settings

Mappings are saved in SharedPreferences.

## Automatic release APK

Every push to `main` automatically builds `app-release.apk`, uploads it as a workflow artifact, and creates a GitHub Release. Download the latest APK from **Releases**.
