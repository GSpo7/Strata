# Strata 2.0.0

Strata is a free, open-source Android file manager for power users: multi-pane browsing, archives, APK and DEX tools, a code editor, network storage and an encrypted vault. No ads, no accounts, no tracking.

This release adds the file API, an SO editor, Base64 tools, resumable update downloads and many interface and reliability improvements.

## New features

- **File API** — Settings → File API adds a master switch, system permission checks/jumps (all-files access, display over other apps, background usage, app list access) and per-app policies (ask every time / silently allow / always deny). Apps call `content://<application id>.api` with `ContentResolver.call`, `content call` from ADB/Termux/DSH Go or any compatible client; the default policy shows a request dialog.
- **SO editor** — a read-only ELF browser with overview, sections, symbols, imports, exports and strings. Its interface is only modeled after the MT Manager SO editor (UI imitation only).
- **Base64 tools** — long-press a file to convert it to Base64 with copy and save-as-`.base64` buttons; opening a `.base64` file offers conversion back to the original file. Multi-select conversions use a scrollable dialog and ignore folders.
- **Update downloads** — pause and resume with HTTP Range continuation, cancel removes the downloaded data, old files are removed before a new download, and update installation honours the third-party installer setting (otherwise the system package installer).
- **Drag and drop settings** — choose ask/copy/move when dropping files (default move), adjust the folder-hover confirmation delay, turn long-press dragging off, or restrict dragging to selected items. (contributed by @GSpo7 in #1)
- **Bookmarks** — the add button is now a Select menu with File (ACTION_OPEN_DOCUMENT) and Folder (ACTION_OPEN_DOCUMENT_TREE) choices; SAF tree bookmarks are no longer shown as cloud storage.
- **Update history** — a separate page in Settings; **Feedback** opens a new GitHub issue.
- **Database editor** — rebuilt with filters, paging, schema view, row insertion and an MT-style layout, still supporting restricted folders.
- **Text editor** — scroll bars only react on their thumbs, so editing the last line no longer hits the progress bar.
- **/storage navigation** — virtual `/storage` and `/storage/emulated` listings keep every ancestor reachable without root or Shizuku.
- **Tasks** — copy/move progress is indeterminate, running tasks show a notification with a cancel action, and pressing back twice (or the button) cancels the task.
- **Web file manager** — English, Simplified Chinese, Russian, Persian and Japanese UI with a language picker.
- **Plugins** — `minApp` is required, must be at least 20000 (v2.0.0), and must not exceed the installed version.
- **Donations** — the 9008 appreciation label was changed.
- **Fixes** — deleting files no longer crashes when a file row still references a removed media or APK file; README files now note single-person maintenance and invite collaboration.

## Requirements

- Android 7.0 (API 24) or newer.
- arm64-v8a, armeabi-v7a or x86_64.
