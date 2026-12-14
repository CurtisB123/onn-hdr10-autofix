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
    $zip = Join-Path $PSScriptRoot 'onn-hdr10-autofix-v1.0.0-beta.7.zip'
    Compress-Archive -Path "$stage\*" -DestinationPath $zip -Force
    Get-FileHash $zip -Algorithm SHA256
} finally { Remove-Item $stage -Recurse -Force }
