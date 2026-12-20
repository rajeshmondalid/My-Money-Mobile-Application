# My Money Android App Setup Guide

This project is a premium Android wrapper for the My Money web application.

## Prerequisites
1. Android Studio Jellyfish or newer.

## Server Setup
The app is configured to load `https://money.hyprdevs.com`. If you need to change this, update the `startUrl` in `MainActivity.kt`.

## Biometric Authentication
The app uses the `androidx.biometric` library. It will automatically prompt for fingerprint, face, or device PIN/pattern based on what is available on the user's device.

## WebView Features
- **Pull-to-Refresh**: Swipe down to reload the page.
- **File Uploads**: Supports selecting multiple files from the gallery/files.
- **Downloads**: Handles PDF and other file downloads by opening them in the system browser/viewer.
- **Security**: Prevent screenshots is enabled via `FLAG_SECURE`.

## Customization
- **Logo**: Replace `app/src/main/res/mipmap-*/ic_launcher.png` with your official My Money logo.
- **Colors**: Modify `app/src/main/java/com/hyprdevs/mymoney/ui/theme/Color.kt` to change branding colors.

## Permissions
The app requests the following permissions:
- Internet & Network State
- Camera (for uploads)
- Microphone (for audio recording/voice features)
- Biometric
- Post Notifications (Android 13+)
- Storage (for legacy download support)

## Building for Production
1. Update `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Generate a signed APK/Bundle using Android Studio (Build > Generate Signed Bundle / APK).
