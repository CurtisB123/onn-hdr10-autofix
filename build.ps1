param([string]$Dex = 'C:\OnnRoot\HDRTools\dex\classes.dex', [Parameter(Mandatory=$true)][string]$Apk)
$ErrorActionPreference = 'Stop'
if (!(Test-Path $Apk)) { throw 'Supply the signed companion APK using -Apk' }
if (!(Test-Path $Dex)) { throw 'Supply the tested classes.dex using -Dex' }
$stage = Join-Path ([IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString())
New-Item -ItemType Directory $stage | Out-Null
try {
    Copy-Item "$PSScriptRoot\module\*" $stage -Recurse
    Copy-Item $Dex "$stage\hdrcontrol.dex"
    Copy-Item $Apk "$stage\companion.apk"
    $version = (Get-Content "$PSScriptRoot\module\module.prop" | Where-Object { $_ -match '^version=' }) -replace '^version=', ''
    $zip = Join-Path $PSScriptRoot "onn-hdr10-autofix-v$version.zip"
    Compress-Archive -Path "$stage\*" -DestinationPath $zip -Force
    Get-FileHash $zip -Algorithm SHA256
} finally { Remove-Item $stage -Recurse -Force }
