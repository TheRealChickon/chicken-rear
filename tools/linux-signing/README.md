# Chicken Rear beta signing on Linux

This preserves the existing Android app identity. No release key, password or user-specific vault belongs in Git. For this migration the original Windows account must unlock the local DPAPI-protected signing password once.

## One-time export in Windows

Download Export-Beta.ps1 from the tools/beta-signing branch, review it and run it from a PowerShell terminal in the original Windows account.

    .\Export-Beta.ps1

Choose a strong new unique passphrase for the encrypted transfer and keep it in your password manager. It is requested twice. The original beta.p12 stays unchanged. The new file is under the user's .android\chicken-rear-beta-signing\linux-transfer.p12. Fully shut down Windows, then start Linux.

## One-time enrollment in Linux

Use the prepared Linux-signing folder on the Linux PC. If using the GitHub copy, place Android SDK build-tools 35.0.0 beside rear-sign as the tools directory (including lib and lib64), then chmod +x rear-sign. Requires Python 3, Java with keytool, secret-tool and the unlocked desktop keyring.

    ./rear-sign enroll /path/to/linux-transfer.p12

Type the transfer passphrase at the local prompt. The helper verifies the expected certificate fingerprint before storing the encrypted PKCS#12 in the user's private Linux data directory and its passphrase in the desktop keyring.

## Future builds

From this directory, sign the reviewed unsigned release on Linux.

    ./rear-sign sign ../ChickenRear-beta12-unsigned.apk

The output ends in .signed.apk. The helper checks the Android package and verifies the signed certificate. Use adb -s PHONE_SERIAL install -r with that signed APK to update the intended phone. Preserve the existing installation if Android rejects the update. Keep an encrypted, recoverable backup before removing any temporary transfer file. Neither Windows nor a server is needed for routine signing after enrollment.
