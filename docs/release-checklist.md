# Play Store Release Checklist — PlaceVerify

Follow this step-by-step checklist to produce the signed Android App Bundle (AAB) and publish PlaceVerify on the Google Play Console.

---

## Stage 1: Release Signing Keystore Generation

Run the following command in terminal to create a release keystore:

```bash
keytool -genkey -v \
  -keystore release.keystore \
  -alias placeverify_release_key \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -dname "CN=PlaceVerify, OU=Engineering, O=University, L=City, S=State, C=IN"
```

Save the file as `android/app/release.keystore` (or secure local path). **Never commit the `.keystore` file to Git.**

---

## Stage 2: Configure Gradle Properties

Create or update `android/gradle.properties` (or user home `~/.gradle/gradle.properties`) with your signing secrets:

```properties
# Release Keystore Configuration
PLACEVERIFY_RELEASE_STORE_FILE=../release.keystore
PLACEVERIFY_RELEASE_STORE_PASSWORD=YourStorePasswordHere
PLACEVERIFY_RELEASE_KEY_ALIAS=placeverify_release_key
PLACEVERIFY_RELEASE_KEY_PASSWORD=YourKeyPasswordHere
```

> **Note:** The `app/build.gradle.kts` file is already configured to automatically read these properties and attach the signing configuration to the `release` build type.

---

## Stage 3: Build & Shrink Release AAB

Execute the release build from the `android` directory:

```bash
cd android
./gradlew clean bundleRelease
```

This will run:
1. Kotlin compilation (targetSdk 35, minSdk 24)
2. R8 code shrinking and ProGuard optimization (rules defined in `app/proguard-rules.pro`)
3. Resource shrinking
4. Cryptographic signing with your release key

Output artifact:
```
android/app/build/outputs/bundle/release/app-release.aab
```

---

## Stage 4: Smoke Test Release Build via APK

Extract and install the signed APK on a physical test device via `bundletool`:

```bash
bundletool build-apks \
  --bundle=app/build/outputs/bundle/release/app-release.aab \
  --output=app-release.apks \
  --ks=release.keystore \
  --ks-pass=pass:YourStorePasswordHere \
  --ks-key-alias=placeverify_release_key \
  --key-pass=pass:YourKeyPasswordHere \
  --mode=universal

bundletool install-apks --apks=app-release.apks
```

Verify:
- [ ] Google Sign-In completes and stores token
- [ ] Onboarding profile saves branch, batch, and CGPA
- [ ] Offline banner displays when Wi-Fi is toggled off; cached drives remain visible
- [ ] Share text from WhatsApp launches AnalyzeScreen with pre-filled message
- [ ] ML Kit OCR scans text from gallery screenshot
- [ ] External apply links display `LinkWarningDialog` before opening

---

## Stage 5: Google Play Console Submission

1. **Create New App:**
   - App Name: `PlaceVerify: Campus Placement`
   - Default Language: English (United States)
   - App / Game: App
   - Free / Paid: Free
2. **Set Up App Content:**
   - Privacy Policy URL: Link to hosted `docs/privacy-policy.html`
   - Data Safety: Fill out using `docs/data-safety-checklist.md`
   - Content Rating: Complete questionnaire (Rating: Everyone / 3+)
   - Target Audience: 18 and older
3. **Store Presence:**
   - Add graphics (App Icon 512x512, Feature Graphic 1024x500, Phone Screenshots)
   - Short description and Full description from `docs/play-store-listing.md`
4. **Production / Internal Testing Release:**
   - Upload `app-release.aab`
   - Add release notes
   - Review and rollout!

