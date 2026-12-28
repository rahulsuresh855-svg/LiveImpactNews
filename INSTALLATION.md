# Installation & Release Signing Guide — Live Impact News v1.3.0

## Prerequisites
- JDK 17 or 21
- Android SDK Platform 35 & Build Tools 35.0.0 (`apksigner`, `zipalign`)
- Android 8.0+ (API 26+) device (Android 13+ for notification permissions, Android 15 for `dataSync` 6-hour limit)

---

## 1. Build the Release APK
```bash
./gradlew assembleRelease
```
Output: `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## 2. Create a Release Keystore (If You Don't Have One)
Run this **on your own local machine** (never commit `.jks` or `.keystore` files or passwords to Git):
```bash
keytool -genkeypair -v \
  -keystore liveimpact-release.jks \
  -alias liveimpact \
  -keyalg RSA -keysize 2048 -validity 10000
```

---

## 3. Sign & Verify the Release APK
```bash
# 1. Verify zip alignment (already aligned by AGP, confirm with zipalign)
zipalign -c -v 4 app/build/outputs/apk/release/app-release-unsigned.apk

# 2. Sign with apksigner (prompts securely for password)
apksigner sign \
  --ks liveimpact-release.jks \
  --ks-key-alias liveimpact \
  --out app-release-signed.apk \
  app/build/outputs/apk/release/app-release-unsigned.apk

# 3. Verify APK signature
apksigner verify --verbose app-release-signed.apk

# 4. Generate SHA-256 checksum
sha256sum app-release-signed.apk
```

---

## 4. Install on Your Android Device
```bash
adb install -r app-release-signed.apk
```
Or copy `app-release-signed.apk` to your phone and install via your file manager (enable **Install unknown apps** if prompted).

---

## 5. Debug APK (Testing Only)
For quick local testing without a release keystore:
```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
