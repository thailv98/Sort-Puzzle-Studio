# Build guide

## Requirements

- JDK 17 or newer
- Android SDK with `platforms;android-36` and `build-tools;36.0.0`
- `ANDROID_HOME` set, or `sdk.dir` in `local.properties`

Tool and library versions are pinned as a tested set in `gradle/libs.versions.toml`. Minimum Android version: 8.0 (API 26).

## Development

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew :engine:test :app:testDebugUnitTest :app:lintRelease
```

Debug builds install next to a release build (`.debug` suffix).

## Credentials

Nothing secret is in the repository. Both files below are ignored by Git, and every key can be an environment variable instead.

**Billing:** copy `monetization.properties.example` to `monetization.properties`.

| Key | Without it |
| --- | --- |
| `BILLING_PREMIUM_ID` | `premium` is used |
| `PLAY_LICENSE_KEY` | Purchase signatures are not checked locally |
| `PRIVACY_POLICY_URL` | The About screen shows no policy link |

**Signing:** create a key once, then copy `keystore.properties.example` to `keystore.properties` and fill it in.

```bash
keytool -genkeypair -v -keystore release.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Keep the keystore and its passwords safe outside the repository.

## Release

```bash
./gradlew :app:bundleRelease
```

Output: `app/build/outputs/bundle/release/app-release.aab` for Google Play.

```bash
./gradlew :app:assembleRelease
```

Output: `app/build/outputs/apk/release/app-release.apk`, or `app-release-unsigned.apk` without signing configuration.
Unsigned files cannot be installed or uploaded.

## Release checklist

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Run the tests and lint.
3. Play Console: create the one-time product `premium` and activate it.
4. Use the graphics and texts in `store/`. Fill in the bracketed fields of `store/privacy-policy.html`, publish it, set
   `PRIVACY_POLICY_URL`, and answer the Play Console forms as listed in `store/listing.md`.
5. Choose the target age group carefully. Cartoon fruit may appeal to children; if the audience includes them, Google's
   Families policy applies.
6. Upload to internal testing. Test a purchase with a licence tester, a refund, and the game in flight mode.
7. Upload `app/build/outputs/mapping/release/mapping.txt` if you distribute an APK (bundles contain it).

## Permissions

The app itself declares none. The billing library adds billing, internet and network state. There is no advertising ID.

## Audio

```bash
python3 tools/generate_audio.py
```

Rebuilds all sounds. Needs `numpy` and `ffmpeg` with libvorbis.
