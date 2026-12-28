# Symvora

Tap where it hurts, answer a few questions, and see how soon to get care, what it could be and what to do now. Built for people who can't easily see a doctor.

Symvora gives general information. It is not a medical device and does not diagnose, treat, cure or prevent any medical condition. The guide was written from NHS and WHO pages but has not been reviewed by a clinician.

**Try it on any phone:** https://symvora.netlify.app. In Chrome or Safari, choose "Add to Home Screen" to install it.

<img src="docs/home.png" width="200" alt="A figure of a person with a label for each part of the body"> <img src="docs/signs.png" width="200" alt="Choosing warning signs"> <img src="docs/answer.png" width="200" alt="An answer with a thermometer showing how soon to get care"> <img src="docs/dark.png" width="200" alt="The home screen in dark mode">

## How an answer is made

1. **The built-in guide** turns the choices into a level: home, visit, soon or now. It runs on the device, works offline and needs no key.
2. **AI is optional.** With a key on the server, it adds detail. It can raise the level but never lower it. If it fails, the guide's answer is shown.
3. Words that suggest an emergency or a crisis are caught on the device before anything is sent.

## What's here

| Folder | What it is |
| --- | --- |
| `app/` | The Android app (Kotlin, Jetpack Compose, Android 7 to 16) |
| `web/public/` | The web version, with the same screens, plus the privacy policy |
| `web/public/data/guide.json` | The guide: symptoms, warning signs, rules, advice and sources |
| `web/public/data/red-flags.json` | The emergency and crisis words |
| `web/public/js/engine.js` and `app/.../data/Engine.kt` | The code that reads the guide, once for each platform |
| `web/netlify/functions/` | The server, for AI answers and reports |

Both apps read the same two data files. `web/test/cases.json` lists sample checks with their answers, and both test suites run all of them, so the app and the website can't drift apart. After changing the guide, run `UPDATE=1 npm test` in `web` and read the diff.

## Run it

- **Android:** open the folder in Android Studio and press Run.
- **Website:** `cd web && npm install && npm run preview`, then open http://localhost:8888. Add `AI=1` in front to try it with a made-up AI answer.
- **Tests:** `./gradlew testDebugUnitTest connectedDebugAndroidTest` and `cd web && npm test`.

Every push is built and tested on GitHub. To get an APK to install, open the latest run under **Actions** and download `symvora-debug-apk`.

## The AI key

Never put a key in the app or in this repo. Set it as `DEEPSEEK_API_KEY` in Netlify, under the project's environment variables, then redeploy. Without it, the server uses Netlify's AI Gateway if the account has it. With neither, Symvora runs on the guide alone.

The server stops at 150 checks a day (`DAILY_LIMIT` in `check.mjs`) and 20 requests a minute per person, so a stranger can't run up the bill.

## Making a release

1. Raise `versionCode` in `app/build.gradle.kts`.
2. In Android Studio choose Build, Generate Signed App Bundle, and use the original signing key.
