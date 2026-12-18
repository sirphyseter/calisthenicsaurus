# Calisthenicsaurus

Android app for my 8-week calisthenics starter plan (`aloy-calisthenics-plan.md`).

- Runs a strength session one exercise at a time and logs it as I go.
- Suggests steps up and steps down by the plan's rules. I accept or decline each one.
- Stores everything on the phone. The app has no internet permission.

## Build

| Step | Command |
|---|---|
| Tests | `./gradlew :rules:test :app:testDebugUnitTest` |
| APK | `./gradlew :app:assembleDebug` |
| APK location | `app/build/outputs/apk/debug/app-debug.apk` |

Requirements: JDK 17 or newer, Android SDK with platform 36, `local.properties` with `sdk.dir=<path to the SDK>`.

## Install on my phone

1. Copy `app-debug.apk` to the phone.
2. Open it in the file manager.
3. Allow "install unknown apps" for the file manager when Android asks.
4. Open "Calisthenicsaurus".

Needs Android 8.0 or newer.

## Layout

| Path | Content |
|---|---|
| `rules/` | Pure Kotlin: plan numbers, suggestion rules, session flow, CSV export. No Android code |
| `app/` | Android app: database, screens, reminder |
| `docs/superpowers/specs/` | Design |
| `docs/superpowers/plans/` | Implementation plan |

## Tested and not tested

| Area | State |
|---|---|
| Plan rules | Unit tests in `rules/` |
| Database and repository | Tests on a simulated Android (Robolectric) |
| Screens | A simulated run-through: first start, full session, tired session, stopped exercise, skipped day, all tabs |
| Real phone | Not tested |
| Notification delivery | Not tested |
| Vibration at the end of the rest timer | Not tested |
| How the screens look | Not checked by anyone yet |

## Permissions

| Permission | Why |
|---|---|
| `POST_NOTIFICATIONS` | The optional next-day question |
| `VIBRATE` | One short buzz when the rest timer ends |
| `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE` | Added by Android's WorkManager library, which delivers that notification. The app does not use the network |
