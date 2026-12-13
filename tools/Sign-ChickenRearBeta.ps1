# Run in the Windows account that originally provisioned Chicken Rear beta.
# Signs only a locally built, reviewed beta APK. Never prints or exports the key.
[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$Apk,
    [Parameter(Mandatory=$true)][string]$BuildTools,
    [string]$Java = 'java',
    [string]$Vault = (Join-Path $env:USERPROFILE '.android\chicken-rear-beta-signing')
)
$ErrorActionPreference = 'Stop'
$apkPath = (Resolve-Path -LiteralPath $Apk).Path
$signed = [IO.Path]::ChangeExtension($apkPath, 'signed.apk')
if (Test-Path -LiteralPath $signed) { throw 'Output already exists.' }
$signer = Join-Path $BuildTools 'lib\apksigner.jar'
$aapt = Join-Path $BuildTools 'aapt.exe'
$store = Join-Path $Vault 'beta.p12'
$expected = 'f5b3a482a9c7755a25cefd3a970a356a0c724cf412a0790507d228cb4b0d1859'
$manifest = & $aapt dump badging $apkPath
if ($LASTEXITCODE -ne 0 -or $manifest[0] -notmatch "^package: name='dev\.chicken\.rear\.beta' ") { throw 'Unexpected APK package.' }
Write-Host $manifest[0]
Get-FileHash -LiteralPath $apkPath -Algorithm SHA256 | Format-List
$secure = (Get-Content -Raw (Join-Path $Vault 'password.dpapi')).Trim() | ConvertTo-SecureString
try {
    $env:REAR_SIGN_ONCE = [Net.NetworkCredential]::new('', $secure).Password
    & $Java -jar $signer sign --ks $store --ks-key-alias chicken-rear-beta --ks-pass env:REAR_SIGN_ONCE --key-pass env:REAR_SIGN_ONCE --v4-signing-enabled false --out $signed $apkPath
    if ($LASTEXITCODE -ne 0) { throw 'Signing failed.' }
} finally {
    Remove-Item Env:REAR_SIGN_ONCE -ErrorAction SilentlyContinue
    $secure.Dispose()
}
$cert = & $Java -jar $signer verify --print-certs $signed
if ($LASTEXITCODE -ne 0 -or $cert -notcontains "Signer #1 certificate SHA-256 digest: $expected") {
    Remove-Item -LiteralPath $signed -ErrorAction SilentlyContinue
    throw 'Beta signing certificate did not verify.'
}
Write-Host "Verified beta APK at $signed"
