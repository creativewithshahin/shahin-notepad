# Shahin Notepad — Mint Liquid Glass Android Notes App

> Clean Android notepad with Bangla AI voice typing by ShaHin RaHman.
> 🌐 Website: https://creativewithshahin.onrender.com · 👤 ShaHin RaHman (@creativewithshahin) · #creativewithshahin #BYDShahin

---

# Shahin Notepad 🌿

A clean, simple notepad for Android with a **Mint Liquid Glass** design —
pale mint gradient, frosted glass cards, big readable text and premium icons.
Only the important things, nothing extra.

The one AI feature: **voice typing for long notes**. Tap the mic, speak in
Bangla for as long as you like, tap Stop — Gemini turns it into neat Bangla
text with correct spelling and punctuation, right inside your note.
Uses your own free Gemini API key, stored encrypted on your phone only.

## 📥 Download & Install

1. Open this repository's **Releases** page on GitHub.
2. Download the latest `ShahinNotepad-v*.apk` file.
3. Open the downloaded file on your Android phone and tap **Install**.
   - Android may ask permission to install from your browser/file manager —
     allow it for this install.
4. Open **Shahin Notepad** and start writing.

> Requires Android 8.0 (API 26) or newer.

## ✨ Features

- **Mint Liquid Glass UI** — frosted pastel glass cards in two columns,
  yellow filter pill, floating + and mic buttons, clean drawn icons
- **Notes + search** — find any note by title or text
- **Filters** — All Notes / To-Do / Images / Important
- **Checklist** — tickable to-do lines inside any note
- **Photo notes** — attach from gallery or camera
- **Pin & Important** — keep special notes on top / starred
- **Trash** — delete with restore, or delete forever
- **Share** any note as text
- **AI voice typing** — long Bangla dictation (auto-segments every
  4 minutes) transcribed by Gemini into neat, punctuated Bangla
- **Offline-first** — notes stored locally in SQLite on your phone

## 🎙️ AI voice typing setup

1. Get a free Gemini API key from Google AI Studio.
2. In the app: tap the grid icon (top right) → **Settings**.
3. Paste your key, tap **Save**, then **Key test**.
4. Default model: `gemini-3.5-flash-lite` (you can change it in Settings).
5. Tap the mic button, speak, tap **Stop** — done.

Your key is encrypted with the Android KeyStore and never leaves your phone
except to call Google's Gemini API directly.

## 🛠️ Build from source

No Gradle needed — plain Java with a manual pipeline
(aapt2 + javac + d8 + zipalign + apksigner):

```bash
# needs OpenJDK 17 and Android SDK platform 34 + build-tools 34.0.0
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./build.sh
```

This produces `ShahinNotepad-v2.apk` (debug-signed, sideload install).

## 📝 Notes

- Package: `com.shahin.notepad`
- Version 2.0 installs over 1.0 and keeps your existing notes.
- No cloud sync, no account, no tracking.


---

Made with ❤️ by **ShaHin RaHman** · [creativewithshahin.onrender.com](https://creativewithshahin.onrender.com) · [GitHub @creativewithshahin](https://github.com/creativewithshahin) · #creativewithshahin #BYDShahin
