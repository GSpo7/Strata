# Strata 2.2.0

Strata is a free, open-source Android file manager for power users: multi-pane browsing, archives, APK and DEX tools, a code editor, network storage and an encrypted vault. No ads, no accounts, no tracking.

## New features

- FFmpeg tools for media long-press menus and the selection toolbar: conversion, compression, trimming, audio extraction, mute, GIF, frame extraction, speed, rotate/flip, volume, concatenation, media info and custom arguments; hidden by default and configurable from the toolbar settings.
- CHM reader with a table of contents, a dedicated CHM icon, and page/title encoding detection (UTF-8, GBK and other charsets); CHM files also appear in the long-press "View content"/"Extract" actions and can be browsed in the archive viewer.
- Plugin packages can bundle an icon, preview images and preview videos; `.strp` files show the bundled icon in file lists.
- File API authorization appears as an overlay card above other apps and returns to the calling app; API app permissions gain a name/package search box, plus a vendor-only "background pop-up" permission entry on ROMs that need it.
- GSHZ (`.gshz`) compression, browsing and extraction; synced DSHZ library updates and removed the retired `.tar.dshz` support.
- The contributor roster and avatars are refreshed automatically by the push-triggered build workflow.
- APK icon extraction adds WEBP and ZIP options.
- SO editor gains a dynamic linking page and global search, parsing DT_NEEDED, SONAME, RPATH/RUNPATH and related entries.

## Improvements

- File list and archive loading overlays use the Material 3 shape-morph loader with a fading scrim.
- Video playback shows an ongoing notification; music and video playback request notification permission.
- Update history shows only real change sections per release (new features, improvements, fixes, behavior changes), keeping v1.0.0's Highlights; the update history entry icon was replaced.
- Cancelling an unfinished task shows a "cancelling" state; moves can also be cancelled.
- In three-pane mode, extracting to the other pane from the archive previewer targets the middle pane.
- Archive viewer compression/extraction tasks support hiding to background, notifications, the task sidebar and cancellation.

## Fixes

- The authorization dialog now appears above other apps and returns to the calling app.
- Fixed edge cases in plugin preview and media preview.

## Requirements

- Android 7.0 (API 24) or newer.
- arm64-v8a, armeabi-v7a or x86_64; the FFmpeg tools support arm64-v8a and x86_64 only.
