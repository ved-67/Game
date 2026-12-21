# Things — Android diary

A private, offline-first Android diary with a dark interface, PIN gate and AES-GCM encrypted entry titles and bodies.

## Build APK
This project is built by the GitHub Actions workflow at `.github/workflows/build-things.yml`. Open the repository Actions tab, run **Build Things APK**, then download the `Things-debug-apk` artifact from the completed run.

## Device
Android 8.0 (API 26) or newer. No internet permission is requested.

## Data and security
Diary title/body data is encrypted with an Android Keystore AES-GCM key and stored in SQLite. The PIN is a local app gate hashed with PBKDF2. There is no PIN recovery or backup/export yet. Uninstalling or clearing app data removes the diary and its key. This is a debug APK build, not a Play Store release.
