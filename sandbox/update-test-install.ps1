# Run on Windows, with the phone connected by USB and unlocked. This is the one
# script to run to get a new version of the app onto the phone:
#   1. fetches the commits made in the sandbox,
#   2. merges them into the current branch, without asking and without showing them,
#   3. runs the UI tests on the phone, and
#   4. if they pass, installs the app.
# Then it brings the sandbox's source copy up to date, so that "git pull origin
# main" in the sandbox works.
#
# With -FetchOnly it only fetches, and lists what is new and which files can run
# code on this PC. Nothing is merged, tested or installed, so that you can look first.
param([switch]$FetchOnly)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\common.ps1"

function Invoke-Checked([string]$failure, [scriptblock]$command) {
    & $command
    if ($LASTEXITCODE -ne 0) { throw $failure }
}

Assert-Sandbox

# --- 1. Fetch ---------------------------------------------------------------
Write-Host "Fetching the sandbox's commits..."
# The sandbox's Git remote only works while it runs: this starts it.
Invoke-Sbx exec $name true | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Could not start the sandbox." }
# Two steps: into the clean copy, then into this repository as sandbox/<branch>.
# sandbox/HEAD is the branch the sandbox has checked out.
Invoke-Checked "Could not fetch from the sandbox." { git -C $source fetch sandbox-weightcal }
Invoke-Checked "git fetch failed." {
    git -C $repo fetch $source "+refs/remotes/sandbox-weightcal/*:refs/remotes/sandbox/*"
}

Push-Location $repo
try {
    # Fixed here, so that what is merged is exactly what was fetched.
    $incoming = git rev-parse --verify sandbox/HEAD
    if ($LASTEXITCODE -ne 0) { throw "There is no sandbox/HEAD branch." }
    $count = [int](git rev-list --count "HEAD..$incoming")

    if ($FetchOnly) {
        if ($count -eq 0) {
            Write-Host "`nNothing new in the sandbox."
            return
        }
        Write-Host "`nNew in the sandbox:"
        git log --oneline "HEAD..$incoming"
        # Files that can run code on this PC when the project is opened or built.
        $sensitive = @(
            'sandbox', 'CLAUDE.md', '.claude', '.vscode', '.idea', '.gitattributes',
            'gradle', 'gradlew', 'gradlew.bat', 'gradle.properties',
            '*.gradle', '*.gradle.kts', 'buildSrc'
        )
        $changed = git diff --name-only "HEAD...$incoming" -- $sensitive
        if ($changed) {
            Write-Warning "These can run code or steer tools on this PC. Read them closely:"
            $changed
        }
        Write-Host "`nReview with:  git diff HEAD...sandbox/HEAD"
        Write-Host "Then merge:   git merge sandbox/HEAD"
        return
    }

    # --- 2. Merge ---------------------------------------------------------------
    if ($count -eq 0) {
        Write-Host "`nNothing new in the sandbox. Testing what is already here."
    } else {
        Write-Host "`nMerging $count commit(s) from the sandbox..."
        git merge --quiet --no-edit $incoming
        if ($LASTEXITCODE -ne 0) {
            # Never leave the repository half-merged.
            if (Test-Path (git rev-parse --git-path MERGE_HEAD)) { git merge --abort }
            throw ("Merging the sandbox's commits failed, probably because of conflicts with changes made here. " +
                "Nothing was changed, tested or installed. To fix it, ask Claude in the sandbox to run " +
                "'git pull origin main', resolve the conflicts and commit, then run this script again.")
        }
    }

    if (-not $env:JAVA_HOME) {
        $env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr"
    }

    # --- 3. Test --------------------------------------------------------------
    Write-Host "`nRunning the UI tests on the phone..."
    Invoke-Checked "The UI tests failed. The app was not installed." {
        .\gradlew.bat connectedUiTestAndroidTest
    }

    # --- 4. Install -----------------------------------------------------------
    Write-Host "`nInstalling the app..."
    Invoke-Checked "Installing failed. Do not uninstall the app: that deletes its data." {
        .\gradlew.bat installDebug
    }

    Write-Host "`nDone: tests passed and the app is installed." -ForegroundColor Green
} finally {
    Pop-Location
    if (-not $FetchOnly) {
        # Whatever happened, keep the sandbox's source copy in step with this repository.
        git -C $source pull --ff-only --quiet origin main
    }
}
