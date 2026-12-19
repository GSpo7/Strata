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
