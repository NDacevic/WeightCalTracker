# Notes for Claude Code

## Debugging the phone from the sandbox

The sandbox can be connected to the user's phone with adb over Wi-Fi (`sandbox/phone.ps1`). The phone holds the user's **real data**: the installed app `dev.nebojsadacevic.weightcaltracker` has their weight and calorie history, and uninstalling it or clearing its data deletes that history for good.

- **Before the first adb command of a session, ask the user whether they have exported a backup from the app** (Settings > export), and wait for a yes. Do not touch the phone until they confirm.
- Install, run and debug only the test build, `dev.nebojsadacevic.weightcaltracker.uitest` (build type `uiTest`): `./gradlew installUiTest`, `installUiTestAndroidTest` or `connectedUiTestAndroidTest`. It has separate data.
- **Never** uninstall the real app, clear its data (`pm clear`, `adb uninstall`, "Clear data") or reinstall it. That rules out the Gradle tasks `installDebug`, `installRelease`, `uninstallAll`, `uninstallDebug` and `uninstallRelease`. Builds made in the sandbox are signed with a debug key, so installing the real application ID fails with a signature mismatch. Do not try to get around that by uninstalling: stop and tell the user.
- Do not use `adb shell input`, screen capture or screen recording, and do not read or change other apps or files on the phone, unless the user asks for that in this session.
- Read `logcat` only for this app: `adb logcat --pid=$(adb shell pidof -s dev.nebojsadacevic.weightcaltracker.uitest)`.
- When done, tell the user, so that they can run `sandbox\phone.ps1 -Stop`.
