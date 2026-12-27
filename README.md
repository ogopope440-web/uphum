# Humu (Android)

Native Kotlin & Jetpack Compose rewrite of the imported **Humu** (`com.humu.assistant` v0.2.0) APK archive.

## Features
- **Home**: Original Humu neon portrait hero, personalized Bangla/English greeting, Away Mode return banner, quick composer with Photo Picker, and glowing **Tap to Talk** launcher.
- **Live Voice (`ListeningScreen`)**: Animated cosmic planet voice orb with `SpeechRecognizer` input, `TextToSpeech` voice output, mute, live transcript, and reactive states.
- **Chat (`ChatScreen`)**: Streaming bilingual Bangla/English AI conversation powered by **Firebase AI Logic** (`gemini-4-hydrogen` with automatic `gemini-3.5-flash-lite` failover), Photo Picker vision analysis, phone action tool execution, copy/replay, and saved conversation history.
- **Forge (`ForgeScreen`)**: AI single-file HTML/CSS/JS web-app builder with live sandboxed `WebView` preview, syntax code view, project chips, and `FileProvider` HTML sharing.
- **Two-Way Voice Translator / দোভাষী (`TranslatorScreen`)**: Live bilingual voice & text translator across 18+ languages with Auto Detect, language swap, and TTS replay.
- **Phone Tools & Settings (`SettingsScreen`)**: Launch installed apps (Bangla/English names), alarms, timers, flashlight, calls, WhatsApp/SMS intents, Android Settings shortcuts, device info, Away Mode notification monitor, scheduled reminders (`AlarmManager`), persona modes (`Assistant`, `Friendly`, `GF Mode`, `Professional`), and language preferences.

## Technical Notes
- Built with Kotlin, Jetpack Compose, Material 3, Navigation Compose, DataStore Preferences, and Firebase AI Logic + App Check (no hardcoded API keys).
- Broad storage permissions are omitted in favor of the Android Photo Picker.
- Accessibility screen automation and background wake-word hotword service from the original APK were omitted because they require special privileged system flows not included in this rewrite.
