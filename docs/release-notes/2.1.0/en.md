# Strata 2.1.0

Strata is a free, open-source Android file manager for power users: multi-pane browsing, archives, APK and DEX tools, a code editor, network storage and an encrypted vault. No ads, no accounts, no tracking.

This release adds system-share receiving and share-sheet shortcuts, raw APK icon extraction, a contributor wall on the About page, and smoother file list scrolling.

## New features

- **Receive system shares** — a new "Locate file" entry opens Strata from another app's share sheet (for example QQ) and jumps straight to the shared file's folder; `SEND` / `SEND_MULTIPLE` `EXTRA_STREAM` payloads are received, and `content://` URIs such as QQ's FileProvider paths are resolved.
- **Share-sheet shortcuts** — the image viewer, video player, music player, text editor, Markdown preview and PDF reader each register as an open-with target, forming a dropdown next to "Locate file" in the system resolver (inspired by MT Manager).
- **Contributors on the About page** — a honeycomb contributor wall at the bottom of Settings → About; drag, pinch-zoom, tap an avatar for details and open the GitHub profile. Avatars and the roster ship in the app with no network access. Ported from Duck-Detector.
- **Raw APK icons** — extracting an APK icon now reads the original bitmap inside the package instead of letting the system render it, so there are no rounded corners or masks.

## Improvements

- **Scroll smoothness** — file list and grid items no longer animate their placement, so fast scrolling stays smooth; drag, flash and reveal behaviour is unchanged.

## Fixes

- Sharing a file from QQ to Strata now jumps to the file's folder instead of doing nothing.
- APK, image and video icons/previews inside restricted folders such as `/sdcard/Android/data` now load and open or share correctly; restricted directory listings through root/Shizuku now use a single `stat` call, so large folders like `/data/data` load much faster.

## Thanks

- The contributor wall's design and implementation are based on the Duck-Detector project. Many thanks.

## Requirements

- Android 7.0 (API 24) or newer.
- arm64-v8a, armeabi-v7a or x86_64.
