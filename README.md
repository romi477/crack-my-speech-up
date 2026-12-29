<p align="center"><img src="docs/logo.svg" alt="Crack My Speech Up" width="128" height="128"></p>

# Crack My Speech Up

An Android app that turns speech into text on the phone. Press a button, speak Russian or English, press again, and the text
is there. It works offline. If you want more, one more button asks Claude to correct the text or translate it.

> **What leaves the phone.** Audio never does: it stays in memory and is never written to disk. Text goes to Anthropic only
> when you press **Fix text** or **To {language}**. Your API key is stored encrypted, with a key from Android Keystore.

## What it does

| | |
|---|---|
| Record | Up to 10 minutes. Recognized on the phone with [tinyasr](https://github.com/dkaraush/tinyasr) |
| **Fix text** | Corrects word endings, spelling, punctuation, and misheard words |
| **To {language}** | Translates into a language you add in Settings. Swipe the bottom panel to change it |
| Copy | Takes the result, or the recognized text while there is no result |
| Double tap on the result | Shows it full screen, to show it to someone |

## Requirements

| | |
|---|---|
| Phone | Android 8.0 or later, 64-bit ARM |
| Recording and recognition | Nothing else |
| Correction and translation | Internet and your own [Anthropic API key](https://platform.claude.com/), entered in Settings. Anthropic charges for these requests |

The default model is `claude-haiku-5-5`. You can change it in Settings.

## Build

There is no ready APK yet, so you build the app yourself.

**1. Once, install the tools:** Android Studio with Android SDK platform 37 and NDK `30.0.16248370`,
[Rust](https://rustup.rs), and

```bash
rustup target add aarch64-linux-android
```

```bash
cargo install cargo-ndk
```

**2. Once, download the speech models.** They are 40 MB and not in the repository.

```bash
scripts/fetch-tinyasr.sh
```

**3. Install it on your phone:** connect the phone and press **Run** in Android Studio. Or build only the APK, which appears
in `app/build/outputs/apk/debug/`:

```bash
./gradlew assembleDebug
```

## Limitations

| | |
|---|---|
| Spoken languages | Russian and English, one at a time, chosen in Settings |
| Typed text | Sent to Claude as if it were speech in the selected spoken language |
| Tablets and unfolded foldables | May ignore the portrait lock |

## Documentation

| | |
|---|---|
| [Changelog](CHANGELOG.md) | What shipped when |
| [AGENTS.md](AGENTS.md) | Project rules, tests, and release steps |

## Third-party parts

| | |
|---|---|
| [tinyasr](https://github.com/dkaraush/tinyasr), copied into `native/tinyasr` | [Apache 2.0](native/tinyasr/LICENSE) |
| Its speech models, trained on YODAS v3 (ESPnet) | CC BY 3.0 |
| [Silero VAD](https://github.com/snakers4/silero-vad), voice detection | MIT |
| [Onest](app/src/main/assets/Onest-OFL.txt) font | SIL Open Font License 1.1 |
