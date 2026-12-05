<p align="center">
  <img src="https://raw.githubusercontent.com/deadsmilegames/launcher/main/public/readme.png" width="120px" alt="Deadsmile Games">
</p>

<h3 align="center">

`Deadsmile Games`

</h3>

<p align="center">
  <img src="https://img.shields.io/badge/STATUS-DIRECT%20APK-gold" alt="Status: Direct APK">
  <img src="https://img.shields.io/badge/VERSION-1.1.2-gold" alt="Version 1.1.2">
  <img src="https://img.shields.io/badge/PLATFORM-ANDROID-green" alt="Platform: Android">
  <img src="https://img.shields.io/badge/TECH-Kotlin%20%7C%20Jetpack%20Compose-blue" alt="Kotlin and Jetpack Compose">
</p>


## Release security

Production direct APK releases are signed with a dedicated Android release keystore. Configure these repository Actions secrets before publishing:

- `ANDROID_RELEASE_KEYSTORE_BASE64`
- `ANDROID_RELEASE_STORE_PASSWORD`
- `ANDROID_RELEASE_KEY_ALIAS`
- `ANDROID_RELEASE_KEY_PASSWORD`

The production release workflow fails closed if any secret is missing and never publishes a debug-signed release. The separate CI artifact workflow can still build a directly installable APK with the Android SDK debug key, without a paid certificate or signing service. That QA APK is not a stable update channel: automatic in-app updates stay disabled until a persistent release keystore is configured. The in-app updater verifies the official GitHub release asset SHA-256 digest, APK package, version and signer certificate before installation. The direct APK is not a Google Play Store release.

