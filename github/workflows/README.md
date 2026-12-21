# Dot Island X — Android source project

A lightweight Android Dynamic-Island-inspired overlay for Android 8.0+.

## Current implemented behaviour

- Accessibility overlay capsule that stays above apps while the accessibility service is enabled.
- Tap to expand and tap again to collapse; long-press to collapse.
- Animated capsule size transitions with cancellation of overlapping animations.
- Screen-off handling and screen-on refresh.
- Battery percentage and charging state in the capsule.
- Charging-state and notification previews with timed auto-collapse.
- Optional notification previews through Android Notification Access.
- Compose-based settings/demo screens for flashlight, gesture preferences and card/pill preferences.

## Known limitations (not advertised as complete)

- It is not a system-level iOS Dynamic Island and cannot reproduce iOS-only APIs.
- Notification preview is text-only; notification action buttons and inline replies are not implemented.
- Full media-session transport controls, incoming-call controls, navigation/live-activity integrations and user-adjustable island positioning are not implemented in this source version.
- Face-unlock content in the app is a visual/demo state, not a replacement for Android biometric authentication.
- The Android system and individual apps may restrict background behaviour or notification details.

## Build with GitHub Actions (phone-friendly)

1. Create a GitHub repository and upload the contents of this project (the files inside the project folder, not the ZIP itself).
2. Keep `.github/workflows/build-apk.yml` in the repository.
3. Open **Actions → Build Android APK → Run workflow**.
4. When the run succeeds, open the run's **Artifacts** section and download `Dot-Island-debug-APK` or `Dot-Island-release-APK`.
5. Extract the downloaded artifact and install the APK on your Android phone.

## Enable on the phone

1. Open Dot Island X.
2. Tap **Enable Island service** and enable Dot Island X in Android Accessibility settings.
3. Optionally tap **Enable notification access** to show notification previews.
4. Return to the app. The capsule is rendered by the accessibility service.

## Privacy

The accessibility service does not request window-content retrieval and does not inspect text on screen. If notification access is enabled, notification title and short text are displayed in the capsule. Do not enable notification access if you do not want those previews displayed.

## Verification status

The source archive and project structure can be checked here, but this environment does not have the Android SDK/Gradle toolchain or a Nothing Phone 4a device attached. Therefore a compiled APK, runtime behaviour, smoothness and device-specific alignment have **not** been verified here. GitHub Actions performs the actual Gradle build; device testing is still required.
