# Run on Windows, from anywhere, with the sandbox running and the phone connected
# and unlocked. Fetches the sandbox's commits, asks before merging them into the
# current branch, runs the unit tests and the UI tests on the phone and, if they pass,
# installs the app.
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent

function Invoke-Checked([string]$failure, [scriptblock]$command) {
    & $command
    if ($LASTEXITCODE -ne 0) { throw $failure }
}

& (Join-Path $PSScriptRoot 'get-from-sandbox.ps1')

Push-Location $repo
try {
    # Fixed here, so that what is merged is exactly what was shown.
    $incoming = git rev-parse --verify sandbox/main
    if ($LASTEXITCODE -ne 0) { throw "There is no sandbox/main branch." }

    $count = [int](git rev-list --count "HEAD..$incoming")
    if ($count -eq 0) {
        Write-Host "`nNothing new in the sandbox. Testing what is already here."
    } else {
        # The agent's work reaches this PC here, so look before merging.
        Write-Host "`nShowing the changes. Press q to leave the view."
        Invoke-Checked "git diff failed." { git diff --stat --patch "HEAD...$incoming" }
        if ((Read-Host "`nMerge these changes? (y/N)") -ne 'y') {
            Write-Host "Stopped. Nothing was merged, tested or installed."
            return
        }
        Invoke-Checked "git merge failed. Nothing was tested or installed." {
            git merge --no-edit $incoming
        }
    }

    if (-not $env:JAVA_HOME) {
        $env:JAVA_HOME = "$env:ProgramFiles\Android\Android Studio\jbr"
    }

    # Includes reading the personal Libra export, if it is in samples\. --rerun, as
    # Gradle does not notice a changed export by itself.
    Write-Host "`nRunning the unit tests..."
    Invoke-Checked "The unit tests failed. The app was not installed." {
        .\gradlew.bat testUiTestUnitTest --rerun
    }

    Write-Host "`nRunning the UI tests on the phone..."
    Invoke-Checked "The UI tests failed. The app was not installed." {
        .\gradlew.bat connectedUiTestAndroidTest
    }

    Write-Host "`nInstalling the app..."
    Invoke-Checked "Installing failed. Do not uninstall the app: that deletes its data." {
        .\gradlew.bat installDebug
    }

    Write-Host "`nDone: tests passed and the app is installed." -ForegroundColor Green
} finally {
    Pop-Location
}
