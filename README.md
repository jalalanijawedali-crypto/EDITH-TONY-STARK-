# EDITH AI — Personal Android Voice Assistant

EDITH AI is a native Android personal voice assistant written in **Kotlin** and **Jetpack Compose (Material 3)**, designed for hands-free voice interaction, multilingual command understanding (**Roman Urdu, Urdu script, and English**), local device automation, and persistent personal memory.

It is configured as `com.edith.ai` (`EDITH AI`, `v1.0.0`) and tuned for low-overhead operation on budget Android 13 hardware such as the **Infinix Smart 7 HD**.

---

## 1. Introduction

EDITH AI combines an on-device offline command engine, local Room memory, foreground wake-word monitoring, Android `TextToSpeech` voice output, and **Firebase AI Logic (Gemini)** cloud reasoning into a futuristic dark-themed HUD interface.

Instead of acting as a generic push-to-talk chatbot, EDITH AI remembers your identity (`Abid`, addressed as `Sir` / `Abid Sir`), language preference, and personal notes locally across app restarts while routing supported phone actions safely through confirmation prompts and standard Android system APIs.

---

## 2. Features

### Implemented Features
1. **Gemini AI Integration (`Firebase AI Logic`)**
   - Uses `com.google.firebase:firebase-ai` (`gemini-3.8-flash` streaming primary with `gemini-3.5-flash-lite` fallback) protected by Firebase App Check.
   - Understands mixed-language prompts in **Roman Urdu**, **Urdu script**, and **English**, returning structured action intents and concise spoken replies.
2. **Offline Command Engine (`LocalCommandParser`)**
   - Handles deterministic commands directly on-device without waiting for cloud AI (app launching, flashlight toggle, web search, opening settings, battery/time/status checks, memory recall, reminders, calls, SMS, and WhatsApp draft intents).
3. **Hands-Free Wake Word Detection (`"Hey EDITH"`)**
   - **Speech Wake Mode**: Lightweight background `SpeechRecognizer` loop inside `EdithAssistantService` listening for `"Hey EDITH"` / `"EDITH"`.
   - **Acoustic MFCC-DTW Mode (`MfccWakeDetector`)**: Local 16 kHz PCM VAD + 13-coefficient MFCC-DTW keyword spotter (requires enrolling 3 voice samples in the **System** tab).
4. **Background Foreground Service (`EdithAssistantService`)**
   - Runs as an Android 13+ `foregroundServiceType="microphone"` service with a persistent notification and Pause / Resume / Stop actions.
5. **Natural Female Voice Response (`SpeechOutputManager`)**
   - Selects available female/natural English or Urdu `TextToSpeech` voices on the device and supports conversational follow-up listening after speaking.
6. **Personal Local Memory (`Room Database`)**
   - Persists user identity (`Abid`, `Sir`), language preference (`AUTO`, `ENGLISH`, `ROMAN_URDU`, `URDU`), saved memory entries, conversation history, and scheduled reminders locally in SQLite via Room (`EdithDatabase`).
7. **Android Application Launching (`AppLauncherManager`)**
   - Discovers installed launchable apps via Play-compliant `<intent>` `<queries>` (no `QUERY_ALL_PACKAGES`) and supports Roman Urdu, Urdu, and English app aliases (YouTube, WhatsApp, Chrome, Camera, Settings, etc.).
8. **Confirmation-Gated Phone Automation (`SystemActionsManager`, `ContactLookupManager`)**
   - **Phone Calls**: Looks up matching contacts, disambiguates multiple numbers, asks explicit user confirmation before dialing/calling via `CALL_PHONE` / `ACTION_DIAL`.
   - **WhatsApp & SMS**: Resolves contacts and pre-fills messages; WhatsApp messages open via Android intent handoff so you confirm and tap Send inside WhatsApp.
   - **Utilities**: Camera2 flashlight toggle, web search, system settings shortcuts, local `AlarmManager` reminders, and explicit-permission notification reading (`EdithNotificationListenerService`).
