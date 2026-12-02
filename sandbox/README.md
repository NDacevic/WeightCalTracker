# Docker Sandboxes setup

Claude Code works without asking before each command, inside a Docker Sandboxes (`sbx`) virtual machine that is apart from this PC. You can use it in the terminal, or in VS Code in your browser, which runs inside the same sandbox.

This replaced an older container setup, which is in the Git history (commit 962ce04).

## First time

1. Docker Desktop (for building the image only), `sbx` and `sbx login` are done.
2. Run `powershell -ExecutionPolicy Bypass -File sandbox\setup.ps1`. It turns off usage data, blocks the network except a short list of sites, makes a clean copy of the project next to this folder (`WeightCalTracker-sbx-source`), builds the image and creates the sandbox.
3. Sign in to Claude, once: run `sbx run weightcal`, type `/login` and follow the link. Your sign-in stays in Windows, not in the sandbox. Leave with `/exit`.
4. Optional, once signed in: stop the sandbox from opening links in your Windows browser:

   ```powershell
   sbx settings set browser.enabled false
   sbx daemon restart
   ```

   Turn it back on the same way if you need to sign in again.

## Daily use

In the terminal:

```powershell
sbx run weightcal
```

In the browser (VS Code with the Claude panel):

```powershell
powershell -ExecutionPolicy Bypass -File sandbox\start.ps1
```

It starts the sandbox, prints the editor password and opens <http://localhost:8080>. Stop everything with `sbx stop weightcal`.

Do **not** attach desktop VS Code to the sandbox (`sbx setup ssh`, Remote-SSH or Dev Containers). Desktop VS Code does not isolate your PC from what it is attached to.

## Build and test

In the sandbox (ask Claude, or use the editor's terminal):

```bash
./gradlew assembleDebug testUiTestUnitTest lintDebug
```

The phone is not reachable from the sandbox. Install the app and run UI tests from Windows. APKs built in the sandbox are signed with a debug key, so they cannot update the app signed with your personal key.

## Debugging the phone from the sandbox

The sandbox can use the phone over Wi-Fi debugging, so that Claude can run `adb`, install the test build and run the UI tests itself.

**What this gives the sandbox:** control of the phone through adb. It can install and uninstall apps, **delete the real app's data** (uninstalling deletes your weight history), tap and type on the screen while it is unlocked, take screenshots, and read photos and downloads. `CLAUDE.md` tells Claude to use only the `.uitest` test app and never to uninstall the real one, but that is a request, not a barrier. Take a backup export from the app first, connect only while you work, and run `-Stop` afterwards.

1. On the phone, turn on Settings > Developer options > Wireless debugging. The phone and this PC must be on the same Wi-Fi. If you use a VPN on this PC, allow local network access.
2. Open "Pair device with pairing code" on the phone. It shows a pairing port and a six-digit code. Both change each time.
3. Make sure the sandbox is running (`sandbox\start.ps1`, or `sbx run weightcal` open). Then run, and answer the questions:

   ```powershell
   powershell sandbox\phone.ps1
   ```

   It asks for the phone's IP address, the connection port (on the main Wireless debugging screen) and, the first time or after the phone forgot the pairing, the pairing port and code.
4. Claude in the sandbox can now use `adb`, `./gradlew connectedUiTestAndroidTest` and so on.
5. When you are done:

   ```powershell
   powershell sandbox\phone.ps1 -Stop
   ```

The script lets the sandbox reach only the phone's address on the ports you give. The connection port changes each time you switch Wireless debugging off and on, so run the script again then. If the sandbox stops, the connection ends with it.

## Move work between the sandbox and Windows

**Sandbox to Windows.** Commit in the sandbox, then, with the phone connected and unlocked:

```powershell
powershell -ExecutionPolicy Bypass -File sandbox\update-and-test.ps1
```

It fetches the commits, shows the diff and asks before merging, runs the UI tests on the phone and, if they pass, installs the app. To only fetch: `sandbox\get-from-sandbox.ps1`, then `git diff HEAD...sandbox/HEAD` and `git merge sandbox/HEAD`.

Read the diff **before** merging. This is where the agent's work reaches your PC: build files, scripts and tool settings can run code when you build or open the project, and so can source code and tests.

Fetched commits are also kept as `refs/sandboxes/weightcal/*` in `WeightCalTracker-sbx-source`, so they survive removing the sandbox.

**Windows to sandbox.** Commit on Windows. `sandbox\start.ps1` then brings the sandbox's own copy of the project up to date each time you start it, so that it has your latest files and `CLAUDE.md`. It only fast-forwards: if the sandbox's copy has commits of its own, it warns and leaves it, and you fetch and merge them first.

The sandbox's copy does not update while it runs, and a running Claude session only reads `CLAUDE.md` when it starts. To update by hand, run `git -C ..\WeightCalTracker-sbx-source pull` on Windows, then `git pull --ff-only origin main` in the sandbox.

## What the sandbox can reach

| | |
|---|---|
| Files | Its own copy of the project. The clean source copy, read-only. Nothing else on Windows. |
| Network | Only the sites in `sandbox\setup.ps1`. Not this PC, your local network or GitHub. |
| Rights | `sudo` works, but only inside the virtual machine |

See what was blocked, and allow a site:

```powershell
sbx policy log
sbx policy approval ls
sbx policy allow network example.com
```

Anything blocked appears as a pending request in `sbx policy approval ls`. Ignore it, or dismiss it with `sbx policy approval respond <id> --option dismiss`.

## Limits

- **The sandbox can read every file in the source copy.** It is a clean copy of the committed files for that reason. Never commit secrets, and never create the sandbox from your working folder: that would expose `keystore.properties` and `samples\`.
- **SSH agent.** Docker forwards your SSH agent into the sandbox. This PC runs none, so nothing is shared. If you ever start one, the sandbox can use its keys.
- **Browser.** The network list covers the sandbox, not your browser. Pages shown in the editor, and links the agent opens while `browser.enabled` is on, can make your browser contact other sites.
- **Docker.** Needs a Docker account. Usage data is off.
- Code in the sandbox can send data to the allowed sites.

## Start over

This deletes the sandbox, including commits you have not fetched:

```powershell
sbx rm weightcal
powershell -ExecutionPolicy Bypass -File sandbox\setup.ps1
```

## Updating

To change the Android SDK, the editor, the Claude extension or Gradle, edit `sandbox\Dockerfile`, raise `$version` in `sandbox\setup.ps1`, then remove the sandbox as above and run the setup again. Docker Desktop must be running for that.
