# AI Mobile Agent 2.0 — Android Companion APK & Netlify Web Dashboard

- **App Name**: `AI Mobile Agent 2.0`
- **Android Package Name (`applicationId`)**: `com.nasim.aimobileagent`
- **Minimum / Target SDK**: Android 7.0+ (`minSdk 24`, full Android 10–16 support, `targetSdk 36`)
- **AI Backend**: Gemini AI (`gemini-4-hydrogen` + `gemini-3.5-flash-lite` failover) via **Firebase AI Logic** and **Firebase App Check** (no client-side Gemini API key packaged in the APK)

---

## 1. Repository Structure

- `app/` — Native Android Kotlin + Jetpack Compose companion app (`com.nasim.aimobileagent`)
- `netlify-companion/` — Deployable Netlify web dashboard & serverless HTTPS functions (`agent-bridge.mjs`, `gemini-proxy.mjs`)
- `scripts/package-source.sh` — Builds a clean ZIP archive of both Android and Netlify source code

---

## 2. Building the Android APK

### Option A: Using Gradle CLI (Linux / macOS / Windows)
1. Ensure JDK 17+ and Android SDK (API 36) are installed and `ANDROID_SDK_ROOT` is set.
2. Build a debug APK:
   ```bash
   gradle :app:assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`
3. Build a signed release APK / AAB (set `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`):
   ```bash
   gradle :app:assembleRelease
   # or Android App Bundle:
   gradle :app:bundleRelease
   ```
   Output APK: `app/build/outputs/apk/release/app-release.apk`

### Option B: Using Android Studio
1. Open the project root in **Android Studio Ladybug / Meerkat+**.
2. Wait for Gradle Sync to finish.
3. Click **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

---

## 3. Android 10+ Installation Guide

1. Transfer `app-debug.apk` (or `app-release.apk`) to your Android 10+ phone, or install via USB debugging:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
2. On-device APK install: Tap the APK file in **Files**, allow **Install unknown apps** for your file manager when prompted, and tap **Install**.
3. Open **AI Mobile Agent 2.0** and visit the **Perms** tab to review ON/OFF status for:
   - **Microphone (`RECORD_AUDIO`)**: Bilingual Hindi + English voice recognition (`hi-IN` / `en-IN`).
   - **Camera (`CAMERA`)**: Live CameraX photo capture for Gemini Vision & Instagram sharing.
   - **Photo Picker**: Zero-permission system media picker (no broad storage permission needed).
   - **Contacts (`READ_CONTACTS`) & Call (`CALL_PHONE`)**: Contact lookup and confirmed calling.
   - **Notification Access (`BIND_NOTIFICATION_LISTENER_SERVICE`)**: Tap **Open Settings > Notification Access > AI Mobile Agent 2.0 > Allow**.
   - **Accessibility Service (`BIND_ACCESSIBILITY_SERVICE`)**: Tap **Open Settings > Accessibility > Installed Apps > AI Mobile Agent UI Automation > Turn ON**.

---

## 4. Deploying the Netlify Web Dashboard & Connecting the APK

1. Deploy the `netlify-companion/` directory to Netlify (via Netlify CLI or Git integration):
   ```bash
   cd netlify-companion
   npx netlify deploy --prod
   ```
2. In **Netlify Site Settings > Environment variables**, optionally configure:
   - `GEMINI_API_KEY`: Your Gemini API key for the Netlify web dashboard's `gemini-proxy.mjs` function.
   - `AGENT_BRIDGE_TOKEN`: A strong shared secret token to authenticate Android-to-Netlify HTTPS requests.
3. In the Android app, open the **Netlify** tab:
   - Enter `https://<your-site>.netlify.app/.netlify/functions/agent-bridge`
   - Enter the same `AGENT_BRIDGE_TOKEN` (if configured on Netlify)
   - Tap **Save Bridge** and **Sync HTTPS Now**.

---

## 5. Official WhatsApp & Instagram Credentials (Optional)

- **Default zero-credential mode**: WhatsApp (`wa.me` / `com.whatsapp` Intent) and Instagram (`ACTION_SEND` + `FileProvider`) work immediately out of the box with mandatory user confirmation before execution.
- **Direct Graph API mode (Business/Creator accounts)**: In the **Netlify** tab under *Official Meta Graph API Credentials*, optionally enter your Meta `Phone Number ID` + `Bearer Token` (WhatsApp Cloud API v21.0) or `Instagram Business Account ID` + `Access Token` (Instagram Graph API v21.0).

---

## 6. Creating a Clean ZIP Source Package

Run:
```bash
bash scripts/package-source.sh ai-mobile-agent-2.0-source.zip
```