9. **Futuristic HUD Interface (Jetpack Compose)**
   - Four primary destinations: **HUD** (animated `HolographicOrb`, transcript, confirmation cards, status pills), **Memory** (profile, saved facts, conversation log), **System** (apps, wake-word MFCC enrollment, permissions & service controls), and **Settings** (voice, language, wake mode, diagnostics).

---

## 3. Screenshots

> **Note:** No device screenshots are bundled in this repository yet because builds in the cloud generator run headless without an attached Android display. After installing `EDITH AI` on your Infinix Smart 7 HD, you can capture screenshots of the four screens and place them under `docs/screenshots/`:
> - `docs/screenshots/hud_screen.png` — Central animated holographic orb & live voice transcript
> - `docs/screenshots/memory_screen.png` — Saved user profile (`Abid` / `Sir`) & persistent facts
> - `docs/screenshots/system_screen.png` — Installed apps, wake-word enrollment & service controls
> - `docs/screenshots/settings_screen.png` — Language, voice pitch/speed & permission diagnostics

---

## 4. Technical Architecture

- **Language:** Kotlin (`JVM 11`, Compose Compiler, KSP)
- **UI Toolkit:** Jetpack Compose + Material Design 3 + Navigation Compose
- **Architecture:** MVVM + unidirectional `StateFlow` (`EdithViewModel`, `EdithContainer`)
- **Local Storage:** Room (`EdithDatabase`, `EdithDao`, `MemoryRepository`)
- **Cloud AI:** Firebase AI Logic (`Firebase.ai`) + Firebase App Check (`DebugAppCheckProviderFactory` in debug, `PlayIntegrity`/`Recaptcha` configuration in release)
- **Audio & Voice Pipeline:**
  - `EdithAssistantService` (Foreground Microphone Service)
  - `MfccWakeDetector` (16 kHz `AudioRecord` PCM + 13-MFCC DTW)
  - `EdithSpeechEngine` (Android `SpeechRecognizer`)
  - `SpeechOutputManager` (Android `TextToSpeech`)
- **Command Routing:**
  - `EdithAssistantCoordinator` -> `LocalCommandParser` (fast deterministic offline match) -> `GeminiAssistantEngine` (streaming structured JSON fallback when online)

---

## 5. Android Requirements

- **Application Name:** `EDITH AI`
- **Application ID:** `com.edith.ai`
- **Version:** `1.0.0` (`versionCode = 1`)
- **Minimum SDK:** API `24` (Android 7.0+ — compatible with Android 8.0+ and Android 13)
- **Compile & Target SDK:** API `36`
- **Primary Target Device:** Infinix Smart 7 HD (Android 13 / Go-class RAM & battery budget)
- **Build Toolchain:** JDK 17, Gradle `9.3.1`, Android Gradle Plugin + Kotlin Compose

---

## 6. Project Structure

```text
edith-ai-assistant/
├── .github/
│   └── workflows/
│       ├── android-build.yml        # CI build, unit tests & EDITH-Android-APK artifact
│       └── android-release.yml      # Tag-triggered signed release APK publisher
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/example/
│   │   │   │   ├── EdithApplication.kt
│   │   │   │   ├── MainActivity.kt
│   │   │   │   ├── actions/         # AppLauncherManager, ContactLookupManager, SystemActionsManager
│   │   │   │   ├── ai/              # EdithIntent, LocalCommandParser, GeminiAssistantEngine, Coordinator
│   │   │   │   ├── core/            # AppCheckHelper, EdithContainer
│   │   │   │   ├── data/local/      # Room entities, DAO, EdithDatabase, MemoryRepository
│   │   │   │   ├── service/         # EdithAssistantService, NotificationListener, ReminderReceiver
│   │   │   │   ├── ui/              # EdithViewModel, HolographicOrb, Hud/Memory/System/Settings screens
│   │   │   │   └── voice/           # MfccWakeDetector, EdithSpeechEngine, SpeechOutputManager
│   │   │   ├── res/                 # Custom EDITH adaptive icons, Orbitron/Jakarta/Mono fonts, strings
│   │   │   └── AndroidManifest.xml
│   │   └── test/java/com/example/   # Unit & Robolectric tests
│   ├── build.gradle.kts
│   ├── google-services.example.json # Sanitized template (real google-services.json is gitignored)
│   └── proguard-rules.pro
├── gradle/
│   └── libs.versions.toml
├── .env.example
├── .gitignore
├── build.gradle.kts
├── metadata.json
├── settings.gradle.kts
└── README.md
```

