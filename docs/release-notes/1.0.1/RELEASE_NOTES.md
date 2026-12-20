> [English](#english) · [简体中文](#简体中文) · [Русский](#русский) · [فارسی](#فارسی) · [日本語](#日本語)

---

<a id="english"></a>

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

---

<a id="简体中文"></a>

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

---

<a id="русский"></a>

# Strata 1.0.1

Strata — бесплатный файловый менеджер для Android с открытым исходным кодом, созданный для опытных пользователей: несколько панелей, архивы, инструменты для APK и DEX, редактор кода, сетевые хранилища и зашифрованный сейф. Без рекламы, учётных записей и отслеживания.

В этом выпуске исправлена подсветка синтаксиса в редакторе и ускорена загрузка обновлений.

## Исправления и улучшения

- **Подсветка HTML и MT** — открытие HTML-файла со встроенным блоком `<script>` больше не отключает подсветку всего документа. Свойства символов, поддерживаемые только в Java, в поставляемой грамматике JavaScript преобразуются в формы, совместимые с Oniguruma; правила сопоставления, которые могут успешно срабатывать на нулевой длине, пропускаются, чтобы токенизатор не останавливался; неподдерживаемые в движке редактора lookbehind-конструкции переменной длины в грамматиках Lyrics, MT-Syntax, Python, Rust и TOML переписаны. Правила доступа к свойствам и псевдонимов модулей JavaScript снова подсвечиваются корректно.
- **Загрузка обновлений** — файлы размером от 4 МиБ теперь загружаются с помощью 32 параллельных HTTP Range-соединений с агрегацией прогресса; при отказе сервера использовать диапазоны загрузчик по-прежнему переключается на один поток.

## Требования

- Android 7.0 (API 24) или новее.
- arm64-v8a, armeabi-v7a или x86_64.
- Возможности Root, Shizuku и Dhizuku зависят от устройства; управление приложениями и установка через Dhizuku требуют Android 8.0+ и рабочей настройки Dhizuku.

## Установка

1. Скачайте APK для ABI вашего устройства из раздела Releases.
2. Если установлена исходная сборка Strata, сначала удалите её: эта ветка подписана другим ключом. Сделайте резервную копию данных перед удалением.
3. Установите и откройте.

## Выбор ABI

Выберите пакет, подходящий для вашего устройства. Если не знаете, выберите `arm64-v8a` или `universal`.

| ABI | Устройства | Загрузка |
|---|---|---|
| `arm64-v8a` | большинство современных телефонов | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-arm64-v8a.apk) |
| `armeabi-v7a` | старые 32-битные телефоны | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-armeabi-v7a.apk) |
| `x86_64` | эмуляторы и Chromebook | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-x86_64.apk) |
| `universal` | все ABI, файл больше | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-universal.apk) |

Все сборки подписаны одним ключом. Проверяйте загрузки с помощью `SHA256SUMS.md`.

## Ссылки

- [Все выпуски](https://github.com/disbishxb/Strata/releases)
- [Исходный код](https://github.com/disbishxb/Strata)
- [Сообщить об ошибке](https://github.com/disbishxb/Strata/issues)
- Основано на [upstream Strata](https://github.com/CluvexStudio/Strata) · AGPL-3.0

---

<a id="فارسی"></a>

# Strata 1.0.1

Strata یک مدیر فایل رایگان و متن‌باز برای اندروید است که برای کاربران حرفه‌ای ساخته شده: مرور چندپنجره‌ای، آرشیوها، ابزارهای APK و DEX، ویرایشگر کد، فضای ذخیره‌سازی شبکه و گاوصندوق رمزگذاری‌شده. بدون تبلیغات، حساب کاربری یا ردیابی.

این نسخه مشکل برجسته‌سازی نحو در ویرایشگر را رفع می‌کند و دانلود به‌روزرسانی را سریع‌تر می‌کند.

## اصلاحات و بهبودها

- **برجسته‌سازی HTML و MT** — باز کردن پروندهٔ HTML دارای بلوک `<script>` دیگر باعث از بین رفتن برجسته‌سازی کل سند نمی‌شود. ویژگی‌های نویسه‌ای مخصوص جاوا در دستور زبان همراه JavaScript به شکل‌های سازگار با Oniguruma تبدیل شده‌اند، قوانین تطبیقی که می‌توانند روی صفر نویسه موفق شوند نادیده گرفته می‌شوند تا توکن‌ساز متوقف نشود، و lookbehindهای با طول متغیر در دستور زبان‌های همراه Lyrics، MT-Syntax، Python، Rust و TOML بازنویسی شده‌اند. قوانین دسترسی به ویژگی و نام‌های مستعار ماژول در JavaScript دوباره درست برجسته می‌شوند.
- **دانلود به‌روزرسانی** — پرونده‌های ۴ مگابایت یا بیشتر اکنون با ۳۲ اتصال موازی HTTP Range و جمع‌بندی پیشرفت دانلود می‌شوند؛ اگر سرور Range را نپذیرد، دانلودر همچنان به تک‌جریان برمی‌گردد.

## نیازمندی‌ها

- Android 7.0 (API 24) یا جدیدتر.
- arm64-v8a، armeabi-v7a یا x86_64.
- قابلیت‌های Root، Shizuku و Dhizuku به دستگاه وابسته‌اند؛ کنترل برنامه و نصب با Dhizuku به Android 8.0+ و راه‌اندازی درست Dhizuku نیاز دارد.

## نصب

1. APK مناسب ABI دستگاه خود را از Releases دانلود کنید.
2. اگر نسخهٔ اصلی Strata نصب است، ابتدا آن را حذف کنید: این فورک با کلید دیگری امضا شده است. پیش از حذف از داده‌ها پشتیبان بگیرید.
3. نصب و باز کنید.

## انتخاب ABI

بستهٔ مناسب دستگاه خود را انتخاب کنید؛ در صورت شک `arm64-v8a` یا `universal` را انتخاب کنید.

| ABI | دستگاه‌ها | دانلود |
|---|---|---|
| `arm64-v8a` | بیشتر گوشی‌های مدرن | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-arm64-v8a.apk) |
| `armeabi-v7a` | گوشی‌های ۳۲ بیتی قدیمی | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-armeabi-v7a.apk) |
| `x86_64` | شبیه‌سازها و Chromebookها | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-x86_64.apk) |
| `universal` | همهٔ ABIها، پروندهٔ بزرگ‌تر | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-universal.apk) |

