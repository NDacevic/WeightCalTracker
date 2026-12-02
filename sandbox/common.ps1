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

function Assert-Sandbox {
    if (-not (Invoke-Sbx ls | Select-String "^$name\s")) {
        throw "There is no sandbox called $name. Run sandbox\setup.ps1 first."
    }
}