---

## 7. Local Build Instructions

### Prerequisites
- **JDK 17**
- **Android SDK** (Platform 36, Build-Tools)
- **Gradle 9.3.1** (or generate the Gradle wrapper locally with `gradle wrapper --gradle-version 9.3.1`)

### Optional: Firebase Config for Cloud Gemini AI
Copy `app/google-services.example.json` to `app/google-services.json` and populate it with your Firebase Android app config (`package_name: "com.edith.ai"`), or download `google-services.json` from the Firebase Console.
> Without `app/google-services.json`, Gradle still compiles the APK cleanly (`MissingGoogleServicesStrategy.WARN`), and all offline commands, wake-word, Room memory, and device automation still work; cloud Gemini responses simply remain inactive until configured.

### Build Debug APK Locally
```bash
# Run unit & Robolectric tests
gradle :app:testDebugUnitTest

# Build installable Debug APK
gradle :app:assembleDebug
```
Output APK path:
`app/build/outputs/apk/debug/app-debug.apk`

### Build Signed Release APK Locally
Create an upload keystore (keep it safe and **never** commit `.jks` or `.keystore` files to Git):
```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```
Export environment variables and run release build:
```bash
export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
export STORE_PASSWORD="your-store-password"
export KEY_PASSWORD="your-key-password"

gradle :app:assembleRelease
```
Output APK path:
`app/build/outputs/apk/release/app-release.apk`

---

## 8. Cloud Build Setup from an Android Phone (GitHub Actions)

### Phone-Only Setup (No Computer or Laptop Needed)
1. **Option A — Direct Push from AI Studio (Fastest):**
   - Open the AI Studio **Settings / Export menu** on your Android browser and choose **Push to GitHub** (or **Generate APK** if available directly in the menu), naming the repository `edith-ai-assistant`.
2. **Option B — Export Project ZIP & Push from Android:**
   - Use AI Studio's **Export as ZIP** option in the settings menu to download the complete source archive onto your phone.
   - Extract the ZIP in **Files by Google** and push to a new GitHub repository named `edith-ai-assistant` using **Termux** (`pkg install git`) or GitHub mobile web (Desktop site mode).
3. **Cloud Build Runs Automatically:**
   - Once `main` receives the project, `.github/workflows/android-build.yml` runs on GitHub's cloud servers, initializes Gradle `9.3.1`, executes unit tests, and produces `EDITH-Android-APK` containing `app-debug.apk`.
   - You can also trigger a build manually anytime on your phone under **Actions -> EDITH AI Android Build -> Run workflow**.

### Desktop CLI Setup (Optional)
```bash
git init
git add .
git commit -m "Initial commit: EDITH AI Android assistant"
git branch -M main
git remote add origin https://github.com/<your-username>/edith-ai-assistant.git
git push -u origin main
```
`.gitignore` automatically excludes `app/google-services.json`, `*.jks`, `*.keystore`, `debug.keystore`, `.env`, `local.properties`, and build directories so no credentials are committed.

### Configure GitHub Repository Secrets (Recommended)
In GitHub -> **Repository -> Settings -> Secrets and variables -> Actions -> New repository secret**:

| Secret Name | Purpose | Required? |
|---|---|---|
| `GOOGLE_SERVICES_JSON` | Base64-encoded `app/google-services.json` (`base64 -w 0 app/google-services.json`) so CI APKs include Firebase AI Logic | Optional (required for cloud Gemini AI) |
| `RELEASE_KEYSTORE_BASE64` | Base64-encoded `my-upload-key.jks` (`base64 -w 0 my-upload-key.jks`) | Optional for debug builds; required for signed release APKs |
| `STORE_PASSWORD` | Keystore password | Required with `RELEASE_KEYSTORE_BASE64` |
| `KEY_PASSWORD` | `upload` key alias password | Required with `RELEASE_KEYSTORE_BASE64` |

