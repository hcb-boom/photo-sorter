# SwipeVault — 100% Offline Android Photo & Video Sorter

**SwipeVault** is a native Kotlin + Jetpack Compose Android app (Android 10+ / API 29+) for rapidly sorting, cleaning, and organizing your phone's photos and videos completely offline.

> **100% Offline Guarantee:** `AndroidManifest.xml` deliberately omits `android.permission.INTERNET`. All media scanning, perceptual duplicate hashing, blur detection, and storage analytics run strictly on-device.

## Features
- **4-Way Swipe Deck (Remappable in Settings):**
  - **Swipe Left:** Queue for Delete
  - **Swipe Right:** Keep (marked reviewed so you never re-sort it)
  - **Swipe Up:** Quick-Move to Album (or create a new album folder)
  - **Swipe Down:** Skip for Later
  - **Multi-step Undo** to reverse recent swipes
- **Staging Bin & Batch Permanent Delete:**
  - Queued items appear in the **To Delete** review grid with total MB/GB to be freed.
  - Tap any item to rescue it, or tap **Delete Permanently** to wipe the batch and reclaim storage immediately.
- **Photos + Videos:** Videos auto-play muted inside the swipe card with tap-to-unmute, play/pause, progress bar, and file size overlay.
- **Hub Tabs:** Browse by **Months** (with completion progress), **Albums/Folders**, and **Smart Decks** (Largest Files, Large Videos, Old Screenshots, Blurry & Dark Shots, On This Day, Random Shuffle, Skipped).
- **Offline Duplicate & Burst Detector:** Finds exact duplicates (SHA-256) and near-identical/burst shots (64-bit dHash), highlights the sharpest shot, and lets you queue the rest in one tap.
- **Pinch-to-Zoom, EXIF Inspector & Compare Mode:** Zoom into photos, inspect EXIF camera/GPS/file metadata, and compare consecutive shots side-by-side.
- **Customizable Visuals & Backgrounds:** OLED Black, Dark, Light, or System theme; custom accent colors; card corner radius; and customizable backgrounds (OLED Black, Ambient Photo Blur, Midnight/Aurora/Dusk Gradients, Charcoal Slate, or Custom Gallery Wallpaper).
- **Optional All Files Access:** Works out of the box with standard Android media permissions; toggle **Prefer All Files Access** in Settings for zero-popup batch deletes and instant filesystem album moves.

## Building the APK

### Option 1: GitHub Actions (No Local Android SDK Needed)
1. Push this repository to GitHub.
2. Open the **Actions** tab and run **Build SwipeVault APK** (or push to `main`).
3. Download `SwipeVault-debug-apk` or `SwipeVault-release-apk` from the workflow artifacts and install the `.apk` on your Android phone.

### Option 2: Android Studio (Local)
1. Open this folder (`Photos sorter`) in **Android Studio** (Ladybug or newer, JDK 17).
2. Let Gradle sync dependencies.
3. Click **Build > Build Bundle(s) / APK(s) > Build APK(s)** (or Run directly on your connected Android device).
