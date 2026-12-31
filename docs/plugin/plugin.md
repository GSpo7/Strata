# Strata plugins

**English** | [简体中文](plugin_rCN.md)

Strata has two plugin mechanisms:

- **Plugin packages (`.strp`)** are installed inside Strata. They can replace text, change the interface, add launch screens and menu entries, teach Strata about new file types, ship `.stgx` grammars and run optional code in the app process.
- **File plugins (external apps)** are ordinary Android apps that handle the `dev.cluvex.strata.plugin.action.FILE` intent. They keep running as separate apps and are described in the sections below for external tools.

## Plugin packages

A plugin package is a ZIP archive with `manifest.json` at its root (or inside a single top-level folder). Other files are optional:

| File | Purpose |
| :--- | :--- |
| `manifest.json` | Identity, version, entry point and uninstall steps. Required. |
| `strings.json` | Maps Android string resource names to replacement text. |
| `ui.json` | Theme accent, launch screen, hidden entries and menu entries. |
| `actions.json` | File-extension openers and extra archive suffixes. |
| `classes.dex` or `classes.jar` | Optional code plugin entry classes. |
| `*.stgx` | Optional grammars. Any `.stgx` anywhere in the package is installed with `plugin` set to this plugin's id. |
| `signature.json` | Optional Ed25519 signature. |

Every installed plugin owns `files/plugins/<id>/`. Enabling, disabling and uninstalling a plugin removes or restores its bundled grammars automatically. Uninstalling a plugin removes every `.stgx` whose `plugin` field equals that plugin's id.

### manifest.json

```json
{
  "id": "com.example.zpaq",
  "name": "ZPAQ tools",
  "version": "1.0",
  "author": "Example",
  "description": "Adds ZPAQ support.",
  "api": 3,
  "minApp": 20000,
  "entry": "com.example.zpaq.ZpaqPlugin",
  "preUninstall": [
    { "type": "delete", "path": "cache/zpaq/index" },
    { "type": "broadcast", "action": "com.example.zpaq.action.CLEANUP", "package": "com.example.zpaq" }
  ]
}
```

`id` must match `[A-Za-z0-9][A-Za-z0-9._-]{0,63}`. `name` is limited to 80 characters, `version` to 32. `api` is currently `1` to `3`. `minApp` is required and must be a Strata version code of at least `20000` (v2.0.0); packages without it, packages that declare an older floor, and packages that need a newer app are rejected. `entry` is an optional fully qualified class name that implements `dev.cluvex.strata.plugin.api.StrataPlugin`. Unknown fields are ignored so the format can grow.

### Signatures

Signing is optional. An unsigned package is shown as **Third-party (unsigned)**. A package signed with the public key embedded in Strata is shown as **Official**. Any other valid signature is shown as **Third-party (signed)** and its key fingerprint is displayed.

Signature verification uses only public keys; the app contains no secret that could be used to reconstruct a signature or sign a package. Strata verifies `signature.json`:

```json
{
  "algorithm": "Ed25519",
  "publicKey": "<base64 of 32 raw bytes>",
  "signature": "<base64 of 64 raw bytes>"
}
```

The signed payload is built from every file in the package root except `signature.json`, sorted by relative path using `/` separators. Each line is `<sha256 hex>  <relative path>\n` and the whole UTF-8 text is signed. Replacing a plugin id with a package signed by a different key is rejected until the installed plugin is uninstalled first.

An example signer using OpenSSL:

```sh
openssl genpkey -algorithm ED25519 -out plugin-key.pem
openssl pkey -in plugin-key.pem -pubout -out plugin-key.pub
```

Use [tools/sign_plugin.py](../../tools/sign_plugin.py) to create `signature.json` for a plugin folder.

The official public key embedded in this build is `eygZaY04A7CXUW8O7acfyBoD+Isf6WT7SstUJyWYsy8=` (SHA-256 fingerprint `1ad24dab67c06d0d4c9860604523815e3f592701541c9c14a59c41ede2bd6322`). Its private key is kept outside the repository.

### Icons and previews

A plugin package may bundle an icon and preview media. The package preview sheet shows them before installation, and `.strp` files in the file list/grid use the bundled icon (falling back to the default plugin icon when absent).