### Trigger Automated Builds
- **Automatic:** Every push to `main` runs `.github/workflows/android-build.yml` (unit tests + Debug APK + Release APK if signing secrets exist).
- **Manual:** Open the **Actions** tab -> **EDITH AI Android Build** -> **Run workflow**.
- **Tagged Release (`v1.0.0`, etc.):** Pushing a tag like `git tag v1.0.0 && git push origin v1.0.0` triggers `.github/workflows/android-release.yml` to publish a signed Release APK under **GitHub Releases** (requires the release signing secrets above).

---

## 9. How to Download the APK from GitHub (On Android Phone)

1. Open your GitHub repository (`edith-ai-assistant`) in **Chrome** on your Android phone (make sure you are signed in to GitHub).
2. Tap the **Actions** tab at the top.
3. Tap the latest completed **EDITH AI Android Build** workflow run (green checkmark).
4. Scroll down to the **Artifacts** section.
5. Tap **`EDITH-Android-APK`** to download the `.zip` archive to your phone's `Downloads` folder.
6. Open **Files by Google**, tap the downloaded `.zip`, and tap **Extract** to obtain:
   - `app-debug.apk` / `EDITH-AI-v1.0.0-debug.apk`
   - `app-release.apk` / `EDITH-AI-v1.0.0-release.apk` (present when release signing secrets are configured)

*(If you published a version tag with `android-release.yml`, you can also download the `.apk` directly from the **Releases** page on GitHub without extracting a `.zip`.)*

---

## 10. Installation Instructions (Infinix Smart 7 HD — Android 13)

1. Transfer the extracted `.apk` file to your **Infinix Smart 7 HD** (or download it directly via Chrome on the phone and unzip with Files by Google).
2. Tap the `.apk` file to install.
3. If Android prompts **"For your security, your phone currently isn't allowed to install unknown apps from this source"**:
   - Tap **Settings** -> enable **Allow from this source** -> go back and tap **Install**.
4. Open **EDITH AI** and grant requested runtime permissions when prompted.
5. **Recommended Infinix XOS / Android 13 Background Setup** (prevents the OS from killing the `"Hey EDITH"` service):
   - Open **Settings -> App management -> EDITH AI -> Battery -> Unrestricted** (disable battery optimization for EDITH AI).
   - In **Phone Master / Power Marathon** (if present on XOS), exclude **EDITH AI** from aggressive background cleanup / auto-kill.
   - Keep the persistent microphone monitoring notification enabled so Android 13 treats `EdithAssistantService` as an active foreground service.

---

## 11. Permissions Explanation

