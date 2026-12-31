# Strata 插件

[English](plugin.md) | **简体中文**

Strata 有两种插件机制：

- **插件包（`.strp`）** 安装在 Strata 内部。它们可以替换文字、修改界面、添加开屏与菜单项、让 Strata 认识新的文件类型、附带 `.stgx` 语法，并可在应用进程内运行可选代码。
- **文件插件（外部应用）** 是处理 `dev.cluvex.strata.plugin.action.FILE` Intent 的普通 Android 应用。它们继续作为独立应用运行，下文末尾的外部工具部分有说明。

## 插件包

插件包是一个 ZIP 压缩包，根目录（或唯一的顶层目录）内有 `manifest.json`。其他文件都是可选的：

| 文件 | 用途 |
| :--- | :--- |
| `manifest.json` | 标识、版本、代码入口和卸载步骤。必填。 |
| `strings.json` | 把 Android 字符串资源名映射为替换文字。 |
| `ui.json` | 主题色、开屏界面、隐藏项和菜单项。 |
| `actions.json` | 文件扩展名打开器和额外的归档后缀。 |
| `classes.dex` 或 `classes.jar` | 可选的代码插件入口类。 |
| `*.stgx` | 可选语法。包内任意位置的 `.stgx` 都会以 `plugin` 字段等于本插件 id 的形式安装。 |
| `signature.json` | 可选的 Ed25519 签名。 |

每个已安装插件独占 `files/plugins/<id>/`。启用、停用和卸载插件会自动删除或恢复它自带的语法。卸载插件会删除所有 `plugin` 字段等于该插件 id 的 `.stgx`。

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

`id` 必须匹配 `[A-Za-z0-9][A-Za-z0-9._-]{0,63}`。`name` 最长 80 个字符，`version` 最长 32 个字符。`api` 目前支持 `1` 到 `3`。`minApp` 为必填的最低 Strata 版本号（versionCode），且不得低于 `20000`（v2.0.0）；未声明、声明低于 v2.0.0 或需要更新版本的插件包都会被拒绝。`entry` 是可选的完整类名，对应实现 `dev.cluvex.strata.plugin.api.StrataPlugin` 的类。未知字段会被忽略，以便格式继续演进。

### 签名

签名是可选项。未签名插件包显示为 **第三方（未签名）**；用 Strata 内置公钥签名的插件包显示为 **官方**；其他有效签名显示为 **第三方（已签名）** 并展示公钥指纹。

签名校验只使用公钥；应用内不保存任何可以反推签名或给插件包签名的秘密。Strata 校验 `signature.json`：

```json
{
  "algorithm": "Ed25519",
  "publicKey": "<32 字节原始公钥的 base64>",
  "signature": "<64 字节签名的 base64>"
}
```

待签内容由包根目录中除 `signature.json` 外的所有文件生成，按相对路径排序（使用 `/` 分隔）。每行的格式是 `<sha256 十六进制>  <相对路径>\n`，整段 UTF-8 文本参与签名。替换同 id 插件时，如果签名公钥不同，会要求先卸载已安装的插件。

使用 OpenSSL 生成密钥的示例：

```sh
openssl genpkey -algorithm ED25519 -out plugin-key.pem
openssl pkey -in plugin-key.pem -pubout -out plugin-key.pub
```

可以用 [tools/sign_plugin.py](../../tools/sign_plugin.py) 为插件目录生成 `signature.json`。

当前构建内置的官方公钥为 `eygZaY04A7CXUW8O7acfyBoD+Isf6WT7SstUJyWYsy8=`（SHA-256 指纹 `1ad24dab67c06d0d4c9860604523815e3f592701541c9c14a59c41ede2bd6322`）。对应私钥保存在仓库之外。

### 图标与预览

插件包可以内置图标与预览媒体，安装前在包预览弹层中展示，`.strp` 文件在文件列表/网格中显示内置图标（缺失时回退默认插件图标）。

- `manifest.json` 可选字段：`icon`（包内图片相对路径，PNG/WebP/JPG/GIF）、`previewImages`（最多 20 项的图片相对路径数组）、`previewVideos`（最多 5 项的视频相对路径数组）。路径不能是绝对路径或包含 `..`。
- 未写这些字段时自动识别：根目录的 `icon.png`/`icon.webp`/`icon.jpg`/`icon.jpeg`（或同名的 `icon.gif`/`icon.bmp`）；`preview/` 目录或文件名以 `preview` 开头的图片（png/jpg/jpeg/webp/gif/bmp）与视频（mp4/webm/mkv/mov/m4v/3gp）。
- 预览文件会复制到应用缓存以在包预览中播放；图标没有大小写限制，优先使用清单里的 `icon`。

### strings.json

```json
{
  "explorer_internal_storage": "My storage",
  "string/plugin_title": "Extensions"
}
```

键是 Android 字符串资源名，可以带或不带 `string/` 前缀。值最长 20,000 个字符，并保留 `%1$s` 等格式化参数。格式化失败时会回退到未格式化的替换文本，而不是崩溃。资源上下文在 Activity 启动时包裹，因此安装带文本覆写的插件会重建一次当前 Activity。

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

`accent` 替换主题种子色；除非 `wallpaperColors` 为 `true`，否则会关闭壁纸取色。开屏文件在插件目录内解析；`durationMs` 限制在 600–5000 毫秒。`image` 作为标志显示，`background` 铺满屏幕，`sound` 在开屏显示期间播放。

