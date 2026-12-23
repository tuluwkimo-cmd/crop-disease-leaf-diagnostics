# Installing, building and maintaining

## Install on a phone (Android 7.0 or newer)
1. Copy `leaf-diagnostics.apk` to the phone.
2. Open it and allow installing from that source when Android asks.
3. The app needs no account, no permissions and no internet.

## Build from source
Needs JDK 17 or 21, the Android SDK (platform 34, build-tools 34) and Gradle 8.7.

1. Create `android/local.properties` containing `sdk.dir=/path/to/Android/Sdk`, or open `android/` in Android Studio.
2. Run `gradle -p android assembleRelease` (add `-PemulatorAbi` to run on a PC emulator).
3. The APK is written to `android/app/build/outputs/apk/release/`.

## Signing key - keep it safe
Release builds are signed with `android/keystore/cropleaf-release.jks`, with its passwords in
`android/keystore.properties`. Neither file is on GitHub. **Copy both to a safe place.** Without them
you cannot publish an update that installs over the app people already have.

## Updating without losing users' records
- Keep the same signing key and `applicationId`, and raise `versionCode`.
- The history database may only be changed by adding to it in `Db.onUpgrade`.
