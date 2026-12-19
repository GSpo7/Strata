# Strata 1.0.0 — Community Fork

Strata is a free, open-source Android file manager for power users: multi-pane browsing, archives, APK and DEX tools, a code editor, network storage and an encrypted vault. No ads, no accounts, no tracking.

This community fork is based on upstream Strata 1.0.0 and adds the features below.

## Highlights

- **Plugins (`.strp`)** — installable plugin packages can replace UI text, change the theme accent and launch splash, hide drawer or settings entries, add drawer shortcuts, register file openers and extra archive suffixes, bundle `.stgx` grammars and include optional in-app code. Packages carry optional Ed25519 signatures (official, third-party signed or unsigned), declared pre-uninstall steps and code hooks clean up on removal, and `.strp` files show a plugin icon with an action menu to install/preview, open as an archive, open as text or choose an app.
- **App controls** — browse installed apps with filters and sorting, then force-stop, disable/enable, hide/unhide or suspend/unsuspend them. Works through Root, Shizuku, Dhizuku or a privileged system install; the backend is remembered per app.
- **Choose how APKs install** — use the system installer, Root, Shizuku, Dhizuku or a third-party installer. Enable several methods, order them by priority and fall back automatically. Split APKs are supported; APK details show minimum and target Android versions, and signing can use v3.
- **Restricted folders** — open `Android/data` and `Android/obb`, including Strata's own folders. Files can be opened, searched, shared, exported and installed by staging through the cache when direct access is unavailable.
- **Advanced search** — match names by Contains, Exact, Plain text, Glob or Regex, with content, type, size, date and hidden-file filters. Restricted folders are searchable too.
- **File-list export** — export folders, files and archives together with absolute or relative paths, recursive or one-level scans, encoding/BOM choice, optional archive contents and joined volume sets.
- **Safer file operations** — resolve rename conflicts by swapping names, deleting the target, or renaming the target to `.bak`; tap a `.bak` file to restore it; optionally keep a timestamped backup before saving text files.
- **Checksums and properties** — verify CRC32, MD5, SHA-1 and SHA-256 against a pasted value. Edit owner/group with searchable pickers, apply changes recursively and set modification time.
- **Archive volumes** — recognize `.zip.001` and `.7z.001` sets, create split archives by size or part count, stop treating ordinary `.001` files as archives, and keep split ZIPs read-only.
- **DSHZ archives** — create and open `.dshz` and `.tar.dshz` archives with split volumes, optional encryption (Argon2id + XChaCha20-Poly1305, file names encrypted by default), Reed–Solomon recovery records and recovery volumes, and one-tap repair; other formats show only the options they actually support.
- **More archive support** — create single-file `.xz` archives, browse `.tbz2/.txz/.tzst/.tlz4`, fix `.tar.xz` extraction, upgrade zstd, choose format and compression level from one sliding row, and use larger transfer buffers.
- **Sharing** — share local, Root and Shizuku paths over HTTP or FTP, including restricted folders when access allows. Browser mode shows a QR code and a 6-digit pairing code, can receive uploads, supports HTTP Range/ETag and can be password protected; the displayed address follows the primary Wi-Fi or hotspot IPv4 address.
- **Command runner** — run Termux commands with a working directory that follows the pane mode, save favorites (name, command, auto-run), cancel runs, and hand interactive commands to Termux.
- **MT code highlighting** — bundled MT Manager `.mtsx` grammars drive the editor, with bold, italic, underline and strikethrough, per-extension icon colors and icons, `include()` regex composition and embedded JS/CSS/PHP highlighting in HTML, MHTML and PHP.
- **Editor** — a clickable statistics bar sits under the top bar; draggable scroll progress bars appear on scrollable axes; more encodings are supported (UTF-32, Big5-HKSCS, EUC-TW, IBM866, KOI8 and the full ISO-8859 range with BOM detection); ASCII batch scripts stay ASCII without a BOM while legacy Chinese batch files keep GB18030.
- **Markdown and HTML preview** — text size and pinch zoom, outlines that highlight the current section, outline jumps, source line mapping, scroll restore, safe handling of external links, remote images and oversized files, and `.html/.htm` previews that load relative scripts, styles and images even in restricted folders with root or Shizuku access.
- **Database editor** — `.db`, `.sqlite`, `.sqlite3` and `.db3` files open in an Expressive Material 3 editor with table browsing, SQL execution, row editing and deletion.
- **Custom syntax (STGX)** — import, export and delete TextMate grammars; manage built-in and external syntaxes; get icons and colors per extension; a grammar can belong to a plugin and is removed with it.
- **Panes and list display** — single, dual and triple pane layouts (a saved three-pane layout renders on the first frame); the middle pane uses a slide control for copy/move while left and right panes target the middle; raised pane layers; single-line, wrapped or scrolling file names; a loading overlay with the path, spinner and linear bar appears after a 0.5-second delay, while bookmark and archive loads are immediate.
- **Music artwork** — audio files show embedded cover art in list and grid views, including files accessed through root, Shizuku or Dhizuku.
- **Bookmarks and backups** — a folder-plus button adds a system document-tree bookmark and restored tree bookmarks show a re-authorization hint; bookmarks and command-runner favorites can be included in or left out of backups independently.
- **Start folders and drawer storage** — set separate start folders for panes; stow rarely used drawer entries in a storage box, reorder them and restore them.
- **App picker integration** — other apps can pick Strata in their document chooser and receive content URIs from the built-in file picker.
- **In-app updates** — check GitHub Releases automatically at start and from Settings, compare versions, pick the APK for your ABI, download with progress (four parallel HTTP Range connections for files of 4 MiB or more, 10-minute timeout) and launch the installer. Update checks and downloads each have a mirror switch with the default mirror, user mirrors and an add-mirror action.
- **Password memory** — optionally remember archive passwords per archive instead of reusing one password across different archives.
- **Language, design and support** — full Japanese translation alongside English, Simplified Chinese, Russian and Persian; Material 3 Expressive UI with wallpaper colors, palette styles, light/dark themes and pure black; the support page shows fork wallet QR codes that can be saved to the gallery and lists the original author's wallets separately.
- **Fixes and polish** — Markdown rendering on Android 7/8, resource escaping compatible with the ARM64 build tools, plugin sheet staying expanded after preview, the last split volume opening the archive preview, Dhizuku access reporting on/denied like root, symlink parent menu, extracting into a root-only target pane, broadcast refresh affecting only matching panes, APK decompilation/dex→jar batching classes and limiting threads to avoid OOM on large APKs, rebuilt jars skipping debug info, plus `.url` shortcuts, file icons for APK bundles/STGX/Python, and softer pane separators.

