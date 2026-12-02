# Notes for Claude Code

## The phone is not connected to the sandbox

The user's phone holds their real data: the installed app `dev.nebojsadacevic.weightcaltracker` has their weight and calorie history. It is deliberately **not** reachable from the sandbox (no adb, no Wi-Fi debugging), so a mistake here cannot delete that data.

- Do not try to reach the phone, set up adb, or ask for network rules to do so.
- Build and unit-test in the sandbox: `./gradlew assembleDebug testUiTestUnitTest lintDebug`.
- The UI tests (`connectedUiTestAndroidTest`) and installing the app run on Windows, with the phone on USB, when the user runs `sandbox\update-test-install.ps1`. It fetches your commits, shows the diff, asks before merging, runs the UI tests and installs the app if they pass.
- When a change is finished, commit it and tell the user to run that script. If the UI tests fail, the user will give you the output.
