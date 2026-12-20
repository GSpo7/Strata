# Strata 1.0.1

Strata 是一款免费、开源的 Android 文件管理器，面向高级用户：多窗格浏览、压缩包、APK 与 DEX 工具、代码编辑器、网络存储与加密保险箱。无广告、无账号、无追踪。

本次更新修复了编辑器的语法高亮问题，并提升了应用内更新的下载速度。

## 修复与改进

- **HTML 与 MT 语法高亮** — 打开包含 `<script>` 区块的 HTML 文件时，不再导致整篇文档丢失高亮。内置 JavaScript 语法中 Java 专有的字符属性已经转换为 Oniguruma 兼容写法，可匹配零字符的规则会被跳过以避免分词器停滞，内置 Lyrics、MT-Syntax、Python、Rust、TOML 语法中编辑器正则引擎不支持的可变长度后顾也已改写。JavaScript 属性访问与模块别名的规则恢复正确高亮。
- **更新下载** — 4 MiB 及以上的文件改用 32 路 HTTP Range 并行连接下载并汇总进度；服务器不支持 Range 时仍自动回退到单流下载。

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
