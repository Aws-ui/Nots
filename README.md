# AW Notes

A native offline Android notes app. Create, edit, search, pin, color, share and delete notes. Light/dark mode. Notes are saved locally, without network permission or an account. App data is not encrypted by the app and is removed when storage is cleared or the app is uninstalled.

## APK
Open Actions → Build Android APK. Download the AW-Notes-APK artifact from a successful run and extract AW-Notes.apk. Android 6.0 or later. Debug-signed for testing, not a Play Store release.

## Local build
JDK 17, Gradle 8.9, Android SDK 35. Run `gradle :app:assembleDebug :app:lintDebug`.

## Version 2.0
Custom categories, category search/filter, interactive checklists, PDF export, JSON backup and merge restore. Existing data schema and storage name remain compatible. APKs from different debug signing keys cannot update each other; never uninstall the working version before separately saving important notes. V1 can share individual notes as text. Backups are not encrypted.
