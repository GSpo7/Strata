> [English](#english) · [简体中文](#简体中文) · [Русский](#русский) · [فارسی](#فارسی) · [日本語](#日本語)

---

<a id="english"></a>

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

---

<a id="简体中文"></a>

# Strata 1.0.0 — 社区分支

Strata 是一款免费、开源的 Android 文件管理器，面向高级用户：多窗格浏览、压缩包、APK 与 DEX 工具、代码编辑器、网络存储与加密保险箱。无广告、无账号、无追踪。

本社区分支基于上游 Strata 1.0.0，并加入以下功能。

## 亮点

- **插件（`.strp`）** — 可安装的插件包能替换界面文字、更改主题强调色与开屏画面、隐藏抽屉或设置项、添加抽屉快捷入口、注册文件打开方式与额外归档后缀、附带 `.stgx` 语法，并支持可选的应用内代码。插件包可选 Ed25519 签名（官方、第三方已签名或未签名），声明的卸载前步骤与代码钩子会在卸载时清理；`.strp` 文件显示插件图标，点击打开操作菜单（安装/预览、作为压缩包打开、以文本打开、选择应用）。
- **应用管控** — 浏览已安装应用并按条件筛选、排序，然后强制停止、停用/启用、隐藏/取消隐藏或挂起/取消挂起。支持 Root、Shizuku、Dhizuku 或特权系统安装；每个应用会记住使用的后端。
- **自选 APK 安装方式** — 可用系统安装器、Root、Shizuku、Dhizuku 或第三方安装器。可同时启用多种方式、调整优先级并自动回退；支持拆分 APK。APK 详情显示最低与目标 Android 版本，签名支持 v3。
- **受限目录** — 可打开 `Android/data` 与 `Android/obb`，包括 Strata 自己的目录。无法直接读取时，文件会先经缓存中转，再进行打开、搜索、分享、导出和安装。
- **高级搜索** — 文件名支持包含、完全匹配、纯文本、通配符和正则，保留内容、类型、大小、日期与隐藏文件过滤；受限目录也能搜索。
- **文件表导出** — 可把文件夹、普通文件和归档放在同一张清单中导出；支持绝对/相对路径、递归或仅一级、编码/BOM、归档内容物以及串联完整分卷。
- **更安全的文件操作** — 重命名冲突时可交换文件名、删除目标，或把目标重命名为 `.bak`；点按 `.bak` 即可恢复；保存文本文件前可选保留带时间戳的备份。
- **校验值与属性** — 支持用粘贴的值核对 CRC32、MD5、SHA-1、SHA-256。属性面板可搜索用户/组、递归修改，并设置修改时间。
- **分卷压缩包** — 识别 `.zip.001`、`.7z.001` 等分卷；创建时可按大小或份数分卷；普通 `.001` 文件不再被误判为归档；分卷 ZIP 保持只读。
- **DSHZ 压缩包** — 支持创建和打开 `.dshz` 与 `.tar.dshz`，支持分卷、可选加密（Argon2id + XChaCha20-Poly1305，默认加密文件名）、Reed–Solomon 恢复记录与恢复卷，以及一键修复；其他格式只显示自己实际支持的功能。
- **更多压缩格式** — 可创建单文件 `.xz` 归档，浏览 `.tbz2/.txz/.tzst/.tlz4`，修复 `.tar.xz` 解压问题，升级 zstd，在同一行滑动选项中选择格式与压缩级别，并使用更大的传输缓冲。
- **共享** — 通过 HTTP 或 FTP 共享本地、Root 与 Shizuku 路径；有权限时支持受限目录。浏览器模式显示二维码与 6 位配对码，可接收上传，支持 HTTP Range/ETag，并可设置密码保护；显示的地址跟随主 Wi-Fi 或热点 IPv4 地址。
- **命令运行器** — 在应用内运行 Termux 命令，工作目录跟随当前窗格模式，保存收藏（名称、命令、自动执行），取消运行，并把交互式命令交给 Termux。
- **MT 代码高亮** — 内置 MT 管理器的 `.mtsx` 语法驱动编辑器，支持加粗、斜体、下划线与删除线，按后缀显示图标与颜色，支持 `include()` 组合正则，并在 HTML、MHTML、PHP 中切换 JS/CSS/PHP 内嵌语法。
- **编辑器** — 顶栏下方有可点击的统计栏；对应方向可滚动时显示可拖动的滚动进度条；支持更多编码（UTF-32、Big5-HKSCS、EUC-TW、IBM866、KOI8 与完整 ISO-8859 系列，并识别 BOM）；纯 ASCII 批处理脚本保持 ASCII 且不写 BOM，旧中文批处理文件保留 GB18030。
- **Markdown 与 HTML 预览** — 支持字号调节与双指缩放、大纲高亮当前章节、大纲跳转、源码行号映射、滚动位置恢复，安全处理外部链接、远程图片和超大文件；`.html/.htm` 同样在加固预览中打开，并在具备 root 或 Shizuku 权限时加载受限目录中的相对脚本、样式与图片。
- **数据库编辑器** — `.db`、`.sqlite`、`.sqlite3`、`.db3` 文件可用 Expressive Material 3 界面浏览表、执行 SQL、编辑与删除行。
- **自定义语法（STGX）** — 导入、导出和删除 TextMate 语法；管理内置与外部语法；按扩展名显示图标和颜色；语法可声明所属插件，卸载插件时一并删除。
- **窗格与列表显示** — 支持单窗格、双窗格和三窗格（已保存的三窗格第一帧即显示）；中间窗格用滑块选择复制/移动目标，左右窗格的复制/移动/交换以中间窗格为目标；窗格带凸起层次；文件名单行、换行或滚动显示；加载 0.5 秒后显示遮罩、路径、回旋指示与线性加载条，书签与归档加载立即显示。
- **音乐封面** — 音频文件在列表和网格中显示内嵌封面，经 root、Shizuku 或 Dhizuku 访问的文件同样支持。
- **书签与备份** — 带加号的文件夹按钮可添加系统目录树书签，还原的目录树书签会提示重新授权；书签与命令收藏夹可分别选择是否导出或导入。
- **起始目录与侧栏收纳** — 可分别设置左右窗格的起始目录；把不常用的侧栏入口收进收纳盒，并支持排序与放回。
- **应用选择器集成** — 其他应用在文档选择器中可选择 Strata，并从内置文件选择器接收 content URI。
- **应用内更新** — 启动时自动检查 GitHub Releases，也可在设置中手动检查；比较版本、按 ABI 选择安装包、显示下载进度（4 MiB 及以上文件使用四路 HTTP Range 并行，超时 10 分钟）并调起安装。检测更新与下载各有镜像开关，可选择默认镜像、用户镜像或添加镜像。
- **密码记忆** — 可选按归档分别记住密码，避免不同归档复用同一个密码。
- **语言、设计与支持** — 在英语、简体中文、俄语、波斯语之外新增完整日语翻译；Material 3 Expressive 界面，支持壁纸取色、调色板风格、浅色/深色主题与纯黑模式；支持页可显示并保存分支钱包二维码到相册，并单独列出原作者钱包。
- **修复与打磨** — 修复 Android 7/8 上的 Markdown 渲染、与 ARM64 构建工具兼容的资源转义、插件预览加载后弹层收起、最后一个分卷无法打开预览、Dhizuku 权限显示、软链接上级目录菜单、解压到仅 root 可写的目标窗格、广播只刷新匹配的窗格、大 APK 反编译/dex→jar 分批处理并限制线程以降低 OOM、重建 jar 跳过调试信息，并新增 `.url` 快捷方式、APK Bundle/STGX/Python 文件图标与更柔和的窗格分界线。

## 行为变化

- 默认显示隐藏文件。
- Root 安装改为默认关闭，需要在设置中开启。
- 已启用的安装后端按优先级依次尝试；全部不可用时回退到系统安装器。

## 运行要求

- Android 7.0（API 24）或更高版本。
- arm64-v8a、armeabi-v7a 或 x86_64。
- Root、Shizuku、Dhizuku 相关功能取决于设备；Dhizuku 的应用管控与安装需要 Android 8.0+ 及可用的 Dhizuku 环境。

## 安装

1. 从 Releases 下载与设备 ABI 匹配的 APK。
2. 如果已安装上游 Strata，请先卸载：本分支使用不同签名。卸载前请备份数据。
3. 安装并打开。

## 选择 ABI

请选择与设备匹配的安装包；不确定时选 `arm64-v8a` 或 `universal`。

| ABI | Devices | Download |
|---|---|---|
| `arm64-v8a` | most modern phones | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-arm64-v8a.apk) |
| `armeabi-v7a` | older 32-bit phones | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-armeabi-v7a.apk) |
| `x86_64` | emulators and Chromebooks | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-x86_64.apk) |
| `universal` | every ABI, larger file | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-universal.apk) |

