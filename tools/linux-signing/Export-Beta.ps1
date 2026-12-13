# Run interactively as the original Windows user. No network access is required.
$ErrorActionPreference = 'Stop'
$vault = Join-Path $env:USERPROFILE '.android\chicken-rear-beta-signing'
$keytool = Join-Path $env:USERPROFILE 'Documents\Codex\2026-11-28\task\rear-build-tools\jdk-17.0.21.1+2\bin\keytool.exe'
if (!(Test-Path -LiteralPath $keytool)) { $keytool = (Get-Command keytool.exe).Source }
$dest = Join-Path $vault 'linux-transfer.p12'
if (Test-Path -LiteralPath $dest) { throw 'A transfer file already exists. Preserve it until Linux signing has been verified.' }
$secure = (Get-Content -Raw (Join-Path $vault 'password.dpapi')).Trim() | ConvertTo-SecureString
try {
    $env:REAR_SOURCE_ONCE = [Net.NetworkCredential]::new('', $secure).Password
    Write-Host 'Choose a new strong, unique transfer passphrase and keep it in your password manager. Type it twice at the keytool prompts.'
    & $keytool -importkeystore -srckeystore (Join-Path $vault 'beta.p12') -srcstoretype PKCS12 -srcalias chicken-rear-beta -srcstorepass:env REAR_SOURCE_ONCE -srckeypass:env REAR_SOURCE_ONCE -destkeystore $dest -deststoretype PKCS12 -destalias chicken-rear-beta
    if ($LASTEXITCODE -ne 0 -or !(Test-Path -LiteralPath $dest)) { throw 'Export failed.' }
} finally {
    Remove-Item Env:REAR_SOURCE_ONCE -ErrorAction SilentlyContinue
    $secure.Dispose()
}
Write-Host "Encrypted transfer file created at $dest. Return to Linux to finish setup."
