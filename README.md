# GI — AI Studio Mobile + AI Agent

Android app shell for Google AI Studio plus a lightweight Gemini-powered file assistant.

## Features
- Opens Google AI Studio in an Android Custom Tab, preserving compatibility with the installed browser's sign-in flow.
- Agent chat powered by Gemini 2.5 Flash.
- Saves generated text/code through Android's system document picker (Storage Access Framework).
- Dark, lightweight native UI; no broad storage permission.

## Build
Requires JDK 17, Android SDK 35 and Gradle 8.9+.

```bash
gradle assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## First launch
1. Open **Настройки**.
2. Enter your own Gemini API key. It is stored in app-private preferences and is not included in the repository.
3. Return to **AI Agent** and send a prompt.
4. Use **Сохранить файл** to choose where to save generated output.

## Notes and limits
- AI Studio is a Google web app. It opens in a Custom Tab to preserve browser sign-in compatibility; the app cannot guarantee Google's own service will never lag on every device or network.
- The agent generates content and saves files only after the user chooses a destination in the Android file picker. It does not get unrestricted phone access, run arbitrary shell commands, silently modify apps, or bypass Android permissions.
- API usage may be subject to Google Gemini API limits and charges. Keep the key private.
