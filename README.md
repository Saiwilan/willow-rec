# Willow

**Willow** is a lightweight, privacy-first voice memo and live transcription app for Android. Capture thoughts in-app or by pressing and holding the power button as your Digital Assistant—transcribing speech **on-device** in real time with **Cactus Whistle** (and downloadable **Shruti** models for Hindi/Telugu), optionally formatting messy transcripts into clean prose with **Rambeller Format**.

---

## Screenshots

| Library (Card View) | Library (Grouped List) | Global Search |
| :---: | :---: | :---: |
| <img src="docs/screenshots/library-cards.png" width="240" alt="Library Card View" /> | <img src="docs/screenshots/library-list.png" width="240" alt="Library List View" /> | <img src="docs/screenshots/global-search.png" width="240" alt="Global Search" /> |

| Live Recording (Aurora) | View Audio & Transcript | Settings Hub |
| :---: | :---: | :---: |
| <img src="docs/screenshots/record-aurora.png" width="240" alt="Live Recording Screen" /> | <img src="docs/screenshots/detail-player.png" width="240" alt="View Audio Detail Screen" /> | <img src="docs/screenshots/settings-hub.png" width="240" alt="Settings Hub" /> |

| Power Assistant Setup | Voice Engine & Languages |
| :---: | :---: |
| <img src="docs/screenshots/settings-assistant.png" width="240" alt="Power Assistant Settings" /> | <img src="docs/screenshots/settings-engine.png" width="240" alt="Voice Engine Settings" /> |

### Power-Button Digital Assistant Capture

Pressing and holding the power button launches Willow over whatever is currently on screen with an expanding AGSL wave-refraction blur, subtle talking aurora, live transcription, and instant controls to stop live text or detach the screen capture.

| Wave Refraction Transition | Frosted Live Capture |
| :---: | :---: |
| <img src="docs/screenshots/assistant-wave.png" width="380" alt="Power Button Wave Refraction" /> | <img src="docs/screenshots/assistant-frosted.png" width="380" alt="Frosted Assistant Capture" /> |

---

## Design Mockups

| Navigation & Pill States | Frosted Screen Capture | Grouped List | Expressive Settings |
| :---: | :---: | :---: | :---: |
| <img src="docs/mockups/nav-pill-states.jpg" width="210" alt="Navigation Pill States Mockup" /> | <img src="docs/mockups/frosted-capture-mockup.jpg" width="210" alt="Frosted Capture Mockup" /> | <img src="docs/mockups/library-list-mockup.jpg" width="210" alt="Library List Mockup" /> | <img src="docs/mockups/settings-segmented-mockup.jpg" width="210" alt="Segmented Settings Mockup" /> |

---

## Features

- **Power-Button Digital Assistant (`VoiceInteractionService`)**
  - Press and hold the power button from any screen to launch Willow's frosted recording overlay automatically.
  - Receives the current screen image via Android's `VoiceInteractionSession.onHandleScreenshot` without requiring a `MediaProjection` cast dialog.
  - **AGSL Wave Bulge & Refraction** (`RuntimeShader` on Android 13+) sweeps outward from the power button edge, refracting and progressively frosting the captured screen.
  - **Subtle Talking Aurora** breathes softly with your voice over the frosted capture backdrop.
  - **Quick Toggles** bottom-right (`Stop text` / `Text off`, `Stop screen`) let you pause live transcription or detach the screen capture mid-recording.
  - **Clean Lifecycle Shutdown**: Closing the app or dismissing the assistant overlay immediately stops the microphone and finalizes the session.
- **Consistent Floating Pill Navigation Bar**
  - Persistent solid-grey pill navigation bar across **Record**, **Library**, **Settings**, and detached **Global Search**, morphing smoothly into the oversized scalloped **Recording Pill** (`Pause` · `Timer + Pulsing Burst` · `Discard`) during recording.
- **Global Search**
  - Search bar anchored right above the navigation pill; filters across recording titles, raw transcripts, formatted transcripts, and detected languages with contextual match snippets and `All` / `Transcripts` / `Captures` chips.
- **Card & Grouped List Library Views**
  - Switch between rich blurred-screenshot **Card** view and compact month-grouped **List** view (persisted via DataStore).
- **Material 3 Expressive Settings & Detail View**
  - Categorized Settings hub (**Power button assistant**, **Voice engine & language**, **Rambeller AI format**, **About Willow**) using Material 3 Expressive segmented containers.
  - Expressive audio player with shape-morphing play/pause button, `±10s` scrub buttons, expandable screenshot viewer, one-tap copy, and `Raw` / `Rambled` segmented toggle.
- **On-Device Speech Recognition**
  - **Cactus Whistle** (`whistle.cact`, 16.9 MB bundled) streams 16 kHz mono PCM through JNI (`libcactus.a` runtime 4.2.2) for real-time lyrics-style transcription in 7 languages with auto-detect (`en`, `de`, `fr`, `es`, `it`, `nl`, `pl`).
  - **Shruti** models (`hi`, `te`) download on demand with SHA-256 verification.
- **Rambeller Format (Optional)**
  - Formats raw transcripts into clean paragraphs using your own HTTPS API key (OpenAI, Groq, OpenRouter, Gemini, Mistral, or custom OpenAI-compatible endpoint)—runs only when you tap **Rambler Format**.

---

## Setup Power-Button Capture

1. Open **Settings → Power button assistant → Manage in Digital assistant settings**.
2. Set **Default digital assistant app** to **Willow** and turn on **Use screenshot**.
3. In Android **System → Gestures → Press & hold power button**, select **Digital assistant**.

---

## Privacy & Security

- **Local-first**: Audio recordings, screenshots, and live Whistle/Shruti transcripts are processed and stored locally on-device.
- **Backup & transport hardening**: `android:allowBackup="false"` and `android:usesCleartextTraffic="false"` in `AndroidManifest.xml`; Rambeller API calls enforce `https://` (loopback `localhost`/`127.0.0.1` permitted for local endpoints).
- **Clean media cleanup**: Deleting a memo removes both its `.wav` file and attached `.png` screenshot; orphan files are pruned on startup.

---

## Building

Requirements: JDK 17, Android SDK 35, NDK, and CMake 3.22.1.

```bash
./gradlew :app:assembleDebug      # Outputs app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease    # Minified release build
```

Install on an `arm64-v8a` Android device:

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

---

## Architecture

```text
app/src/main/
├── cpp/                  JNI shim (willow_jni.c) + Cactus 4.2.2 native runtime (arm64-v8a)
├── assets/               Bundled whistle.cact speech weights
└── java/com/willow/app/
    ├── assistant/        VoiceInteractionService stack + AssistantCaptureController
    ├── audio/            AudioRecord 16 kHz capture loop & WAV I/O
    ├── ai/               RambellerService (OpenAI-compatible) & DataStore settings
    ├── capture/          ACTION_ASSIST fallback activity & frosted blur helpers
    ├── data/             Room database (v2), DAO, and RecordingRepository
    ├── playback/         Media3 ExoPlayer shared playback controller
    ├── ui/               Jetpack Compose screens & Material 3 Expressive components
    └── whisper/          WhistleEngine, SpeechModels, and SHA-256 VoiceModelStore
```
