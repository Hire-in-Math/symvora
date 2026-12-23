# Symvora

Describe your symptoms and see what it could be, how urgent it is and what to do next. Built for people who can't easily see a doctor.

Symvora gives general information from an AI. It is not a medical device and does not diagnose, treat, cure or prevent any medical condition.

**Try it on any phone:** https://symvora.netlify.app

<img src="docs/welcome.png" width="200" alt="Welcome screen"> <img src="docs/check.png" width="200" alt="Choosing symptoms"> <img src="docs/answer.png" width="200" alt="An answer with a thermometer showing how urgent it is"> <img src="docs/dark.png" width="200" alt="An answer in dark mode">

## What's here

| Folder | What it is |
| --- | --- |
| `app/` | The Android app (Kotlin, Jetpack Compose, Android 7 to 16) |
| `web/public/` | The web version, with the same screens, plus the privacy policy |
| `web/netlify/functions/` | The server. It holds the AI key and answers both the app and the website |
| `web/public/data/red-flags.json` | The emergency and crisis signs, shared by all three |

## Run it

- **Android:** open the folder in Android Studio and press Run.
- **Website:** `cd web && npm install && npm run preview`, then open http://localhost:8888. It uses a made-up answer instead of the AI.
- **Tests:** `./gradlew testDebugUnitTest connectedDebugAndroidTest` and `cd web && npm test`.

Every push is built and tested on GitHub. To get an APK to install, open the latest run under **Actions** and download `symvora-debug-apk`.

## The AI key

Never put a key in the app or in this repo. Set it as `DEEPSEEK_API_KEY` in Netlify, under the project's environment variables, then redeploy. Without it, the server uses Netlify's AI Gateway if the account has it.

The server stops at 150 checks a day (`DAILY_LIMIT` in `check.mjs`) and 8 a minute per person, so a stranger can't run up the bill.

## Making a release

1. Raise `versionCode` in `app/build.gradle.kts`.
2. In Android Studio choose Build, Generate Signed App Bundle, and use the original signing key.