所有构建使用同一签名密钥，可用 `SHA256SUMS.md` 校验。

## 链接

- [全部版本](https://github.com/disbishxb/Strata/releases)
- [源码](https://github.com/disbishxb/Strata)
- [反馈问题](https://github.com/disbishxb/Strata/issues)
- 基于[上游 Strata](https://github.com/CluvexStudio/Strata) · AGPL-3.0

---

<a id="русский"></a>

# Strata 1.0.0 — Сборка сообщества

Strata — бесплатный файловый менеджер для Android с открытым исходным кодом, созданный для опытных пользователей: несколько панелей, архивы, инструменты для APK и DEX, редактор кода, сетевые хранилища и зашифрованный сейф. Без рекламы, учётных записей и отслеживания.

Этот форк основан на исходной версии Strata 1.0.0 и добавляет перечисленные ниже возможности.

## Главное

- **Плагины (`.strp`)** — устанавливаемые пакеты плагинов могут заменять текст интерфейса, менять акцент темы и экран запуска, скрывать пункты меню и настроек, добавлять ярлыки в меню, регистрировать способы открытия файлов и дополнительные расширения архивов, включать грамматики `.stgx` и необязательный код внутри приложения. Пакеты могут иметь подпись Ed25519 (официальная, сторонняя или без подписи), объявленные шаги перед удалением и код-хуки выполняются при удалении; файлы `.strp` показывают значок плагина и меню действий (установка/просмотр, открыть как архив, как текст или выбрать приложение).
- **Управление приложениями** — просматривайте установленные приложения с фильтрами и сортировкой, затем принудительно останавливайте, отключайте/включайте, скрывайте/показывайте или приостанавливайте/возобновляйте их. Работает через Root, Shizuku, Dhizuku или привилегированную системную установку; выбранный бэкенд запоминается для каждого приложения.
- **Выбор способа установки APK** — системный установщик, Root, Shizuku, Dhizuku или сторонний установщик. Можно включить несколько способов, задать приоритет и автоматически переключаться при недоступности. Поддерживаются split-APK; в сведениях об APK показаны минимальная и целевая версии Android, подпись может использовать v3.
- **Ограниченные каталоги** — открывайте `Android/data` и `Android/obb`, включая собственные каталоги Strata. Если прямой доступ недоступен, файлы проходят через кэш для открытия, поиска, общего доступа, экспорта и установки.
- **Расширенный поиск** — имя по принципу «содержит», «точное совпадение», «обычный текст», шаблон или регулярное выражение; фильтры по содержимому, типу, размеру, дате и скрытым файлам. Ограниченные каталоги тоже доступны для поиска.
- **Экспорт списка файлов** — папки, файлы и архивы в одном списке; абсолютные или относительные пути, рекурсивный обход или только один уровень, выбор кодировки/BOM, содержимое архивов и объединение полных наборов томов.
- **Более безопасные файловые операции** — при конфликте имён можно обменять имена, удалить цель или переименовать её в `.bak`; нажмите на `.bak`, чтобы восстановить файл; перед сохранением текстовых файлов можно сохранять резервную копию с меткой времени.
- **Контрольные суммы и свойства** — проверка CRC32, MD5, SHA-1 и SHA-256 по вставленному значению. В свойствах можно искать владельца/группу, применять изменения рекурсивно и задавать время изменения.
- **Тома архивов** — распознавание наборов `.zip.001` и `.7z.001`, создание томов по размеру или количеству частей; обычные файлы `.001` больше не считаются архивами; разделённые ZIP доступны только для чтения.
- **Архивы DSHZ** — создание и открытие архивов `.dshz` и `.tar.dshz` с томами, необязательным шифрованием (Argon2id + XChaCha20-Poly1305, имена файлов шифруются по умолчанию), записями восстановления и томами Reed–Solomon и исправлением в одно нажатие; другие форматы показывают только реально поддерживаемые параметры.
- **Больше форматов архивов** — создание однопоточных архивов `.xz`, просмотр `.tbz2/.txz/.tzst/.tlz4`, исправление распаковки `.tar.xz`, обновление zstd, выбор формата и уровня сжатия в одной скользящей строке и увеличенные буферы передачи.
- **Общий доступ** — обмен по HTTP или FTP для локальных путей, Root и Shizuku, включая ограниченные каталоги при наличии доступа. В режиме браузера показываются QR-код и 6-значный код сопряжения, можно принимать загрузки, поддерживаются HTTP Range/ETag и пароль; отображаемый адрес следует основному IPv4-адресу Wi-Fi или точки доступа.
- **Запуск команд** — команды Termux с рабочим каталогом, который следует режиму панелей, сохранение избранного (имя, команда, автозапуск), отмена и передача интерактивных команд в Termux.
- **Подсветка кода MT** — встроенные грамматики `.mtsx` из MT Manager управляют редактором: жирный, курсив, подчёркивание и зачёркивание, значки и цвета для расширений, композиция `include()` и подсветка встроенных JS/CSS/PHP в HTML, MHTML и PHP.
- **Редактор** — кликабельная строка статистики под верхней панелью; перетаскиваемые полосы прокрутки на осях с прокруткой; больше кодировок (UTF-32, Big5-HKSCS, EUC-TW, IBM866, KOI8 и весь диапазон ISO-8859 с определением BOM); ASCII-скрипты пакетных файлов остаются ASCII без BOM, а старые китайские пакетные файлы сохраняют GB18030.
- **Предпросмотр Markdown и HTML** — размер текста и масштабирование жестами, оглавление с подсветкой текущего раздела и переходами, сопоставление с исходными строками, восстановление прокрутки, безопасная обработка внешних ссылок, удалённых изображений и слишком больших файлов; `.html/.htm` открываются в том же защищённом предпросмотре и загружают относительные скрипты, стили и изображения даже в ограниченных каталогах при наличии root или Shizuku.
- **Редактор баз данных** — файлы `.db`, `.sqlite`, `.sqlite3` и `.db3` открываются в редакторе Expressive Material 3 с просмотром таблиц, выполнением SQL, редактированием и удалением строк.
- **Своя подсветка (STGX)** — импорт, экспорт и удаление грамматик TextMate; встроенные и внешние грамматики; значки и цвета для расширений; грамматика может принадлежать плагину и удаляется вместе с ним.
- **Панели и отображение списка** — одно-, двух- и трёхпанельный режимы (сохранённая трёхпанельная раскладка рисуется с первого кадра); средняя панель использует ползунок для копирования/перемещения, а левая и правая нацелены на среднюю; приподнятые слои панелей; имена файлов в одну строку, с переносом или прокруткой; через 0,5 секунды появляется наложение загрузки с путём, индикатором и линейной полосой, а загрузка закладок и архивов показывается сразу.
- **Обложки музыки** — в списке и сетке показываются встроенные обложки аудиофайлов, включая файлы, доступные через root, Shizuku или Dhizuku.
- **Закладки и резервные копии** — кнопка с плюсом на папке добавляет закладку системного дерева документов, восстановленные закладки показывают подсказку о повторной авторизации; закладки и избранное запуска команд можно независимо включать в резервные копии или исключать из них.
- **Стартовые папки и ящик меню** — отдельные стартовые папки для панелей; редко используемые разделы меню можно убрать в ящик, упорядочить и вернуть.
- **Интеграция с выбором файлов** — другие приложения могут выбрать Strata в системном диалоге выбора документов и получить content URI из встроенного файлового выбора.
- **Обновление из приложения** — автоматическая проверка GitHub Releases при запуске и из настроек, сравнение версий, выбор APK под ABI, загрузка с прогрессом (четыре параллельных соединения HTTP Range для файлов от 4 MiB, тайм-аут 10 минут) и запуск установщика. Для проверки обновлений и загрузки есть отдельные переключатели зеркала с выбором зеркала по умолчанию, пользовательских зеркал и добавлением нового.
- **Запоминание паролей** — пароль можно запомнить отдельно для каждого архива, не используя один пароль для всех.
- **Язык, дизайн и поддержка** — полный японский перевод вдобавок к английскому, упрощённому китайскому, русскому и персидскому; интерфейс Material 3 Expressive с цветами обоев, стилями палитры, светлой/тёмной темой и чисто чёрным; на странице поддержки показаны QR-коды кошельков форка с сохранением в галерею и отдельно перечислены кошельки автора оригинала.
- **Исправления и доработки** — рендеринг Markdown на Android 7/8, экранирование ресурсов, совместимое со сборочными инструментами ARM64, дополнение листа плагина после загрузки предпросмотра, открытие предпросмотра последнего тома архива, отображение доступа Dhizuku как у root, меню родительской папки для символических ссылок, распаковка в целевую панель, доступную только root, обновление по широковещательной рассылке только совпадающих панелей, пакетная обработка классов при декомпиляции APK/dex→jar и ограничение потоков против OOM на больших APK, пропуск отладочной информации в пересобранных jar, а также ярлыки `.url`, значки APK Bundle/STGX/Python и более мягкие разделители панелей.

## Изменения поведения

- Скрытые файлы теперь показываются по умолчанию.
- Установка через Root по умолчанию выключена; её нужно включить в настройках.
- Включённые способы установки пробуются по приоритету; если ни один не доступен, используется системный установщик.

## Требования

- Android 7.0 (API 24) или новее.
- arm64-v8a, armeabi-v7a или x86_64.
- Возможности Root, Shizuku и Dhizuku зависят от устройства; для управления приложениями и установки через Dhizuku требуются Android 8.0+ и настроенный Dhizuku.

## Установка

1. Скачайте APK для ABI вашего устройства на странице Releases.
2. Если установлена исходная версия Strata, сначала удалите её: у этого форка другая подпись. Перед удалением сделайте резервную копию данных.
3. Установите и откройте приложение.

## Выбор ABI

Выберите пакет, подходящий вашему устройству. Если не знаете, выберите `arm64-v8a` или `universal`.

| ABI | Устройства | Загрузка |
|---|---|---|
| `arm64-v8a` | большинство современных телефонов | [скачать](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-arm64-v8a.apk) |
| `armeabi-v7a` | старые 32-битные телефоны | [скачать](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-armeabi-v7a.apk) |
| `x86_64` | эмуляторы и Chromebook | [скачать](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-x86_64.apk) |
| `universal` | любой ABI, файл больше | [скачать](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-universal.apk) |

Все сборки используют один ключ подписи. Проверяйте загрузки по `SHA256SUMS.md`.

## Ссылки

- [Все релизы](https://github.com/disbishxb/Strata/releases)
- [Исходный код](https://github.com/disbishxb/Strata)
- [Сообщить о проблеме](https://github.com/disbishxb/Strata/issues)
- На основе [Strata](https://github.com/CluvexStudio/Strata) · AGPL-3.0

---

<a id="فارسی"></a>

# Strata 1.0.0 — فورک جامعه

Strata یک مدیر فایل رایگان و متن‌باز برای اندروید است که برای کاربران حرفه‌ای ساخته شده: مرور چندپنجره‌ای، آرشیوها، ابزارهای APK و DEX، ویرایشگر کد، فضای ذخیره‌سازی شبکه و گاوصندوق رمزگذاری‌شده. بدون تبلیغات، حساب کاربری یا ردیابی.

این فورک بر پایهٔ نسخهٔ اصلی Strata 1.0.0 ساخته شده است و موارد زیر را اضافه می‌کند.

## نکات اصلی

- **افزونه‌ها (`.strp`)** — بسته‌های افزونهٔ قابل‌نصب می‌توانند متن رابط را جایگزین کنند، رنگ تأکیدی و صفحهٔ آغازین را تغییر دهند، بخش‌های کشو یا تنظیمات را پنهان کنند، میان‌بر به کشو اضافه کنند، راه‌های بازکردن فایل و پسوندهای بایگانی بیشتر ثبت کنند، گرامرهای `.stgx` را همراه داشته باشند و کد اختیاری درون برنامه اجرا کنند. بسته‌ها می‌توانند امضای Ed25519 (رسمی، شخص ثالث امضاشده یا بدون امضا) داشته باشند؛ مراحل اعلام‌شدهٔ پیش از حذف و قلاب‌های کد هنگام حذف پاک‌سازی می‌کنند و پرونده‌های `.strp` نماد افزونه و منوی کارها را نشان می‌دهند: نصب/پیش‌نمایش، باز کردن به‌عنوان بایگانی، باز کردن به‌صورت متن یا انتخاب برنامه.
- **کنترل برنامه‌ها** — برنامه‌های نصب‌شده را با فیلتر و مرتب‌سازی ببینید، سپس آن‌ها را به‌اجبار متوقف، غیرفعال/فعال، پنهان/نمایان یا معلق/از تعلیق خارج کنید. این کار با Root، Shizuku، Dhizuku یا نصب ممتاز سیستم انجام می‌شود و بک‌اند برای هر برنامه ذخیره می‌شود.
- **انتخاب روش نصب APK** — نصب با نصب‌کنندهٔ سیستم، Root، Shizuku، Dhizuku یا نصب‌کنندهٔ شخص ثالث. چند روش را فعال کنید، اولویت بدهید و در صورت نیاز به‌طور خودکار جایگزین شوید. APKهای تفکیک‌شده پشتیبانی می‌شوند؛ جزئیات APK حداقل و هدف نسخهٔ اندروید را نشان می‌دهد و امضا می‌تواند از v3 استفاده کند.
- **پوشه‌های محدود** — `Android/data` و `Android/obb` از جمله پوشه‌های خود Strata باز می‌شوند. اگر دسترسی مستقیم نباشد، فایل‌ها برای باز کردن، جستجو، اشتراک‌گذاری، خروجی و نصب از حافظهٔ موقت عبور می‌کنند.
- **جستجوی پیشرفته** — تطبیق نام با «شامل»، «تطابق کامل»، «متن ساده»، الگوی عام یا عبارت منظم، همراه با فیلتر محتوا، نوع، اندازه، تاریخ و فایل‌های پنهان. پوشه‌های محدود هم قابل جستجو هستند.
- **خروجی فهرست فایل‌ها** — پوشه‌ها، فایل‌ها و آرشیوها را در یک فهرست خروجی بگیرید؛ مسیر مطلق یا نسبی، بازگشتی یا فقط یک سطح، انتخاب کدگذاری/BOM، محتوای آرشیو و ادغام مجموعهٔ کامل جلدها.
- **عملیات امن‌تر روی فایل** — در تعارض نام می‌توانید نام‌ها را جابه‌جا کنید، مقصد را حذف کنید یا مقصد را به `.bak` تغییر نام دهید؛ با ضربه روی `.bak` فایل بازیابی می‌شود؛ پیش از ذخیرهٔ فایل متنی می‌توان نسخهٔ پشتیبان زمان‌دار نگه داشت.
- **چک‌سام و ویژگی‌ها** — بررسی CRC32، MD5، SHA-1 و SHA-256 با مقدار جای‌گذاری‌شده. در ویژگی‌ها می‌توان مالک/گروه را با جستجو انتخاب کرد، تغییرات را بازگشتی اعمال کرد و زمان تغییر را تنظیم کرد.
- **جلدهای آرشیو** — تشخیص مجموعه‌های `.zip.001` و `.7z.001`، ساخت آرشیو تقسیم‌شده بر اساس اندازه یا تعداد بخش‌ها؛ فایل‌های عادی `.001` دیگر آرشیو شمرده نمی‌شوند و ZIP تقسیم‌شده فقط خواندنی است.
- **آرشیوهای DSHZ** — ساخت و باز کردن `.dshz` و `.tar.dshz` با جلدهای تقسیم‌شده، رمزگذاری اختیاری (Argon2id + XChaCha20-Poly1305، نام فایل‌ها به‌طور پیش‌فرض رمزگذاری می‌شود)، رکورد بازیابی و جلدهای Reed–Solomon و تعمیر با یک ضربه؛ دیگر قالب‌ها فقط گزینه‌های واقعاً پشتیبانی‌شده را نشان می‌دهند.
- **پشتیبانی بیشتر از آرشیو** — ساخت آرشیوهای تک‌فایلی `.xz`، مرور `.tbz2/.txz/.tzst/.tlz4`، رفع اشکال استخراج `.tar.xz`، ارتقای zstd، انتخاب قالب و سطح فشرده‌سازی در یک ردیف لغزنده و بافرهای انتقال بزرگ‌تر.
- **اشتراک‌گذاری** — اشتراک مسیرهای محلی، Root و Shizuku با HTTP یا FTP، از جمله پوشه‌های محدود در صورت وجود دسترسی. حالت مرورگر کد QR و کد جفت‌سازی ۶ رقمی نشان می‌دهد، می‌تواند آپلود بگیرد، از HTTP Range و ETag پشتیبانی می‌کند و می‌تواند با رمز محافظت شود؛ نشانی نمایش‌داده‌شده از IPv4 اصلی Wi-Fi یا هات‌اسپات پیروی می‌کند.
- **اجرای فرمان** — اجرای فرمان‌های Termux با دایرکتوری کاری که از حالت پنجره‌ها پیروی می‌کند، ذخیرهٔ موارد دلخواه (نام، فرمان، اجرای خودکار)، لغو اجرا و سپردن فرمان‌های تعاملی به Termux.
- **برجسته‌سازی کد MT** — گرامرهای `.mtsx` همراه از MT Manager ویرایشگر را هدایت می‌کنند: پررنگ، کج، زیرخط و خط‌خورده، نماد و رنگ برای هر پسوند، ترکیب `include()` و برجسته‌سازی JS/CSS/PHP جاسازی‌شده در HTML، MHTML و PHP.
- **ویرایشگر** — نوار آمار قابل‌کلیک زیر نوار بالا؛ نوارهای پیشرفت پیمایش قابل‌کشیدن در محورهای قابل‌پیمایش؛ کدگذاری‌های بیشتر (UTF-32، Big5-HKSCS، EUC-TW، IBM866، KOI8 و کل بازهٔ ISO-8859 با تشخیص BOM)؛ اسکریپت‌های دسته‌ای ASCII بدون BOM می‌مانند و فایل‌های قدیمی چینی دسته‌ای GB18030 را حفظ می‌کنند.
- **پیش‌نمایش Markdown و HTML** — تنظیم اندازهٔ متن و بزرگ‌نمایی دوانگشتی، فهرست عنوان‌ها با برجسته‌سازی بخش جاری و پرش میان عنوان‌ها، نگاشت شمارهٔ خط، بازیابی موقعیت پیمایش، مدیریت ایمن پیوندهای خارجی، تصاویر راه دور و فایل‌های بسیار بزرگ؛ `.html/.htm` در همان پیش‌نمایش محافظت‌شده باز می‌شوند و اسکریپت‌ها، استایل‌ها و تصاویر نسبی را حتی در پوشه‌های محدود با دسترسی root یا Shizuku بارگذاری می‌کنند.
- **ویرایشگر پایگاه داده** — فایل‌های `.db`، `.sqlite`، `.sqlite3` و `.db3` در ویرایشگر Expressive Material 3 با مرور جدول‌ها، اجرای SQL، ویرایش و حذف سطرها باز می‌شوند.
- **نحو سفارشی (STGX)** — ورود، خروج و حذف گرامرهای TextMate؛ مدیریت گرامرهای داخلی و خارجی؛ نماد و رنگ برای هر پسوند؛ گرامر می‌تواند متعلق به یک افزونه باشد و همراه آن حذف شود.
- **پنجره‌ها و نمایش فهرست** — حالت تک‌پنجره، دوپنجره و سه‌پنجره (چیدمان ذخیره‌شدهٔ سه‌پنجره از نخستین فریم رسم می‌شود)؛ پنجرهٔ میانی برای کپی/انتقال لغزنده دارد و پنجره‌های چپ و راست پنجرهٔ میانی را هدف می‌گیرند؛ لایه‌های برجستهٔ پنجره‌ها؛ نام فایل یک‌خطی، شکسته یا لغزان؛ پوشش بارگذاری با مسیر، نشانگر و نوار خطی پس از ۰٫۵ ثانیه ظاهر می‌شود، اما بارگذاری نشانک‌ها و آرشیوها فوری است.
- **کاور موسیقی** — فایل‌های صوتی کاور جاسازی‌شده را در نمای فهرست و شبکه نشان می‌دهند، از جمله فایل‌های دسترسی‌یافته با root، Shizuku یا Dhizuku.
- **نشانک‌ها و پشتیبان‌گیری** — دکمهٔ پوشه با علامت افزودن، نشانک درخت سند سیستم اضافه می‌کند و نشانک‌های درخت بازیابی‌شده راهنمای مجوزدهی دوباره نشان می‌دهند؛ نشانک‌ها و موارد دلخواه اجرای فرمان را می‌توان جداگانه در پشتیبان گنجاند یا کنار گذاشت.
- **پوشه‌های شروع و جعبهٔ کشو** — پوشهٔ شروع جداگانه برای پنجره‌ها؛ بخش‌های کم‌استفادهٔ کشو را در جعبهٔ ذخیره بگذارید، مرتب کنید و بازگردانید.
- **یکپارچگی با انتخاب‌گر برنامه‌ها** — برنامه‌های دیگر می‌توانند Strata را در انتخاب‌گر سند خود برگزینند و content URI از انتخاب‌گر فایل داخلی دریافت کنند.
- **به‌روزرسانی درون‌برنامه** — بررسی خودکار GitHub Releases هنگام شروع و از تنظیمات، مقایسهٔ نسخه، انتخاب APK مناسب ABI، دانلود با پیشرفت (چهار اتصال موازی HTTP Range برای فایل‌های ۴ MiB و بیشتر، مهلت ۱۰ دقیقه) و اجرای نصب‌کننده. بررسی به‌روزرسانی و دانلود هرکدام کلید آینهٔ جداگانه با آینهٔ پیش‌فرض، آینه‌های کاربر و افزودن آینه دارند.
- **حافظهٔ رمز** — می‌توان رمز هر آرشیو را جداگانه به خاطر سپرد تا یک رمز برای همهٔ آرشیوها استفاده نشود.
- **زبان، طراحی و پشتیبانی** — ترجمهٔ کامل ژاپنی در کنار انگلیسی، چینی ساده‌شده، روسی و فارسی؛ رابط Material 3 Expressive با رنگ‌های تصویر پس‌زمینه، سبک‌های پالت، تم روشن/تیره و سیاه مطلق؛ صفحهٔ پشتیبانی کد QR کیف پول‌های فورک را با امکان ذخیره در گالری نشان می‌دهد و کیف پول‌های نویسندهٔ اصلی را جداگانه فهرست می‌کند.
- **رفع اشکال و بهبودها** — رندر Markdown در Android 7/8، گریز منابع سازگار با ابزارهای ساخت ARM64، بازماندن شیت افزونه پس از بارگذاری پیش‌نمایش، باز شدن پیش‌نمایش آخرین جلد آرشیو، گزارش دسترسی Dhizuku مانند root، منوی پوشهٔ والد برای پیوند نمادین، استخراج به پنجرهٔ مقصد فقط-root، تازه‌سازی با پخش همگانی تنها برای پنجره‌های منطبق، دسته‌بندی کلاس‌ها در decompile APK/dex→jar و محدودسازی رشته‌ها برای جلوگیری از OOM در APKهای بزرگ، نادیده گرفتن اطلاعات اشکال‌زدایی در jarهای بازساخته، و همچنین میان‌برهای `.url`، نمادهای APK Bundle/STGX/Python و جداکننده‌های ملایم‌تر پنجره‌ها.

## تغییرات رفتار

- فایل‌های پنهان به‌طور پیش‌فرض نمایش داده می‌شوند.
- نصب با Root به‌طور پیش‌فرض خاموش است و باید در تنظیمات روشن شود.
- روش‌های فعال نصب به ترتیب اولویت امتحان می‌شوند؛ اگر هیچ‌کدام در دسترس نباشد، نصب‌کنندهٔ سیستم استفاده می‌شود.

## نیازمندی‌ها

- Android 7.0 (API 24) یا بالاتر.
- arm64-v8a، armeabi-v7a یا x86_64.
- قابلیت‌های Root، Shizuku و Dhizuku به دستگاه بستگی دارد؛ کنترل برنامه‌ها و نصب با Dhizuku به Android 8.0+ و راه‌اندازی Dhizuku نیاز دارد.

## نصب

۱. APK متناسب با ABI دستگاه خود را از Releases دانلود کنید.
۲. اگر نسخهٔ اصلی Strata نصب است، ابتدا آن را حذف نصب کنید: امضای این فورک متفاوت است. پیش از حذف نصب از داده‌ها پشتیبان بگیرید.
۳. نصب کنید و برنامه را باز کنید.

## انتخاب ABI

بستهٔ متناسب با دستگاه خود را انتخاب کنید؛ اگر مطمئن نیستید `arm64-v8a` یا `universal` را برگزینید.

| ABI | دستگاه‌ها | دانلود |
|---|---|---|
| `arm64-v8a` | بیشتر گوشی‌های امروزی | [دانلود](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-arm64-v8a.apk) |
| `armeabi-v7a` | گوشی‌های قدیمی ۳۲بیتی | [دانلود](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-armeabi-v7a.apk) |
| `x86_64` | شبیه‌سازها و Chromebook | [دانلود](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-x86_64.apk) |
| `universal` | همهٔ ABIها، فایل بزرگ‌تر | [دانلود](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-universal.apk) |

همهٔ ساخت‌ها از یک کلید امضا استفاده می‌کنند. دانلودها را با `SHA256SUMS.md` بررسی کنید.

## پیوندها

- [همهٔ نسخه‌ها](https://github.com/disbishxb/Strata/releases)
- [کد منبع](https://github.com/disbishxb/Strata)
- [گزارش مشکل](https://github.com/disbishxb/Strata/issues)
- بر پایهٔ [Strata اصلی](https://github.com/CluvexStudio/Strata) · AGPL-3.0

---

<a id="日本語"></a>

# Strata 1.0.0 — コミュニティフォーク

Strata は無料・オープンソースの Android ファイルマネージャーです。複数ペインの閲覧、アーカイブ、APK / DEX ツール、コードエディター、ネットワークストレージ、暗号化保管庫を備え、広告・アカウント・トラッキングはありません。

このコミュニティフォークは上流の Strata 1.0.0 を基に、以下の機能を追加しています。

## 主な新機能

- **プラグイン（`.strp`）** — インストール可能なプラグインパッケージで UI 文字列の置き換え、テーマのアクセント色と起動画面の変更、ドロワーや設定項目の非表示、ドロワーのショートカット追加、ファイルを開くハンドラーと追加のアーカイブ拡張子の登録、`.stgx` 文法の同梱、任意のアプリ内コードに対応します。パッケージには任意の Ed25519 署名（公式、第三者の署名済み、未署名）を付けられ、宣言されたアンインストール前の手順とコードフックは削除時に実行されます。`.strp` ファイルにはプラグインアイコンが付き、インストール/確認、アーカイブとして開く、テキストとして開く、アプリを選んで開く操作メニューが開きます。
- **アプリ管理** — インストール済みアプリをフィルターと並べ替えで一覧表示し、強制停止・無効化/有効化・非表示/表示・一時停止/再開ができます。Root、Shizuku、Dhizuku、またはシステム特権インストール経由で動作し、バックエンドはアプリごとに記憶されます。
- **APK のインストール方法を選択** — システムインストーラー、Root、Shizuku、Dhizuku、サードパーティ製インストーラーを使用できます。複数の方法を有効にして優先順位を設定し、利用できない場合は自動で切り替えます。分割 APK にも対応し、APK の詳細には最小/ターゲット Android バージョンが表示され、署名は v3 に対応します。
- **制限ディレクトリ** — `Android/data` と `Android/obb`（Strata 自身のフォルダーを含む）を開けます。直接アクセスできない場合は、キャッシュを経由して開く・検索・共有・書き出し・インストールができます。
- **高度な検索** — 名前を「含む」「完全一致」「プレーンテキスト」「ワイルドカード」「正規表現」で照合し、内容・種類・サイズ・日付・隠しファイルで絞り込めます。制限ディレクトリも検索できます。
- **ファイル一覧の書き出し** — フォルダー・ファイル・アーカイブを 1 つの一覧として書き出せます。絶対/相対パス、再帰または 1 階層、文字コード/BOM、アーカイブ内容、分割セットの結合に対応します。
- **より安全なファイル操作** — 名前衝突時は名前の交換、対象の削除、対象を `.bak` にリネームから選べます。`.bak` をタップすると復元でき、テキストファイル保存前にタイムスタンプ付きバックアップを残すこともできます。
- **チェックサムとプロパティ** — 貼り付けた値と CRC32、MD5、SHA-1、SHA-256 を照合できます。プロパティでは所有者/グループを検索して選択でき、再帰適用と更新日時の編集ができます。
- **アーカイブの分割ボリューム** — `.zip.001` や `.7z.001` のセットを認識し、サイズまたは個数で分割アーカイブを作成できます。通常の `.001` ファイルはアーカイブ扱いせず、分割 ZIP は読み取り専用になります。
- **DSHZ アーカイブ** — `.dshz` と `.tar.dshz` の作成・閲覧に対応し、分割ボリューム、任意の暗号化（Argon2id + XChaCha20-Poly1305、ファイル名は既定で暗号化）、Reed–Solomon 復旧レコードと復旧ボリューム、ワンタップ修復を備えます。他の形式では実際に対応する項目だけを表示します。
- **その他のアーカイブ対応** — 単一ファイルの `.xz` アーカイブを作成し、`.tbz2/.txz/.tzst/.tlz4` を閲覧し、`.tar.xz` の展開を修正し、zstd を更新しました。形式と圧縮レベルは 1 本のスライド行から選び、より大きな転送バッファーを使います。
- **共有** — ローカル、Root、Shizuku のパスを HTTP または FTP で共有でき、アクセス可能な場合は制限ディレクトリにも対応します。ブラウザーモードでは QR コードと 6 桁のペアリングコードを表示し、アップロードの受け取り、HTTP Range / ETag、パスワード保護に対応します。表示されるアドレスは主な Wi-Fi またはホットスポットの IPv4 に追従します。
- **コマンドランナー** — Termux コマンドを作業ディレクトリ指定で実行し、作業ディレクトリは現在のペインモードに追従します。お気に入り（名前・コマンド・自動実行）を保存し、実行をキャンセルし、対話コマンドを Termux に渡せます。
- **MT コードハイライト** — 同梱の MT Manager `.mtsx` 文法がエディターを駆動し、太字・斜体・下線・取り消し線、拡張子ごとのアイコンと色、`include()` による正規表現の組み合わせ、HTML・MHTML・PHP 内の JS/CSS/PHP 埋め込みの切り替えに対応します。
- **エディター** — トップバー直下にクリック可能な統計バー、スクロール可能な軸にのみ表示されるドラッグ可能なスクロール進行バー、より多くの文字コード（UTF-32、Big5-HKSCS、EUC-TW、IBM866、KOI8、BOM 検出付きの ISO-8859 全範囲）に対応しました。ASCII のバッチスクリプトは BOM なしの ASCII のままで、旧来の中国語バッチファイルは GB18030 を維持します。
- **Markdown と HTML プレビュー** — 文字サイズとピンチズーム、現在の節をハイライトするアウトラインと見出しジャンプ、ソース行マッピング、スクロール位置の復元、外部リンク・リモート画像・過大ファイルの安全な処理に対応し、`.html/.htm` も同じ堅牢なプレビューで開きます。root または Shizuku アクセス時は制限ディレクトリ内の相対スクリプト・スタイル・画像も読み込みます。
- **データベースエディター** — `.db`、`.sqlite`、`.sqlite3`、`.db3` ファイルを Expressive Material 3 エディター で開き、テーブルの閲覧、SQL の実行、行の編集と削除ができます。
- **カスタム構文（STGX）** — TextMate 文法のインポート・エクスポート・削除、内蔵/外部文法の管理、拡張子ごとのアイコンと色に対応します。文法はプラグインに属させられ、プラグイン削除時に一緒に削除されます。
- **ペインと一覧表示** — 単一・二重・三重ペインのレイアウト（保存済みの三重ペインは最初のフレームから描画）に対応します。中央ペインはコピー/移動にスライダーを使い、左右のペインは中央を対象にします。ペインに立体感のあるレイヤーを付け、ファイル名は 1 行・折り返し・スクロール表示から選べます。読み込みは 0.5 秒後にパス・スピナー・線形バー付きのオーバーレイを表示し、ブックマークとアーカイブの読み込みは即時に表示します。
- **音楽カバーアート** — 音声ファイルの内蔵カバーを一覧とグリッドに表示し、root・Shizuku・Dhizuku 経由のファイルにも対応します。
- **ブックマークとバックアップ** — フォルダープラスボタンでシステムのドキュメントツリーブックマークを追加し、復元したツリーブックマークには再承認のヒントを表示します。ブックマークとコマンドランナーのお気に入りは、バックアップへの同梱を個別に選べます。
- **開始フォルダーとドロワー収納** — ペインごとに開始フォルダーを設定でき、使用頻度の低いドロワー項目を収納ボックスにしまって並べ替え、元に戻せます。
- **アプリピッカー連携** — 他のアプリのドキュメント選択画面から Strata を選び、内蔵ファイルピッカーから content URI を受け取れます。
- **アプリ内更新** — 起動時と設定から GitHub Releases を自動確認し、バージョンを比較し、ABI に合う APK を選び、進捗付きでダウンロード（4 MiB 以上のファイルは 4 本の並列 HTTP Range 接続、タイムアウト 10 分）してインストーラーを起動します。更新確認とダウンロードにはそれぞれミラー切り替えがあり、既定ミラー、ユーザーミラー、ミラー追加を選べます。
- **パスワード記憶** — アーカイブごとにパスワードを個別に記憶でき、別のアーカイブで同じパスワードを使い回しません。
- **言語・デザイン・サポート** — 英語、簡体字中国語、ロシア語、ペルシア語に加えて完全な日本語翻訳を追加しました。Material 3 Expressive の UI で、壁紙の色、パレットスタイル、ライト/ダークテーマ、純黒に対応します。サポートページではフォークのウォレット QR コードを表示してギャラリーに保存でき、原作者のウォレットも別に掲載します。
- **修正と仕上げ** — Android 7/8 での Markdown 描画、ARM64 ビルドツールと互換性のあるリソースエスケープ、プレビュー読み込み後にプラグインシートが閉じる問題、最後の分割ボリュームでアーカイブプレビューが開けない問題、Dhizuku のアクセス表示、シンボリックリンクの親フォルダーメニュー、root のみ書き込み可能な対象ペインへの展開、ブロードキャスト更新を一致するペインだけに限定、大きな APK の decompile/dex→jar をクラス単位で分割しスレッド数を制限して OOM を回避、再構築した jar でデバッグ情報を省略、さらに `.url` ショートカット、APK Bundle/STGX/Python のファイルアイコン、より柔らかいペインの区切り線を追加しました。

## 動作の変更

- 隠しファイルを既定で表示します。
- Root によるインストールは既定でオフになり、設定で有効化する必要があります。
- 有効なインストール方法を優先順位順に試し、どれも使えない場合はシステムインストーラーに切り替えます。

## 動作要件

- Android 7.0（API 24）以上。
- arm64-v8a、armeabi-v7a、x86_64。
- Root、Shizuku、Dhizuku の各機能は端末に依存します。Dhizuku によるアプリ管理とインストールには Android 8.0 以上と Dhizuku の設定が必要です。

## インストール

1. Releases から端末の ABI に合う APK をダウンロードします。
2. 上流の Strata がインストールされている場合は先にアンインストールしてください。このフォークは署名が異なります。アンインストール前にデータをバックアップしてください。
3. インストールして起動します。

## ABI の選択

端末に合うパッケージを選んでください。迷ったら `arm64-v8a` または `universal` を選びます。

| ABI | 端末 | ダウンロード |
|---|---|---|
| `arm64-v8a` | 最新のスマートフォンの大半 | [ダウンロード](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-arm64-v8a.apk) |
| `armeabi-v7a` | 古い 32 ビット端末 | [ダウンロード](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-armeabi-v7a.apk) |
| `x86_64` | エミュレーターと Chromebook | [ダウンロード](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-x86_64.apk) |
| `universal` | すべての ABI 対応、ファイルは大きめ | [ダウンロード](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-universal.apk) |

すべてのビルドは同じ署名キーを使います。ダウンロードは `SHA256SUMS.md` で確認できます。

## リンク

- [すべてのリリース](https://github.com/disbishxb/Strata/releases)
- [ソースコード](https://github.com/disbishxb/Strata)
- [問題を報告](https://github.com/disbishxb/Strata/issues)
- [上流の Strata](https://github.com/CluvexStudio/Strata) を基にしています · AGPL-3.0

---
