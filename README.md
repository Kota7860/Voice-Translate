# Voice Translate

Real-time speech-to-speech translation for Android with a floating subtitle overlay — inspired by live captioning tools like Google Meet auto-captions.

## What it does

- Listens to your microphone continuously
- Recognizes speech in the selected source language
- Translates it on-device using Google ML Kit (no API key required)
- Displays the translation as a **floating subtitle** visible over any app
- **Speaks the translation aloud** (text-to-speech) after each complete sentence

## How it works

```
Mic → Android SpeechRecognizer → ML Kit Translate → Subtitle overlay + TTS
         (continuous, auto-restarts)   (on-device)      (bottom of screen)
```

## Requirements

- Android 8.0+ (API 26)
- Google app installed (provides speech recognition)
- Internet connection for first-time model download (~30 MB per language pair)
- Works offline after models are downloaded

## Permissions needed

| Permission | Why |
|---|---|
| Microphone | Capture speech |
| Display over other apps | Show subtitle overlay |
| Internet | Download translation models |

## Building

### Option A — Android Studio (recommended)
1. Open the project root in Android Studio
2. Let Gradle sync (it will generate the Gradle wrapper automatically)
3. Run on a physical device (speech recognition may not work on emulators)

### Option B — Command line
```bash
# Generate Gradle wrapper (requires Gradle installed globally)
gradle wrapper --gradle-version 8.2.1

# Build debug APK
./gradlew assembleDebug

# APK output: app/build/outputs/apk/debug/app-debug.apk
```

## Usage

1. Open the app and select **Speak language** (what you'll say) and **Translate to** (output language)
2. Tap **Start** — grant microphone and overlay permissions when prompted
3. Minimize the app and start speaking — subtitles appear at the bottom of the screen
4. The translated text is also spoken aloud via the device speaker
5. Tap **Stop** in the persistent notification to end the session

## Supported languages

All languages supported by Google ML Kit Translate (~50 languages including English, Japanese, Spanish, Chinese, French, German, Korean, Arabic, Hindi, and more).
