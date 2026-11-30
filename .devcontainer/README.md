# Sandbox for AI agents

VS Code in your browser, running inside a container, so that Claude Code can work without asking before each command while staying apart from this PC.

## Daily use

1. Start Docker Desktop.
2. In a Windows terminal, in the project folder:

   ```powershell
   docker compose -f .devcontainer\compose.yaml up -d
   ```

3. Open <http://localhost:8080> and enter the password. To see the password:

   ```powershell
   docker compose -f .devcontainer\compose.yaml exec dev grep password: /home/dev/.config/code-server/config.yaml
   ```

4. Open the Claude panel with the Claude icon on the left. Sign in the first time. The mode menu under the message box should show **Bypass permissions** (or choose **Auto**, which still runs without asking but blocks actions it judges risky).

When you are done:

```powershell
docker compose -f .devcontainer\compose.yaml down
```

In Edge or Chrome you can install the page as an app to give it its own window.

The editor shows a **copy** of the project, cloned from your committed history into a Docker volume. Uncommitted changes in the Windows folder are not in it.

## Do not attach desktop VS Code

Use the browser only. Do not attach to the container with the VS Code Dev Containers extension ("Attach to Running Container" or "Reopen in Container"). For that reason there is no `devcontainer.json`. The desktop app does not isolate your PC from a container it is attached to: programs in the container can read, change and delete the Git logins stored in Windows (tested with extension 0.481.0), and [can reportedly run commands on Windows](https://blog.theredguild.org/leveraging-vscode-internals-to-escape-containers/).

## Build and test

In the editor's terminal, or ask Claude:

```bash
./gradlew assembleDebug testUiTestUnitTest lintDebug
```

The phone is not reachable from the sandbox. Install the app and run UI tests from Windows. APKs built in the sandbox are signed with a debug key, so they cannot update the app signed with your personal key.

## Move work between the sandbox and Windows

**Sandbox to Windows:** commit in the sandbox, then run this in a Windows terminal, in the project folder, while the sandbox is running:

```powershell
powershell -ExecutionPolicy Bypass -File .devcontainer\get-from-sandbox.ps1
git diff HEAD...sandbox/main
git merge sandbox/main
```

Read the diff **before** merging. This is the point where the agent's work reaches your PC: build files, scripts and tool settings can run code when you build or open the project. The script lists changes to the usual ones, but source code and tests also run when you build, test or install.

**All in one:** with the phone connected and unlocked, this fetches the commits, shows the diff and asks before merging, then runs the unit and UI tests and, if they pass, installs the app:

```powershell
powershell -ExecutionPolicy Bypass -File .devcontainer\update-and-test.ps1
```

**Windows to sandbox:** commit on Windows, then run this in the editor's terminal:

```bash
git pull host main
```

## What the sandbox can reach

| | |
|---|---|
| Files | Its own copy, plus this project's `.git` folder, read-only. No other Windows files. |
| Network | Only the sites in `proxy/allowed-domains.txt`. Not this PC, your local network or GitHub. |
| Rights | Ordinary user, no `sudo`, no Docker access |

To see what was blocked:

```powershell
docker compose -f .devcontainer\compose.yaml exec proxy tail -n 30 /var/log/squid/access.log
```

To allow a site, add it to `proxy/allowed-domains.txt` on Windows, then:

```powershell
docker compose -f .devcontainer\compose.yaml up -d --build proxy
```

Installing more editor extensions is blocked by default. They come from [Open VSX](https://open-vsx.org).

## Limits

- The network list covers the container, **not your browser**. Pages shown by the editor, such as previews or extension panels, and links you click can make your browser contact other sites.
- Code in the sandbox can read the Claude sign-in stored there and can send data to the allowed sites.
- Containers are strong but not perfect isolation. Keep Docker Desktop and your browser up to date.
- Do not mount more Windows folders, the Docker socket or your signing key into the container.

## Start over

This deletes the sandbox's copy of the project, including any work you have not copied out:

```powershell
docker compose -f .devcontainer\compose.yaml down
docker volume rm weightcal-sandbox_workspace
```

## Updating

If `compileSdk`, the Java version or the Gradle version changes, update `Dockerfile`. To update the editor or the Claude extension, change the versions at the top of `Dockerfile`. Then:

```powershell
docker compose -f .devcontainer\compose.yaml up -d --build
```

`editor-settings.json` only applies to a new sandbox. In an existing one, change settings in the editor.
