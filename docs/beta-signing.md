# Chicken Rear beta signing

This branch contains a local signing helper for the separate Android beta package `dev.chicken.rear.beta`. The public master branch builds a different release. Start from the maintained beta source, preserve its application ID and increase its version code.

Run the helper under the Windows profile that provisioned the beta key. It uses the existing DPAPI-protected password and PKCS#12 store in the user's Android beta signing directory. A mounted Windows filesystem alone cannot supply that profile's live signing context. The APK signing key is separate from the OTA metadata key.

1. Review the beta source, run the tests and assemble the unsigned release without signing material in the build environment.
2. Check the package, version and SHA-256 of your own unsigned build. From PowerShell with Java 17 and Android SDK build tools 35 installed, run

   ```powershell
   .\tools\Sign-ChickenRearBeta.ps1 -Apk .\app-release-unsigned.apk -BuildTools "$env:ANDROID_HOME\build-tools\35.0.0"
   ```

3. Confirm that the helper reports a verified APK. The expected beta certificate SHA-256 is `f5b3a482a9c7755a25cefd3a970a356a0c724cf412a0790507d228cb4b0d1859`. Install the signed file on the intended device as an in-place update. Stop on a certificate mismatch and keep the installed app and its data.

Keep private keys, passwords, Windows vault files and personal release artifacts out of this repository, issues, chat and build logs. Use the existing approved signing environment if one has been provisioned.