`hideDrawer` 接收抽屉组件名（`LANGUAGES`、`RUN_COMMAND`、`APPS`、`COLOR_PICKER`、`SIGNING_KEYS`、`PLUGINS`、`GRAMMAR`、`DRAWER_BOX`）。`hideSettings` 接收设置页名（`LANGUAGE`、`APPEARANCE`、`FILE_LIST`、`TOOLBAR`、`DRAWER_BOX`、`BEHAVIOR`、`START_LOCATION`、`OPERATIONS`、`EDITOR`、`READER`、`APPS`、`ACCESS`、`OPENING`、`SECURITY`、`BACKUP`、`UPDATE`、`UPDATE_HISTORY`、`ABOUT`、`SUPPORT`、`API`）。隐藏项仍在代码中，只是不再显示，因此无需删除功能即可定制外壳。

`shortcuts` 在抽屉的 **插件菜单** 下添加条目。快捷项可以打开 URL（`url`）、发送 Android Intent（`action`、`package`、`component`、`uri`、`mime`），或打开本插件代码注册的界面（`screen`）。`icon` 接受 `link`、`web`、`url`、`terminal`、`folder`，其他值会回退到扩展图标。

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

扩展名键使用小写且不带点；`*` 表示兜底。`builtin` 接受 Strata 已有的打开器（`ARCHIVE_VIEWER`、`TEXT_EDITOR`、`HEX_EDITOR`、`PDF_READER`、`IMAGE_VIEWER`、`MARKDOWN_VIEWER`、`HTML_VIEWER` 等）。`intent` 会收到带读权限的 `content://` URI。`screen` 打开同一插件代码注册的界面，并把文件路径、名称、MIME 类型、扩展名和 URI 放进参数 Bundle。未匹配或失败的处理器会回退到 Strata 正常的打开逻辑。用户为扩展名显式设置的默认应用会先于插件处理器生效。

`archives` 告诉文件列表和归档浏览器这些后缀是 ZIP 系容器：它们会获得归档图标、查看/解压动作和归档浏览器。常见办公文件（`.pptx`、`.docx`、`.xlsx`）本身就是 ZIP 容器，列在这里即可预览其内容，无需单独的办公引擎。`open` 处理器仍可把某个后缀导向别处。

### 语法与归属

`.stgx` 文件可以写可选的 `"plugin": "<plugin-id>"` 字段。卸载插件时，Strata 会删除它安装的语法，以及 `plugin` 字段指向该插件的语法。详见 [stgx 文档](../stgx/stgx_rCN.md)。

### preUninstall

`preUninstall` 声明在删除插件目录之前执行的操作：

| 类型 | 字段 | 效果 |
| :--- | :--- | :--- |
| `delete` | `path` | 删除 Strata 应用 files 目录内的一处相对路径；越界路径会被忽略。 |
| `broadcast` | `action`、`package`、`component`、`extras` | 发送广播，让配套应用或插件自己清理。 |
| `start` | `action`、`package`、`component`、`uri`、`mime`、`extras` | 启动一个用于清理的 Activity。 |

失败项会被收集并在插件删除后显示。带代码的插件还可以覆写 `StrataPlugin` 中的 `onUninstall(host)`，它会在所有声明操作之前调用。

### 代码插件

插件包可以包含 `classes.dex`（或现成的 `classes.jar`），并在 `manifest.json` 中设置 `entry`。Strata 用能看到应用 `dev.cluvex.strata.plugin.api` 类的类加载器加载它。用下面的命令构建 API jar：

```sh
./gradlew :app:pluginApiJar
```

jar 输出到 `app/build/plugin-api/strata-plugin-api.jar`。插件实现 `StrataPlugin`：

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

`PluginHost` 提供：

- `registerFileOpener(extensions, priority, opener)` 自定义文件处理。优先级高的先运行；处理器返回 `true` 表示已处理，停止回退。
- `registerScreen(screen)` 与 `openScreen(id, args)` 在 Strata 内承载自定义 Android View 界面。
- `registerMenuEntry(entry)` 添加打开已注册界面的抽屉菜单项。
- `overrideText(name, value)`、`setAccent(color)`、`setWallpaperColors(enabled)` 用于运行时界面覆写。
- `showMessage(text)`、`dataDir()`、`pluginDir()` 与 `context`；插件数据存放在 `files/plugin-data/<id>/`，`pluginDir()` 可访问插件包内附带的文件。

代码插件在 Strata 进程内以应用权限运行，请只安装可信来源的插件。代码入口加载失败会记录日志，声明式覆写仍然生效。

## 限制

- 插件包最大 64 MB；解压后最大 256 MB；条目最多 2000 个；清单最大 256 KB；配置文件最大 2 MB。
- 含 `..` 或绝对路径的条目会被拒绝。
- 每条文本覆写最长 20,000 个字符。
- 使用不同签名公钥的插件包不能替换同 id 的已安装插件。

## 文件插件（外部应用）

外部文件插件是独立的 Android 应用，带有处理 `dev.cluvex.strata.plugin.action.FILE` 操作的 Activity。Strata 不加载它们的代码；应用通过 content URI 收到只读文件副本，可以返回文本、文件或消息。该协议继续保留给需要存活于 Strata 之外的工具。
