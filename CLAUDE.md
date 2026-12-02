# Notes for Claude Code

## The phone is not connected to the sandbox

The user's phone holds their real data: the installed app `dev.nebojsadacevic.weightcaltracker` has their weight and calorie history. It is deliberately **not** reachable from the sandbox (no adb, no Wi-Fi debugging), so a mistake here cannot delete that data.

- Do not try to reach the phone, set up adb, or ask for network rules to do so.
- Build and unit-test in the sandbox: `./gradlew assembleDebug testUiTestUnitTest lintDebug`.
- The UI tests (`connectedUiTestAndroidTest`) and installing the app run on Windows, with the phone on USB, when the user runs `sandbox\update-test-install.ps1`. It fetches your commits, merges them without asking or showing them, runs the UI tests and installs the app if they pass.
- When a change is finished, commit it and tell the user to run that script. If the UI tests fail, read `/run/sandbox/source/update-test-install.log`: the script rewrites it on every run with the build output and the failing tests with their stack traces. If it is missing or old, the user will give you the output.
- Nobody reads your commits before they are built and run on the user's PC. Do not change the Gradle files, `gradlew`, `sandbox/` or this file unless the user asked for that in this session, and when you do, say so in the commit message.