- Optional `manifest.json` fields: `icon` (package-relative image path; PNG/WebP/JPG/GIF), `previewImages` (up to 20 package-relative image paths), `previewVideos` (up to 5 package-relative video paths). Paths must be relative and must not contain `..`.
- When omitted they are detected automatically: a root `icon.png`/`icon.webp`/`icon.jpg`/`icon.jpeg` (or `icon.gif`/`icon.bmp`); images and videos under `preview/` or files whose names start with `preview` (images: png/jpg/jpeg/webp/gif/bmp; videos: mp4/webm/mkv/mov/m4v/3gp).
- Preview media is copied to the app cache for playback in the package preview; a manifest `icon` takes precedence over auto-detection.

### strings.json

```json
{
  "explorer_internal_storage": "My storage",
  "string/plugin_title": "Extensions"
}
```

Keys are Android string resource names, with or without the `string/` prefix. Values are limited to 20,000 characters and keep format arguments such as `%1$s`. If formatting fails, Strata falls back to the unformatted replacement instead of crashing. The resource context is wrapped at activity startup, so installing a plugin with text overrides restarts the current activity once.

### ui.json

```json
{
  "accent": "#FF2D6A4F",
  "wallpaperColors": false,
  "splash": {
    "title": "ZPAQ tools",
    "subtitle": "loading…",
    "color": "#FF102A1E",
    "image": "logo.png",
    "background": "splash.png",
    "sound": "start.mp3",
    "durationMs": 1800
  },
  "hideDrawer": ["PLUGINS", "GRAMMAR"],
  "hideSettings": ["ABOUT"],
  "shortcuts": [
    { "title": "ZPAQ help", "url": "https://example.com/zpaq", "icon": "link" },
    { "title": "ZPAQ manager", "screen": "manager", "icon": "folder" }
  ]
}
```

`accent` replaces the theme seed and turns wallpaper colour extraction off unless `wallpaperColors` is `true`. Splash files are resolved inside the plugin directory; `durationMs` is clamped to 600–5000 ms. `image` is shown as a logo, `background` fills the screen, and `sound` plays while the splash is visible.

`hideDrawer` takes drawer component names (`LANGUAGES`, `RUN_COMMAND`, `APPS`, `COLOR_PICKER`, `SIGNING_KEYS`, `PLUGINS`, `GRAMMAR`, `DRAWER_BOX`). `hideSettings` takes settings page names (`LANGUAGE`, `APPEARANCE`, `FILE_LIST`, `TOOLBAR`, `DRAWER_BOX`, `BEHAVIOR`, `START_LOCATION`, `OPERATIONS`, `EDITOR`, `READER`, `APPS`, `ACCESS`, `OPENING`, `SECURITY`, `BACKUP`, `UPDATE`, `UPDATE_HISTORY`, `ABOUT`, `SUPPORT`, `API`). Hidden entries remain in the code but are no longer shown, which customises the shell without deleting features.

`shortcuts` add entries to the drawer under **Plugin menu**. A shortcut can open a URL (`url`), send an Android intent (`action`, `package`, `component`, `uri`, `mime`), or open a screen registered by the plugin's code (`screen`). `icon` accepts `link`, `web`, `url`, `terminal`, `folder` or any other name falls back to the extension icon.

### actions.json

```json
{
  "open": {
    "zpaq": { "type": "builtin", "opener": "ARCHIVE_VIEWER" },
    "zpaq2": {
      "type": "intent",
      "action": "android.intent.action.VIEW",
      "package": "com.example.zpaq",
      "mime": "application/x-zpaq"
    },
    "docx": { "type": "screen", "screen": "office" }
  },
  "archives": [".pptx", ".docx", ".xlsx", ".epub"]
}
```

Extension keys are lowercase without the dot; `*` is a fallback. `builtin` accepts the openers Strata already has (`ARCHIVE_VIEWER`, `TEXT_EDITOR`, `HEX_EDITOR`, `PDF_READER`, `IMAGE_VIEWER`, `MARKDOWN_VIEWER`, `HTML_VIEWER`, …). `intent` receives a `content://` URI with read permission. `screen` opens a screen registered by the same plugin's code and passes the file path, name, mime type, extension and URI in the argument bundle. An unmatched or failed handler falls back to Strata's normal open logic. A user's explicit default app for an extension is applied before plugin handlers.

