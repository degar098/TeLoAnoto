<p align="center">
  <img src="design/icono-app/play_store_512.png" width="120" alt="TeLoAnoto icon">
</p>

<h1 align="center">TeLoAnoto</h1>

<p align="center">
  <b>Pixel-art notes for Android — reminders, lists, and a diary and passwords encrypted behind your phone's PIN. Never online.</b><br>
  <a href="README.es.md">Leer en español</a>
</p>

<p align="center">
  <img src="docs/screenshots/notes.jpg" width="200" alt="Notes">
  <img src="docs/screenshots/tasks.jpg" width="200" alt="Task list">
  <img src="docs/screenshots/widget.jpg" width="200" alt="Home screen widgets">
</p>

TeLoAnoto ("I'll write it down for you") keeps every kind of note I need in one place, each on its own background: a sticky note, a parchment, a planner, a receipt, a leather journal and a safe. It's built natively in Kotlin and Jetpack Compose, and shares its pixel-art look with LeemosTodos, my document reader.

<p align="center">
  <img src="docs/backgrounds.png" width="800" alt="The six note backgrounds, day and night">
</p>

## Features

**Six types of note**

| Type | What it does |
|---|---|
| Free note | Plain text for anything |
| Reminder | Notifies at the time you pick, once or every day, week or month |
| Tasks | To-dos with due dates, and an optional notice before each one |
| Shopping list | Products to check off, with progress |
| Diary | One page per day with a calendar. Encrypted |
| Passwords | Site, user and password entries with a generator. Encrypted |

**Security**
- Diaries and passwords are encrypted with AES-256-GCM and only open with the phone's PIN, pattern or password.
- They lock again as soon as you leave the app, and can't be captured in screenshots or recordings.
- Copied passwords are hidden from the clipboard preview and cleared after a while.
- Encrypted backup to a file, protected with your own password, to move your notes to another phone.
- No internet permission at all.

**Everyday use**
- Snooze reminders from the notification: 10 minutes, 1 hour or tomorrow.
- Pin up to 4 notes, filter by type and search ignoring accents.
- Trash that keeps deleted notes for 30 days (protected ones stay encrypted there).
- Save text or links from other apps with Android's Share menu.
- Export to .txt, except for passwords.
- Home screen widget with the note you choose; lists can be checked off right there.

**Interface**
- 7 languages: Spanish, English, German, French, Italian, Chinese and Japanese.
- 36 pixel-art icons drawn on 16×16 grids and turned into Compose vectors.
- Light ("paper") and dark ("night") palettes, adjustable text size, 6 fonts and the option to import your own.

<p align="center">
  <img src="docs/startup.gif" width="200" alt="Launch animation">
</p>

## Under the hood

Some of the parts I enjoyed building the most:

- **The PIN is part of the encryption, not a screen in front of it.** Each protected note has a master key in the Android Keystore that the system refuses to use unless the PIN was just confirmed. That key wraps a second one that encrypts the content and stays in memory only while the note is open, so autosave doesn't ask for the PIN every few seconds. The note's id is authenticated too, so contents can't be swapped inside the database.
- **Backups that open on another phone.** Keystore keys can't leave the device, so backups derive theirs from a password with PBKDF2 (600,000 iterations). Restoring adds only what's missing, all or nothing, and gives protected notes new keys on the new phone.
- **Backgrounds made of code.** The six sheets are drawn cell by cell instead of being images, so frames, rings and rivets keep their proportions at any size. Each one is painted once into a tiny bitmap and scaled up, which keeps typing smooth.
- **One alarm per note.** Repetitions, snoozes and due-date notices all resolve to whatever comes first. Monthly reminders for the 31st come back to the 31st after a short month, and the hour survives daylight saving changes.
- **Saves that can't get lost or come back.** Writes go through a queue that outlives the screens, in call order, and autosaves are updates rather than upserts, so a late one can't revive a deleted note.
- **Room database with migrations**, so new features never wipe existing notes.
- **An interactive home screen widget** with Jetpack Glance. Protected notes are never offered, since a widget can't ask for the PIN.

## Tech stack

- Kotlin 2.2, Jetpack Compose (Material 3), Navigation Compose
- Coroutines and Flow, ViewModels, manual dependency injection
- Room 2.8 (KSP)
- Android Keystore, BiometricPrompt (device credential), `javax.crypto`
- AlarmManager and notifications with actions
- Jetpack Glance 1.1 (home screen widget), Core SplashScreen
- Android Gradle Plugin 9, `minSdk` 26, `targetSdk` 36

No third-party libraries beyond AndroidX and Kotlin's own.

## Project structure

```
app/src/main/java/dev/edgardeleonortega/teloanoto/
├── data/
│   ├── local/       # Room database
│   ├── security/    # Keystore encryption, clipboard
│   ├── backup/      # Encrypted backup format
│   ├── reminders/   # Alarms and notifications
│   └── export/  settings/
├── domain/          # Note types, list formats, repetitions, password generator
├── i18n/            # In-app language switching
├── share/           # "Share" from other apps
├── widget/          # Home screen widget (Glance)
└── ui/              # Compose screens
    ├── notes/  editor/  trash/  backup/  settings/
    ├── common/      # Pixel-art backgrounds and shared components
    └── theme/  icons/  main/  navigation/
```

## Building

1. Clone the repository and open it in a recent version of Android Studio (AGP 9 needs JDK 17 or newer).
2. Let Gradle sync, then run the `app` configuration on a device or emulator with Android 8.0 or newer.

`./gradlew test` runs the unit tests: list formats, repetitions, the diary calendar, the password generator and the backgrounds.

## Permissions

- **Notifications and exact alarms:** for reminders. Both are optional.
- **Run at startup:** alarms are lost when the phone restarts, so they're set again.
- **Biometrics:** needed to show Android's PIN screen. The app never sees the PIN.
- **Hide overlays:** stops other apps from drawing over protected notes.
- **Storage:** only on Android 8 and 9, to export .txt files.

Glance also brings the ones WorkManager uses to refresh the widget. None of them is internet access.

TeLoAnoto has no ads, analytics or accounts. Uninstalling the app or removing the screen lock erases the encryption keys, so keep a backup if you use protected notes.

## Download

Coming soon to Google Play.

## Credits

- Fonts Anta, Pixelify Sans, Silkscreen, VT323 and Jacquard 12 — SIL Open Font License (see `app/src/main/assets/licenses/`)

## License

Copyright 2026 Edgar De León Ortega.
Licensed under the [Apache License 2.0](LICENSE).

## Author

**Edgar De León Ortega** — [github.com/degar098](https://github.com/degar098)
