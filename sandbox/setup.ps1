# Run on Windows, once, with Docker Desktop and Docker Sandboxes (sbx) installed
# and "sbx login" done. Builds the sandbox image and creates the sandbox. Safe to
# run again: it only does what is missing. Rebuild the image by removing the
# sandbox first ("sbx rm weightcal") and raising $version.
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\common.ps1"

$version = 'v2'
$image = "weightcal-android:$version"

function Invoke-Checked([string]$failure, [scriptblock]$command) {
    & $command
    if ($LASTEXITCODE -ne 0) { throw $failure }
}

Write-Host "Settings..."
# Send no usage data to Docker. Make the sandbox's "origin" the read-only source copy.
# Restarting the service stops running sandboxes, so only do it if something changed.
$changed = $false
foreach ($key in 'telemetry.disabled', 'clone.originFromSource') {
    if ((((Invoke-Sbx settings get $key) -join '').Trim()) -ne 'true') {
        Invoke-Sbx settings set $key true | Out-Null
        $changed = $true
    }
}
if ($changed) { Invoke-Sbx daemon restart | Out-Null }

Write-Host "Network policy..."
# Everything is blocked except these sites. The first command only works once.
Invoke-Sbx policy init deny-all | Out-Null
Invoke-Sbx policy allow network (
    'api.anthropic.com,claude.ai,claude.com,platform.claude.com,downloads.claude.ai,' +
    'dl.google.com,maven.google.com,repo.maven.apache.org,repo1.maven.org,' +
    'plugins.gradle.org,plugins-artifacts.gradle.org') | Out-Null

if (-not (Test-Path $source)) {
    Write-Host "Clean copy of the project..."
    Invoke-Checked "git clone failed." { git clone --no-hardlinks --quiet $repo $source }
}

if (-not (Invoke-Sbx template ls | Select-String ([regex]::Escape("weightcal-android") + "\s+$version"))) {
    Write-Host "Building the image (a few minutes)..."
    $tar = Join-Path $env:TEMP 'weightcal-android.tar'
    Invoke-Checked "docker build failed. Is Docker Desktop running?" {
        docker build -t $image --build-context "wrapper=$repo\gradle\wrapper" "$PSScriptRoot"
    }
    Invoke-Checked "docker image save failed." { docker image save $image -o $tar }
    Invoke-Sbx template load $tar | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Loading the image into sbx failed." }
    Remove-Item $tar -Force
}

if (-not (Invoke-Sbx ls | Select-String "^$name\s")) {
    Write-Host "Creating the sandbox..."
    Invoke-Sbx create --name $name -t $image --pull never --clone --cpus 8 --memory 16g `
        -p 127.0.0.1:8080:8080 claude $source
    if ($LASTEXITCODE -ne 0) { throw "Creating the sandbox failed." }
}

Write-Host "`nDone. Next: sbx run $name, then /login in Claude (first time only). Then run sandbox\start.ps1."
