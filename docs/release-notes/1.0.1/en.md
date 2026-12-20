# Strata 1.0.1

Strata is a free, open-source Android file manager for power users: multi-pane browsing, archives, APK and DEX tools, a code editor, network storage and an encrypted vault. No ads, no accounts, no tracking.

This release fixes syntax highlighting in the editor and speeds up update downloads.

## Fixes and improvements

- **HTML and MT syntax highlighting** — opening an HTML file with an embedded `<script>` block no longer drops highlighting for the whole document. Java-only character properties in the bundled JavaScript grammar are converted to Oniguruma-compatible forms, match rules that could succeed on zero characters are skipped so the tokenizer cannot stall, and unsupported variable-length lookbehinds in the bundled Lyrics, MT-Syntax, Python, Rust and TOML grammars are rewritten for the editor's regex engine. JavaScript property access and module alias rules highlight correctly again.
- **Update downloads** — files of 4 MiB or more now download with 32 parallel HTTP Range connections and aggregate progress; if the server rejects ranges, the downloader still falls back to a single stream.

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