`archives` teaches the file list and archive browser that those suffixes are ZIP-based containers: they get the archive icon, view/extract actions and the archive browser. Common office documents (`.pptx`, `.docx`, `.xlsx`) are ZIP containers, so listing them here is enough to preview their contents without a separate office engine. An `open` handler can still route a suffix elsewhere.

### Grammars and ownership

`.stgx` files may include an optional `"plugin": "<plugin-id>"` field. When a plugin is uninstalled, Strata removes grammars it installed and any grammar whose `plugin` field names that plugin. See the [stgx documentation](../stgx/stgx.md).

### preUninstall

`preUninstall` declares operations that run before the plugin directory is removed:

| Type | Fields | Effect |
| :--- | :--- | :--- |
| `delete` | `path` | Deletes a relative path inside Strata's app files directory. Paths that escape it are ignored. |
| `broadcast` | `action`, `package`, `component`, `extras` | Sends a broadcast so a companion app or the plugin itself can clean up. |
| `start` | `action`, `package`, `component`, `uri`, `mime`, `extras` | Starts an activity that performs cleanup. |

Failures are collected and shown after the plugin is removed. A plugin with code can also override `onUninstall(host)` in `StrataPlugin`, which is called before any declared operations.

### Code plugins

A package may include `classes.dex` (or a ready `classes.jar`) and set `entry` in `manifest.json`. Strata loads it with a class loader that sees the app's `dev.cluvex.strata.plugin.api` classes. Build the API jar with:

```sh
./gradlew :app:pluginApiJar
```

The jar is written to `app/build/plugin-api/strata-plugin-api.jar`. A plugin implements `StrataPlugin`:

```kotlin
package com.example.zpaq

import android.os.Bundle
import android.view.View
import android.widget.TextView
import dev.cluvex.strata.plugin.api.PluginHost
import dev.cluvex.strata.plugin.api.PluginScreen
import dev.cluvex.strata.plugin.api.StrataPlugin

class ZpaqPlugin : StrataPlugin {
    override fun onLoad(host: PluginHost) {
        host.registerFileOpener(listOf("zpaq"), priority = 10) { h, file ->
            h.openScreen("viewer", Bundle().apply { putString("path", file.path) })
        }
        host.registerScreen(object : PluginScreen {
            override val id = "viewer"
            override val title = "ZPAQ viewer"
            override fun createView(context: android.content.Context, args: Bundle?): View =
                TextView(context).apply { text = args?.getString("path").orEmpty() }
        })
        host.registerMenuEntry(dev.cluvex.strata.plugin.api.PluginMenuEntry("ZPAQ", "viewer"))
        host.overrideText("plugin_title", "Extensions")
    }

    override fun onUninstall(host: PluginHost) {
        // Optional last-minute cleanup before the plugin folder is deleted.
    }
}
```

`PluginHost` exposes:

- `registerFileOpener(extensions, priority, opener)` for custom file handling. Higher priority runs first; an opener returns `true` to stop fallback.
- `registerScreen(screen)` and `openScreen(id, args)` for custom Android View screens hosted inside Strata.
- `registerMenuEntry(entry)` for drawer menu entries that open a registered screen.
- `overrideText(name, value)`, `setAccent(color)` and `setWallpaperColors(enabled)` for runtime UI overrides.
- `showMessage(text)`, `dataDir()`, `pluginDir()` and `context` for tools and storage in `files/plugin-data/<id>/`; `pluginDir()` gives access to files bundled in the package.

Code plugins run in Strata's process with the app's permissions. Only install packages you trust. A broken plugin code entry is logged and its declarative overrides still work.

## Limits

- Archive size: 64 MB; extracted size: 256 MB; archive entries: 2000; manifest: 256 KB; config files: 2 MB.
- Paths containing `..` or absolute entries are rejected.
- String overrides are capped at 20,000 characters each.
- A package signed by a different key cannot replace an installed plugin with the same id.

## File plugins (external apps)

External file plugins are separate Android apps with an activity for the action `dev.cluvex.strata.plugin.action.FILE`. Strata does not load their code; the app receives a read-only copy of the file through a content URI and can return text, a file or a message. This protocol remains available for tools that need to live outside Strata.