## Behavior changes

- Hidden files are shown by default.
- Root installation is now opt-in (off by default).
- Enabled install backends are tried in priority order; if none is available, Strata falls back to the system installer.

## Requirements

- Android 7.0 (API 24) or newer.
- arm64-v8a, armeabi-v7a or x86_64.
- Root, Shizuku or Dhizuku features depend on the device; Dhizuku-based app control and installation require Android 8.0+ and a working Dhizuku setup.

## Installation

1. Download the APK for your device ABI from Releases.
2. If the upstream Strata build is installed, uninstall it first: this fork is signed with a different key. Back up your data before uninstalling.
3. Install and open.

## Choosing an ABI

Pick the package that matches your device. When unsure choose `arm64-v8a` or `universal`.

| ABI | Devices | Download |
|---|---|---|
| `arm64-v8a` | most modern phones | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-arm64-v8a.apk) |
| `armeabi-v7a` | older 32-bit phones | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-armeabi-v7a.apk) |
| `x86_64` | emulators and Chromebooks | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-x86_64.apk) |
| `universal` | every ABI, larger file | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-universal.apk) |

All builds share the same signing key. Verify downloads with `SHA256SUMS.md`.

## Links

- [All releases](https://github.com/disbishxb/Strata/releases)
- [Source code](https://github.com/disbishxb/Strata)
- [Report an issue](https://github.com/disbishxb/Strata/issues)
- Based on [upstream Strata](https://github.com/CluvexStudio/Strata) · AGPL-3.0
