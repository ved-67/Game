# Things — futuristic private daily diary

Offline Android diary with a dark futuristic interface, animated transitions, a large on-screen PIN keypad, and encrypted local storage.

## Features
- Date-based journal entries, edit/delete, and search.
- PIN gate with a large touch keypad.
- AES-GCM encryption for diary title/body on the device.
- Password-encrypted `.things` backup export/import.
- Import restores entries and the existing Things PIN on a new phone.
- No internet permission.

## Move to a new phone
1. On the old phone, open Things → Settings → Export encrypted backup.
2. Choose a backup password of at least 8 characters and save the `.things` file.
3. Install Things on the new phone.
4. On the first PIN screen, tap **Import an existing backup**.
5. Select the backup file, enter its backup password, then confirm restore.
6. Your diary entries and old Things PIN will be restored.

The backup password is separate from your Things PIN. Keep it safe: there is no password recovery. Import replaces entries currently on the destination phone.

## Build APK
Open GitHub Actions → **Build Things APK** → **Run workflow**. Download the `Things-debug-apk` artifact from the completed run.

## Requirements
- Android 8.0 (API 26) or newer.
- JDK 17, Gradle 8.9, Android Gradle Plugin 8.7.3, compile SDK 35.
- Debug APK is for personal installation/testing, not a Play Store release.
- Clearing app data or uninstalling without a backup removes local data and the device Keystore key.
