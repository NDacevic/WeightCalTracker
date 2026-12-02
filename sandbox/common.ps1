# Shared by the other scripts in this folder: dot-source it with ". $PSScriptRoot\common.ps1".
$name = 'weightcal'
$repo = Split-Path $PSScriptRoot -Parent
# A clean copy of the committed files only. The sandbox is created from this
# copy, never from the working folder, because it can read every file in what
# it is created from, including ignored ones such as keystore.properties.
$source = "$repo-sbx-source"

# Runs sbx and returns what it prints. Its status messages go to stderr, which
# Windows PowerShell 5.1 would otherwise treat as a failure; check $LASTEXITCODE.
function Invoke-Sbx {
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & sbx @args 2>&1 | ForEach-Object {
            if ($_ -is [System.Management.Automation.ErrorRecord]) { $_.Exception.Message } else { $_ }
        }
    } finally {
        $ErrorActionPreference = $previous
    }
}

# Brings the sandbox's own copy of the project up to date with the main branch of
# this repository, so that it has the latest files, including CLAUDE.md. It only
# fast-forwards: if the sandbox's copy has changes of its own, it warns and leaves it.
function Sync-Sandbox([string]$folder) {
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        # First the clean source copy: the sandbox's "origin" is a read-only view of it.
        $text = (git -C $source pull --ff-only --quiet origin main 2>&1 | Out-String).Trim()
        if ($LASTEXITCODE -ne 0) {
            Write-Warning "Could not update the source copy: $text"
            return
        }
        $text = (Invoke-Sbx exec $name sh -c "cd '$folder' && git pull --ff-only --quiet origin main 2>&1" | Out-String).Trim()
        if ($LASTEXITCODE -ne 0) {
            $text = (($text -split "`n") | Where-Object { $_ -notmatch '^\s*$|^hint:' }) -join "`n"
            Write-Warning ("The sandbox's copy of the project was not updated, because it has changes of its own. " +
                "Fetch them with sandbox\get-from-sandbox.ps1 and merge them, then start again.`n$text")
            return
        }
        $head = (Invoke-Sbx exec $name git -C $folder log --oneline -1 | Out-String).Trim()
        Write-Host "Project in the sandbox: $head"
    } finally {
        $ErrorActionPreference = $previous
    }
}

function Assert-Sandbox {
    if (-not (Invoke-Sbx ls | Select-String "^$name\s")) {
        throw "There is no sandbox called $name. Run sandbox\setup.ps1 first."
    }
}