همهٔ ساخت‌ها یک کلید امضا دارند. دانلودها را با `SHA256SUMS.md` بررسی کنید.

## پیوندها

- [همهٔ نسخه‌ها](https://github.com/disbishxb/Strata/releases)
- [کد منبع](https://github.com/disbishxb/Strata)
- [گزارش مشکل](https://github.com/disbishxb/Strata/issues)
- بر پایهٔ [upstream Strata](https://github.com/CluvexStudio/Strata) · AGPL-3.0

---

<a id="日本語"></a>

# Strata 1.0.1

Strata は無料・オープンソースの Android ファイルマネージャーです。複数ペインの閲覧、アーカイブ、APK / DEX ツール、コードエディター、ネットワークストレージ、暗号化保管庫を備え、広告・アカウント・トラッキングはありません。

このリリースではエディターの構文ハイライトを修正し、アプリ内アップデートのダウンロードを高速化しました。

## 修正と改善

- **HTML と MT 構文ハイライト** — `<script>` ブロックを含む HTML ファイルを開いても、ドキュメント全体のハイライトが失われなくなりました。同梱の JavaScript 文法における Java 専用の文字プロパティは Oniguruma 互換の形式に変換され、ゼロ文字に一致しうる match ルールはトークナイザーが止まらないようスキップされ、Lyrics・MT-Syntax・Python・Rust・TOML の各文法にあるエディターの正規表現エンジンで非対応の可変長後読みが書き換えられました。JavaScript のプロパティアクセスとモジュール別名の規則も再び正しくハイライトされます。
- **アップデートのダウンロード** — 4 MiB 以上のファイルは 32 本の並列 HTTP Range 接続でダウンロードし進捗を集計するようになりました。サーバーが Range に対応しない場合は従来どおり単一ストリームにフォールバックします。

## 動作要件

- Android 7.0（API 24）以上。
- arm64-v8a、armeabi-v7a または x86_64。
- Root・Shizuku・Dhizuku の機能は端末に依存します。Dhizuku によるアプリ制御とインストールには Android 8.0 以上と動作する Dhizuku 環境が必要です。

## インストール

1. Releases から端末の ABI に合う APK をダウンロードします。
2. 上流の Strata がインストールされている場合は先にアンインストールします。このフォークは別の鍵で署名されています。アンインストール前にデータをバックアップしてください。
3. インストールして開きます。

## ABI の選択

端末に合うパッケージを選んでください。不明な場合は `arm64-v8a` または `universal` を選びます。

| ABI | 端末 | ダウンロード |
|---|---|---|
| `arm64-v8a` | 最近のほとんどのスマートフォン | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-arm64-v8a.apk) |
| `armeabi-v7a` | 古い 32 ビットスマートフォン | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-armeabi-v7a.apk) |
| `x86_64` | エミュレーターと Chromebook | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-x86_64.apk) |
| `universal` | すべての ABI、ファイルサイズ大 | [download](https://github.com/disbishxb/Strata/releases/download/{{TAG}}/Strata-v{{VERSION}}-universal.apk) |

ビルドはすべて同じ署名鍵を使用します。ダウンロードは `SHA256SUMS.md` で検証できます。

## リンク

- [すべてのリリース](https://github.com/disbishxb/Strata/releases)
- [ソースコード](https://github.com/disbishxb/Strata)
- [問題を報告](https://github.com/disbishxb/Strata/issues)
- [上流 Strata](https://github.com/CluvexStudio/Strata) をベースにしています · AGPL-3.0

---

