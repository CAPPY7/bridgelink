# Setup for the owner

You only need this if you want the release files. The apps already build. Signing secrets stay in GitHub. Do not print them. Do not commit a keystore.

## 1. Android signing secrets

These four must already exist. Do not create a new Android key.

| Secret name | What it is |
|---|---|
| ANDROID_KEYSTORE_BASE64 | The existing release keystore, base64 |
| ANDROID_KEY_ALIAS | The alias inside that keystore |
| ANDROID_KEYSTORE_PASSWORD | The store password |
| ANDROID_KEY_PASSWORD | The key password |

If any of them is missing, the Release workflow stops. It does not upload a debug APK.

## 2. Mac signing secrets

| Secret name | What it is |
|---|---|
| MAC_SIGN_P12_BASE64 | One self-signed certificate, used for every build |
| MAC_SIGN_P12_PASSWORD | The password for that certificate |

Without them, the Mac app is ad-hoc signed and macOS can forget Accessibility and Bluetooth after an update. Notarization runs only when APPLE_ID, APPLE_APP_PASSWORD, and APPLE_TEAM_ID are all set. They are optional.

## 3. Publish

Run the Release workflow with a version tag, or push that tag. A new release attaches exactly two files:

- BridgeLink-android.apk
- BridgeLink.dmg

Download the APK or the DMG from the GitHub release. There is no in-app update check. Releases that are already published keep the files they already have. Do not delete those.

## 4. Remote path

Removed. Do not deploy a worker. The phone and the Mac link only on the same Wi-Fi.
