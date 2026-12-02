# Pocket Space (Android)

Pocket Space is a small Android companion app for setting up and opening apps in an Android-managed Work Profile.

## What it does

- Starts Android's official managed-profile provisioning flow.
- Shows launchable apps that Android exposes from the Work Profile.
- Opens apps in that profile using Android's LauncherApps API.
- Opens the Play Store installed in the Work Profile so apps can be added there.
- Keeps personal-profile app data separate from Work Profile app data.

## Important distinction

This is **not a full Android virtual machine** and does not run a second Android OS inside the app. It uses Android's built-in managed Work Profile APIs. The operating system controls how work-badged apps appear in the launcher. On some OEM builds, including some MIUI variants, managed-profile provisioning or cross-profile app listing may be limited.

Apps installed in the Work Profile are not installed into the personal profile. Android may still display a separate work-badged icon or a Work tab in the launcher. Use Android's Work Profile controls to pause or remove the profile.

## Device compatibility

- Minimum Android: 8.0 (API 26)
- Build target: Android 15 (API 35)
- The user's Android setup must allow managed Work Profiles.
- Actual provisioning must be tested on the target device; GitHub Actions can verify compilation but cannot simulate OEM profile provisioning.

## Build

From this directory:

```bash
gradle assembleDebug
```

APK output:

```
app/build/outputs/apk/debug/app-debug.apk
```

## Attribution

This is an independent implementation using public Android platform APIs. It does not bundle Renjana's Pine instrumentation, device-fingerprint spoofing, signature spoofing, anti-detection hooks, or Play Integrity/SafetyNet bypass code.