| Permission / Declaration | Purpose in EDITH AI |
|---|---|
| `RECORD_AUDIO` | Captures microphone audio for local `"Hey EDITH"` wake-word detection and voice command recognition. |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MICROPHONE` | Required on Android 13+ to run hands-free background microphone monitoring with a visible persistent notification. |
| `POST_NOTIFICATIONS` | Displays the active monitoring status notification and scheduled local reminders. |
| `INTERNET` & `ACCESS_NETWORK_STATE` | Detects connectivity to switch between offline commands and Firebase AI Logic Gemini responses. |
| `READ_CONTACTS` | Finds contact names and phone numbers when you ask EDITH to call, SMS, or WhatsApp someone. |
| `CALL_PHONE` | Places confirmed phone calls after displaying the contact/number confirmation step. |
| `SEND_SMS` | Sends confirmed SMS messages after you approve the recipient and message text. |
| `BIND_NOTIFICATION_LISTENER_SERVICE` *(optional)* | Allows EDITH to read incoming notifications aloud only if you explicitly enable EDITH in Android Notification Access settings. |
| `<queries>` manifest declarations | Play-compliant package visibility to discover installed launcher apps, dialer, SMS, browser, speech recognition, and TTS engines without requesting `QUERY_ALL_PACKAGES`. |

---

## 12. API Key & Firebase AI Logic Setup

EDITH AI **does not hardcode any Gemini API key in source code** and does not require a separate `GEMINI_API_KEY` in `.env` when using **Firebase AI Logic**:

1. AI requests go through `com.google.firebase:firebase-ai` (`Firebase.ai`) and **Firebase App Check**.
2. Your Firebase project binding lives inside `app/google-services.json` (excluded from Git via `.gitignore`).
3. For GitHub Actions builds, encode your `app/google-services.json` as Base64 and store it in the `GOOGLE_SERVICES_JSON` repository secret so CI restores it transiently during APK compilation and deletes it immediately afterward.
4. For release builds, register your release signing certificate SHA-256 fingerprint in **Firebase Console -> Project Settings** and configure Firebase App Check (Play Integrity / reCAPTCHA) for `com.edith.ai`.

---

## 13. Build & Runtime Troubleshooting

- **Gradle complains `google-services.json` is missing locally:**
  - Copy `app/google-services.example.json` to `app/google-services.json` with valid Firebase values, or verify `MissingGoogleServicesStrategy.WARN` is present in `app/build.gradle.kts` (already configured so offline features still build).
- **`./gradlew: No such file or directory` locally:**
  - Generate the wrapper once using `gradle wrapper --gradle-version 9.3.1`, or run `gradle :app:assembleDebug` directly. (GitHub Actions initializes `./gradlew` automatically.)
- **App shows `"App not installed as package conflicts with an existing package"`:**
  - If switching between a Debug APK and a Release APK (which use different signing keys), uninstall the previous build first before installing the new one.
- **Voice recognition says no speech service available on Infinix:**
  - Ensure the **Google** app and **Speech Recognition & Synthesis from Google** are enabled and updated from Google Play Store, and download offline English/Urdu voice packs in Android Speech Settings for offline wake/voice recognition.
- **Wake word stops after screen off:**
  - On Infinix XOS (Android 13), set **EDITH AI** battery mode to **Unrestricted** and turn off **App Lock / Background Cleanup** restrictions for `EDITH AI`. Note that Android 13+ OEM firmware may still suspend microphone access under extreme Doze or if another app holds exclusive mic focus (phone calls).
- **Gemini responses time out or fail:**
  - Verify `app/google-services.json` belongs to the provisioned Firebase project for `com.edith.ai`, Firebase AI Logic API is enabled, App Check is registered for your APK's SHA-256 certificate, and the phone has active internet access.

---

## 14. Known Limitations

- **Verification Scope:** Unit tests and Debug APK compilation are verified in the automated build environment; **physical device testing on an Infinix Smart 7 HD has not been executed inside the cloud build container**, so OEM XOS power-management tuning should be validated directly on the phone.
- **WhatsApp Automation:** For security and Android/WhatsApp platform constraints, EDITH resolves the contact and pre-fills the WhatsApp message via standard Android share/chat intents—you still tap **Send** inside WhatsApp.
- **MFCC-DTW Offline Enrollment:** Acoustic MFCC wake-word detection starts working only after you record 3 `"Hey EDITH"` voice samples in the **System** tab; until then, use **Speech Wake** mode.
- **Android 13 Background Restrictions:** While `EdithAssistantService` uses the official `microphone` foreground service type, Android 13 blocks silent background mic recording if the app was launched entirely from boot without an interactive foreground start (`WHILE_IN_USE` mic policy) or if OEM power savers freeze background processes.

---

## 15. Future Updates & Signing Compatibility

- **Keep Your Upload Keystore Safe:** Always reuse the exact same `my-upload-key.jks` (`upload` alias) for every future Release APK. Android rejects in-place APK upgrades if the signing certificate changes.
- **Increment Versions Before Releases:** Increase `versionCode` (e.g., `2`) and `versionName` (e.g., `"1.0.1"`) in `app/build.gradle.kts` before tagging a new release (`v1.0.1`).
- **Switch Between Debug & Release:** Debug APKs are signed with `debug.keystore` and cannot upgrade over Release APKs signed with `my-upload-key.jks` without uninstalling first.
