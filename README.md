# Shahin Notes ✨

A personal AI notepad for Android with a premium **purple liquid-glass** design.

Write notes, make checklists, record voice notes, attach photos, set reminders,
lock private notes with a PIN, and use Gemini AI tools — summary, rewrite,
Bangla ↔ English translation, title/tag suggestions and voice-to-text —
with your own free Gemini API key.

## 📥 Download & Install

1. Open this repository's **Releases** page on GitHub.
2. Download the latest `ShahinNotepad-v*.apk` file.
3. Open the downloaded file on your Android phone and tap **Install**.
   - Android may ask permission to install from your browser/file manager —
     allow it for this install.
4. Open **Shahin Notes**, choose your Smart Role, and start writing.

> Requires Android 8.0 (API 26) or newer.

## ✨ Features

- **Liquid-glass purple UI** — frosted glass cards, big touch-friendly buttons
- **Smart Role onboarding** — Student / Worker / Freelancer / Other workspace
- **AI Note Agent templates** — Travel Journal, Class Summary, Meeting Notes,
  Daily Journal, Shopping List, Idea Note, Expense Note, Goal Plan
- **Knowledge Hub home** — search, category filter chips, pinned & favourite notes
- **Full editor** — formatting toolbar (bold, italic, underline, heading,
  bullet list, checklist, quote), tickable action items, tags, reference link,
  word count, edited time
- **Categories** — Personal, Work, Finance, Health, Passwords, Travel,
  Education + create your own, with note counts
- **Voice notes** — record, play back, and transcribe to text with AI
- **Photo notes** — attach from gallery or camera
- **Reminders** — per-note reminder with notification
- **PIN lock** — app lock and per-note lock (PIN stored hashed, never plain)
- **Archive & Trash** — restore or delete forever
- **Share / copy / duplicate** notes, sort options, accent colour themes
- **Backup export** — export all notes to a text file
- **Offline-first** — notes stored locally in SQLite on your phone

## 🤖 Gemini AI setup (optional)

AI tools use **your own** Google Gemini API key — it is never hard-coded and
never leaves your phone except to Google's Gemini API.

1. Get a free key from [Google AI Studio](https://aistudio.google.com/apikey).
2. In the app: **Settings → Gemini AI** → paste the key → **Save key & model**.
3. Tap **Key test** to confirm it works.
4. Default model: `gemini-3.5-flash-lite` (you can change it in Settings;
   display names like "Gemini 3.5 Flash Lite" are normalised automatically).

The key is encrypted with an AndroidKeyStore AES-GCM key and stored only in
app-private storage.

## 🛠️ Build from source

No Gradle needed — plain Java with a manual `aapt2 + javac + d8` pipeline.

Requirements: OpenJDK 17, Android SDK platform 34 + build-tools 34.0.0.

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./build.sh
```

This produces `ShahinNotepad-v1.apk` (debug-signed), verified with
zipalign + apksigner.

## 📸 Screenshots

<!-- Add screenshots here: onboarding, home dashboard, editor, categories -->

## ⚠️ Honest limitations (v1)

- Debug-signed APK (fine for personal/public sideloading, not Play Store).
- Camera photos are saved at thumbnail resolution; gallery photos are full copies.
- Locked notes are PIN-gated in the UI; note contents are not yet encrypted
  at rest. Do not store banking passwords yet.
- No cloud sync yet — use **Settings → Backup export** to keep a copy.
- AI features need internet and your own Gemini key; everything else works offline.

## License

Personal project by ShaHin RaHman. Free to download and use.
