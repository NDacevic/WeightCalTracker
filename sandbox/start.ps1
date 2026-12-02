# Run on Windows. Starts the sandbox and its browser editor, then shows the
# editor's password and opens it (not with -NoBrowser).
#
# Docker stops a sandbox 30 seconds after its last session ends. A hidden process
# started here holds a session open, so that the editor stays up after this
# script finishes. Stop the sandbox with: sbx stop weightcal
param([switch]$NoBrowser)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\common.ps1"

Assert-Sandbox

# The sandbox mirrors the Windows path: C:\a\b becomes /c/a/b.
$folder = '/' + $source.Substring(0, 1).ToLower() + $source.Substring(2).Replace('\', '/')

Sync-Sandbox $folder

function Test-Editor {
    Invoke-Sbx exec $name curl -s -o /dev/null -m 3 http://localhost:8080/healthz | Out-Null
    return $LASTEXITCODE -eq 0
}

$holderFile = Join-Path $env:TEMP 'weightcal-editor-session.txt'
$holder = $null
if (Test-Path $holderFile) {
    $holder = Get-Process -Id ([int](Get-Content $holderFile)) -ErrorAction SilentlyContinue |
        Where-Object { $_.ProcessName -eq 'sbx' }
}

if (-not $holder) {
    Write-Host "Starting the editor..."
    # Runs the editor, or just waits if one is already running.
    $command = "curl -s -o /dev/null -m 3 http://localhost:8080/healthz && exec sleep infinity; exec start-editor '$folder'"
    $holder = Start-Process -FilePath (Get-Command sbx).Source -WindowStyle Hidden -PassThru `
        -ArgumentList @('exec', $name, 'sh', '-c', "`"$command`"") `
        -RedirectStandardOutput (Join-Path $env:TEMP 'weightcal-editor-out.txt') `
        -RedirectStandardError (Join-Path $env:TEMP 'weightcal-editor-err.txt')
    Set-Content -Path $holderFile -Value $holder.Id
    for ($i = 0; $i -lt 40 -and -not (Test-Editor); $i++) { Start-Sleep -Seconds 1 }
    if (-not (Test-Editor)) { throw "The editor did not start. See $env:TEMP\weightcal-editor-err.txt" }
}

if (-not (Invoke-Sbx port ls $name | Select-String ':8080\s.*active')) {
    Invoke-Sbx port publish $name 127.0.0.1:8080:8080 | Out-Null
}

$line = Invoke-Sbx exec $name grep '^password:' /home/agent/.config/code-server/config.yaml
$password = ($line -join '') -replace '^password:\s*', ''
Write-Host "`nEditor:   http://localhost:8080"
Write-Host "Password: $password"
Write-Host "Stop the sandbox with: sbx stop $name"
if (-not $NoBrowser) { Start-Process 'http://localhost:8080' }
