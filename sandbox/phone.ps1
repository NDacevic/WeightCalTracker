# Run on Windows. Connects the sandbox to the phone over Wi-Fi debugging, so that
# adb, Gradle's installDebug and the UI tests work from inside the sandbox.
# Without -Stop: allows the network connection, pairs (if you give a pairing
# port) and connects. With -Stop: disconnects and removes the network rules.
#
# On the phone: Settings > Developer options > Wireless debugging. It must be on
# the same Wi-Fi as this PC. The main screen shows "IP address & Port". Under
# "Pair device with pairing code" there is another port and a six-digit code.
param(
    [string]$Ip,
    [int]$Port,
    [int]$PairPort,
    [switch]$Stop
)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\common.ps1"

Assert-Sandbox
$stateFile = Join-Path $env:TEMP 'weightcal-phone-rules.txt'

function Remove-Rule([string]$resource) {
    Invoke-Sbx policy rm network --resource $resource --force | Out-Null
}

if ($Stop) {
    Invoke-Sbx exec $name adb disconnect | Out-Null
    if (Test-Path $stateFile) {
        foreach ($resource in Get-Content $stateFile) { Remove-Rule $resource }
        Remove-Item $stateFile
    }
    Write-Host "Disconnected. The sandbox can no longer reach the phone."
    return
}

if (-not $Ip) { $Ip = Read-Host "Phone IP address (from the Wireless debugging screen)" }
# Only addresses on a home or office network. A typo must not open a rule to the internet.
if ($Ip -notmatch '^(192\.168\.\d{1,3}\.\d{1,3}|10\.\d{1,3}\.\d{1,3}\.\d{1,3}|172\.(1[6-9]|2\d|3[01])\.\d{1,3}\.\d{1,3})$') {
    throw "$Ip is not a private network address."
}
if (-not $Port) { $Port = [int](Read-Host "Connection port (IP address & Port on the Wireless debugging screen)") }
if (-not $PSBoundParameters.ContainsKey('PairPort')) {
    $answer = Read-Host "Pairing port (from 'Pair device with pairing code'; leave empty if already paired)"
    if ($answer) { $PairPort = [int]$answer }
}

# One rule for each address and port: nothing else on the network is reachable.
$rules = New-Object System.Collections.Generic.List[string]
function Add-Rule([string]$resource) {
    Invoke-Sbx policy allow network $resource | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Could not add the network rule for $resource." }
    $rules.Add($resource)
    $rules | Set-Content $stateFile
}

try {
    if ($PairPort) {
        $code = Read-Host "Pairing code (six digits)"
        Add-Rule "${Ip}:$PairPort"
        $result = (Invoke-Sbx exec $name adb pair "${Ip}:$PairPort" $code) -join "`n"
        Write-Host $result
        Remove-Rule "${Ip}:$PairPort"
        if ($result -notmatch 'Successfully paired') { throw "Pairing failed. Check the code and the pairing port: they change each time." }
    }

    Add-Rule "${Ip}:$Port"
    $result = (Invoke-Sbx exec $name adb connect "${Ip}:$Port") -join "`n"
    Write-Host $result
    Write-Host ""
    Invoke-Sbx exec $name adb devices -l | ForEach-Object { Write-Host $_ }
    if ($result -notmatch 'connected to') {
        throw "Could not connect. Is Wireless debugging on, and are the phone and this PC on the same network (and any VPN set to allow local network access)?"
    }
    Write-Host "`nThe sandbox can use the phone until you run: sandbox\phone.ps1 -Stop"
} catch {
    Invoke-Sbx exec $name adb disconnect | Out-Null
    foreach ($resource in $rules) { Remove-Rule $resource }
    if (Test-Path $stateFile) { Remove-Item $stateFile }
    throw
}
