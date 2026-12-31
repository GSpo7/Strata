## [English](README.md) | **简体中文** | [Русский](README_RU.md) | [فارسی](README_FA.md) | [日本語](README_JA.md)
<p align="center">
  <img src=".github/assets/poster_zh-rCN.png" alt="层韵，免费的 Android 开源文件管理器" width="100%">
</p>

<p align="center">
  <a href="https://github.com/disbishxb/Strata/actions/workflows/build.yml"><img src="https://github.com/disbishxb/Strata/actions/workflows/build.yml/badge.svg" alt="构建"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0-0F3D2E" alt="许可证：AGPL-3.0"></a>
</p>

**层韵** 是一款免费的 Android 开源文件管理器，为高级用户提供所需工具：双窗格、压缩包、APK 与 DEX 编辑、代码编辑器、网络存储以及加密保险箱。无广告、无账号、无追踪。

**个人维护** → 本项目目前由我一个人维护，欢迎与我合作。派生自上游项目 [Strata](https://github.com/CluvexStudio/Strata)。欢迎在本仓库提交问题和拉取请求。

欢迎贡献——本项目目前由我个人维护，非常欢迎你一起参与维护、提交问题和拉取请求或参与翻译，详见 [CONTRIBUTING.md](CONTRIBUTING.md)。

## 功能

- **文件**：并排双窗格、把文件拖放到文件夹、Root 与 Shizuku 访问、回收站、按名称（普通、Glob 或正则）或内容搜索、批量重命名、书签、权限、软链接、拆分与合并、校验值、文件加密
- **压缩包**：打开并解压 ZIP、7z、RAR、TAR、GZ、XZ、ZST、LZ4 等格式；创建 ZIP、7z 和 TAR（无压缩、GZ、BZ2、XZ 或 ZST）压缩包，ZIP 与 7z 支持密码；无需解压即可编辑 ZIP 内的文件
- **APK 工具**：应用详情、拆分 APK 安装、使用已保存或导入的密钥签名（v1–v3）、以新名称和图标克隆、DEX 与 smali 编辑、Java 反编译、Manifest 与资源编辑
- **应用**：已安装应用列表，可通过 Root、Shizuku 或 Dhizuku 强制停止、停用、隐藏和挂起（取决于手机支持的能力）
- **编辑器与查看器**：带语法高亮的代码编辑器、十六进制编辑器、PDF 阅读器、图片查看器、音乐与视频播放器、字体查看器、Markdown 预览、9-patch 编辑器、颜色选择器、文件对比
- **网络**：在窗格中直接使用 FTP、SFTP、SMB 和 WebDAV，还可通过 FTP 服务器或浏览器中的文件管理器进行 Wi-Fi 共享
- **代码运行器**：通过 Termux 运行并构建多种语言的代码
- **隐私**：用密码或指纹打开的加密保险箱、应用锁、安全屏幕；除非你主动发送，文件不会离开你的手机
- **语言**：英语、波斯语（完全从右到左）、俄语、中文（简体）和日语
- **设计**：Material 3 Expressive，支持壁纸取色、调色板风格、浅色与深色主题以及纯黑模式

## 下载

- [GitHub Releases](https://github.com/disbishxb/Strata/releases) — 已签名的正式版
- [最新 CI 调试版](https://github.com/disbishxb/Strata/actions/workflows/build.yml) — 每次推送自动构建

## 运行要求

Android 7.0（API 24）或更高版本，支持 arm64-v8a、armeabi-v7a 和 x86_64。预编译 APK 由 CI 产出：每次推送构建调试版，打 `v*` 标签时构建已签名的正式版。

## 文档

- [文件类型扩展（`.stgx`）](docs/stgx/stgx_rCN.md)
- [插件（`.strp`）](docs/plugin/plugin_rCN.md)

## 构建

你需要带有 NDK 的 Android SDK、安装了 Android 目标的 Rust 和 `cargo-ndk`，以及 JDK 17。`native/fetch-pdfium.sh` 会下载 PDFium 并校验其 SHA-256。

以下 shell 脚本需在 Linux、macOS 或 WSL 中执行；Android target 按你需要的 ABI 添加。

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk
native/fetch-pdfium.sh
native/build.sh
./gradlew :app:assembleDebug
```

正式版从 `keystore.properties` 读取签名密钥；没有该文件时 Gradle 使用调试密钥签名。加上 `-Pstrata.splitApks=true` 可按 ABI 分别构建 APK。

## 支持开发者

层韵免费开源。如果它为你节省了时间，并且你希望帮助它成长，可以向下面的地址捐赠。每一份支持都值得感激，谢谢！

| 支付方式 | 地址 |
|---|---|
| 支付宝 | `https://qr.alipay.com/fkx194307kvvcomtlpvu67a` |
| 赞赏码 | 设置内（**设置 → 支持开发者**） |

同一个链接在应用内以二维码呈现：**设置 → 支持开发者 → Fork 维护者**。该页面还列出了原作者的 TRX/USDT、BNB 智能链和 TON 钱包地址。

## 致谢

层韵离不开 **设置 → 关于 层韵** 中列出的第三方项目与素材，主要包括：

- **界面与基础** — Jetpack Compose、AndroidX 与 Material 3；Kotlin、kotlinx.coroutines 与 kotlinx.serialization；MaterialKolor；Coil；Telephoto；Media3（ExoPlayer）。
- **编辑器与 APK/DEX 工具** — sora-editor 与 language-textmate；Oniguruma；jadx；smali 与 baksmali；dex2jar；D8（R8 项目）及其内置的 ASM、Guava、fastutil、kotlinx-metadata；apksig；ARSCLib。
- **归档、加密与文件格式** — Bouncy Castle；Apache Commons Compress 与 Commons Net；XZ for Java；zstd-jni；zip4j；UnRAR；dshz-archive（DSHZ 容器及其恢复支持）；[gshz-java](https://github.com/disbishxb/gshz-java) 与 [gshz-archive](https://github.com/disbishxb/gshz-archive)（GSHZ 索引归档格式及其 Java 读写库）。
- **网络** — sshj；smbj；smbj-rpc（dcerpc）；OkHttp 与 okhttp-digest；dnsjava；Apache FtpServer 与 MINA；Ktor。
- **Android 集成与媒体** — libsu；Shizuku；Dhizuku；Multiplatform Markdown Renderer；PDFium（pdfium-binaries 构建）；界面音效与插画（ElevenLabs）。

各组件保留自己的许可证，完整清单与许可证见应用内说明。

特别感谢 [MT Manager](https://mt2.cn/) 为层韵的许多高级工作流带来灵感，感谢上游 [Strata](https://github.com/CluvexStudio/Strata) 项目及其贡献者，也感谢每一位为这个分支提交问题、参与翻译或贡献代码的人。

## 许可证

层韵依据 [GNU AGPL v3.0 或更高版本](LICENSE) 授权。第三方组件保留各自的许可证；它们列在应用内的 **设置 → 关于 层韵** 中。
