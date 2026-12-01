# DroidPad for Mac

Use an Android phone as a Bluetooth mouse, trackpad surface and keyboard for a Mac. The phone sends standard mouse and keyboard reports. It handles its own touch gestures and translates them into scrolling and Mac shortcuts.

[Download the Android APK](https://github.com/Tolstoyj/MacTrack/releases/latest/download/DroidPad.apk) · [Release notes and checksums](https://github.com/Tolstoyj/MacTrack/releases/latest) · [DroidPad at Deep Play Studio](https://www.deepplaystudio.co.uk/case-studies#droidpad-companion)

![DroidPad trackpad and physical click controls captured on a Galaxy S25](docs/images/droidpad-trackpad-s25.webp)

## Connect for the first time

1. Download **DroidPad.apk** on your phone, tap the file and choose **Install**. If Android prompts you, allow your browser or file manager to install this APK. Open **DroidPad**. You need Android 10 or later and a phone that supports the Bluetooth HID Device profile.
2. Tap **Pair with Mac** and allow the requested Bluetooth access and visibility. The phone shows the name to look for and the time remaining.
3. On your Mac, open **System Settings → Bluetooth**. Under **Nearby Devices**, find the phone name shown by DroidPad and choose **Connect**. Confirm matching codes if prompted. The phone opens the landscape trackpad when the HID connection is ready.

For subsequent sessions, open DroidPad on the phone. With auto-reconnect enabled it tries the last Mac. You can also tap **Reconnect** or choose another saved Mac. Wi-Fi and USB debugging are only needed for developer installation.

## Use the surface

| Control | Action |
| --- | --- |
| Slide one finger | Move the Mac pointer. |
| Left click / Right click | Press the corresponding on-screen button. Hold Left click and move a second finger on the surface to drag. |
| Tap the surface | Left-click when tap-to-click is enabled. |
| Two fingers | Slide to scroll. A stationary two-finger tap can right-click when enabled. |
| Keyboard | Open shortcuts, QWERTY, numbers, function keys or navigation keys. |
| Mac controls | Access media, volume and supported brightness controls. |
| Pointer modes | Choose the touch surface or an available sensor-based mode. |

Use the gear on the connection screen to adjust gestures, sensitivity and reconnection. Brightness, media shortcuts and desktop gestures depend on the Mac, its keyboard shortcuts and the connected display.

## Optional nearby notification on the Mac

The phone works through the Mac’s Bluetooth settings on its own. **DroidPad Nearby** adds a local notification when a phone explicitly starts a pairing session. Open the Mac companion, click **Start listening**, and allow Bluetooth and notifications. Clicking the notification opens Bluetooth settings. The Mac and phone still handle the pairing confirmation.

The extension uses a project-specific Bluetooth Low Energy service UUID. It broadcasts during the Android pairing window and stops when a host connects or the session ends. Pointer and keyboard input travel over the separate Bluetooth HID connection. If a phone lacks LE advertising or the Mac suppresses banners, use Bluetooth settings directly. The companion requires macOS 13 or later. To build it on your own Mac with Xcode Command Line Tools installed, run:

```sh
./macos/build.sh
open macos/build/DroidPadNearby.app
```

## Build and test Android

Open the checkout in Android Studio with JDK 17 or newer and Android SDK 36 installed. The Gradle wrapper selects the project’s build tools.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
./gradlew :app:installDebug
./gradlew :app:connectedDebugAndroidTest
```

The debug APK is under `app/build/outputs/apk/debug/`. Instrumentation tests need an authorised device. To test real Bluetooth input and Mac discovery, use a physical phone with the HID Device profile and a Bluetooth-enabled Mac.

## Troubleshooting

- **The phone is missing on the Mac.** Check that Bluetooth is on at both ends. Start a fresh pairing window, then look for the exact name shown on the phone. A saved device is listed separately from nearby devices in macOS.
- **The wrong Mac was selected.** Return to the connection screen, tap **Disconnect**, then select the desired saved Mac or start new pairing. Manage system pairings in Bluetooth settings.
- **Nearby alerts are quiet.** Check the companion’s status, macOS notification permissions and Focus. You can always start the connection from Bluetooth settings.
- **No input after reconnecting.** Verify that the trackpad shows the connected host, then reconnect from the phone. If pairing records disagree on the two devices, remove only the affected pair in system settings and pair again.

[Release history](CHANGELOG.md) · [Contributor guide](CONTRIBUTING.md) · [Release process](SETUP_GITHUB.md) · [MIT licence](LICENSE)
