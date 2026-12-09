# AW Notes

A native offline Android notes app. Create, edit, search, pin, color, share and delete notes. Light/dark mode. Notes are saved locally, without network permission or an account. App data is not encrypted by the app and is removed when storage is cleared or the app is uninstalled.

## APK
Open Actions → Build Android APK. Download the AW-Notes-APK artifact from a successful run and extract AW-Notes.apk. Android 6.0 or later. Debug-signed for testing, not a Play Store release.

## Local build
JDK 17, Gradle 8.9, Android SDK 35. Run `gradle :app:assembleDebug :app:lintDebug`.

## Version 2.0
Custom categories, category search/filter, interactive checklists, PDF export, JSON backup and merge restore. Existing data schema and storage name remain compatible. APKs from different debug signing keys cannot update each other; never uninstall the working version before separately saving important notes. V1 can share individual notes as text. Backups are not encrypted.

## Version 3.0
Adds optional app PIN (launch/manual lock), biometric unlock on supported Android 9+ devices with an enrolled biometric, photo attachment, audio import and recording (up to 60 seconds), approximate reminder notifications, and a gradient interface. Set the PIN from Menu. Add text before attaching media or setting a reminder. One photo and one audio attachment per note, up to 2 MB each; total encoded media limit 20 MB. Backups include attachments and may be saved to any document provider chosen by the user; there is no automatic cloud sync. The PIN is salted and hashed, but notes and backups are not encrypted by this app. Reminders depend on notification permission and Android power management. Debug APK signing may differ between builds; keep your old app and export notes before updating. The last verified V2 code is preserved on the stable-v2 branch.
