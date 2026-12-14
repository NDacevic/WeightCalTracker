# Notes for Claude Code

## The phone is not connected to the sandbox

The user's phone holds their real data: the installed app `dev.nebojsadacevic.weightcaltracker` has their weight and calorie history. It is deliberately **not** reachable from the sandbox (no adb, no Wi-Fi debugging), so a mistake here cannot delete that data.

- Do not try to reach the phone, set up adb, or ask for network rules to do so.
- Build and unit-test in the sandbox: `./gradlew assembleDebug testUiTestUnitTest lintDebug`.
- The UI tests (`connectedUiTestAndroidTest`) and installing the app run on Windows, with the phone on USB, when the user runs `sandbox\update-test-install.ps1`. It fetches your commits, merges them without asking or showing them, runs the UI tests and installs the app if they pass.
- When a change is finished, commit it and tell the user to run that script. If the UI tests fail, read `/run/sandbox/source/update-test-install.log`: the script rewrites it on every run with the build output and the failing tests with their stack traces. If it is missing or old, the user will give you the output.
- Nobody reads your commits before they are built and run on the user's PC. Do not change the Gradle files, `gradlew`, `sandbox/` or this file unless the user asked for that in this session, and when you do, say so in the commit message.

## Architecture principles

Layers (packages `data/`, `domain/`, `ui/`):
1. `domain/` is plain Kotlin: only `kotlin.*`, `kotlinx.coroutines` and `java.*` imports; no Android, Room or DataStore.
2. `domain/` depends on nothing else in the app: it never imports `data/` or `ui/`.
3. `ui/` reaches stored data only through `LogRepository`, `GoalRepository` and `SettingsRepository`, never DAOs, `AppDatabase` or DataStore.
4. Room stays in `data/`: entities and DAOs do not leave it; repositories return domain models (`Mappers.kt`).

Where logic lives:
5. Calculations (statistics, trend, goals, burn, targets) are pure functions in `domain/`.
6. A ViewModel only combines flows, calls `domain/` and holds UI state; it has no business rules of its own.
7. Composables only draw a finished state and send events up; they do not calculate, validate or read stores.
8. Text, units and string resources are formatted in `ui/` (`Formats`, `UiText`), never in `domain/`.

State and data flow:
9. One ViewModel per screen, created through `AppViewModels`.
10. ViewModels expose read-only `StateFlow`; mutable state stays private.
11. Only `Today` reads the clock; nothing else calls `LocalDate.now()`, `System.currentTimeMillis()` or the like.
12. Dependencies are created once in `WeightCalApplication` and passed in through constructors: no DI framework, no global mutable singletons.

Tests and size:
13. Every ViewModel has a unit test in `src/test` that uses fakes.
14. Every `domain/` file with logic has a unit test.
15. Dispatchers, clocks and scopes are constructor parameters, so that tests can replace them.
16. Keep files and composables small enough to read in one go; split a screen by card or section when it grows (no fixed line limit).
