> [English](#english) · [简体中文](#简体中文) · [Русский](#русский) · [فارسی](#فارسی) · [日本語](#日本語)

---

<a id="english"></a>

# Strata 2.1.0

Strata is a free, open-source Android file manager for power users: multi-pane browsing, archives, APK and DEX tools, a code editor, network storage and an encrypted vault. No ads, no accounts, no tracking.

This release adds system-share receiving and share-sheet shortcuts, raw APK icon extraction, a contributor wall on the About page, and smoother file list scrolling.

## New features

- **Receive system shares** — a new "Locate file" entry opens Strata from another app's share sheet (for example QQ) and jumps straight to the shared file's folder; `SEND` / `SEND_MULTIPLE` `EXTRA_STREAM` payloads are received, and `content://` URIs such as QQ's FileProvider paths are resolved.
- **Share-sheet shortcuts** — the image viewer, video player, music player, text editor, Markdown preview and PDF reader each register as an open-with target, forming a dropdown next to "Locate file" in the system resolver (inspired by MT Manager).
- **Contributors on the About page** — a honeycomb contributor wall at the bottom of Settings → About; drag, pinch-zoom, tap an avatar for details and open the GitHub profile. Avatars and the roster ship in the app with no network access. Ported from Duck-Detector.
- **Raw APK icons** — extracting an APK icon now reads the original bitmap inside the package instead of letting the system render it, so there are no rounded corners or masks.

## Improvements

- **Scroll smoothness** — file list and grid items no longer animate their placement, so fast scrolling stays smooth; drag, flash and reveal behaviour is unchanged.

## Fixes

- Sharing a file from QQ to Strata now jumps to the file's folder instead of doing nothing.
- APK, image and video icons/previews inside restricted folders such as `/sdcard/Android/data` now load and open or share correctly; restricted directory listings through root/Shizuku now use a single `stat` call, so large folders like `/data/data` load much faster.

## Thanks

- The contributor wall's design and implementation are based on the Duck-Detector project. Many thanks.

## Requirements

- Android 7.0 (API 24) or newer.
- arm64-v8a, armeabi-v7a or x86_64.

---

<a id="简体中文"></a>

# Strata 2.1.0

Strata 是一款免费、开源的 Android 文件管理器，面向高级用户：多窗格浏览、压缩包、APK 与 DEX 工具、代码编辑器、网络存储与加密保险箱。无广告、无账号、无追踪。

本次更新带来系统分享接收与快捷入口、APK 原始图标提取、关于页贡献者头像墙，并让文件列表滚动更流畅。

## 新功能

- **接收系统分享** — 新增「定位所在位置」入口，从其他应用（如 QQ）分享文件后，可直接打开层韵并跳到该文件所在目录；同时接收 `SEND` / `SEND_MULTIPLE` 的 `EXTRA_STREAM`，并能解析 QQ FileProvider 等 `content://` 路径。
- **分享面板快捷入口** — 图片查看器、视频播放器、音乐播放器、文本编辑器、Markdown 预览与 PDF 阅读器各自注册为打开方式，在系统选择器里与「定位所在位置」组成下拉选项（参考 MT 管理器）。
- **关于页贡献者** — 设置 → 关于底部新增蜂巢式贡献者头像墙，可拖动、双指缩放、点击查看贡献者详情并跳转 GitHub 主页；头像与名单随应用打包，不访问网络。界面移植自鸭子检测（Duck-Detector）。
- **APK 原始图标** — 提取 APK 图标时直接读取包内的原始位图，不再经过系统渲染，因此不会出现圆角或遮罩。

## 改进

- **滚动流畅度** — 文件列表与网格移除条目的放置动画，快速滚动更流畅；拖拽、闪烁与定位行为不变。

## 修复

- 修复 QQ 分享文件到层韵时无法跳转到文件所在目录的问题。
- 修复受限目录（如 `/sdcard/Android/data`）中的 APK、图片与视频图标/预览图无法加载及点击打开、分享失败的问题；通过 root/Shizuku 列出受限目录改用单次 `stat`，`/data/data` 等大目录加载明显加快。

## 致谢

- 贡献者头像墙的设计与实现参考了鸭子检测（Duck-Detector）项目，特此致谢。

## 运行要求

- Android 7.0（API 24）或更高版本。
- arm64-v8a、armeabi-v7a 或 x86_64。

---

<a id="русский"></a>

# Strata 2.1.0

Strata — бесплатный открытый файловый менеджер для Android для продвинутых пользователей: несколько панелей, архивы, инструменты APK и DEX, редактор кода, сетевое хранилище и зашифрованное хранилище. Без рекламы, аккаунтов и отслеживания.

В этом выпуске: приём файлов из системного меню «Поделиться» и быстрые пункты в нём, извлечение исходных значков APK, стена участников на странице «О программе» и более плавная прокрутка списков.

## Новое

- **Приём системных «Поделиться»** — новый пункт «Найти файл» открывает Strata из меню другого приложения (например, QQ) и сразу переходит к папке файла; поддерживаются `SEND` / `SEND_MULTIPLE` с `EXTRA_STREAM` и пути `content://` вроде FileProvider в QQ.
- **Быстрые пункты в меню «Поделиться»** — просмотрщик изображений, видеоплеер, музыкальный плеер, текстовый редактор, предпросмотр Markdown и PDF-читалка регистрируются как способы открытия и образуют выпадающий список рядом с «Найти файл» (по образцу MT Manager).
- **Участники на странице «О программе»** — сотовая стена аватаров внизу раздела «Настройки → О программе»: перетаскивание, масштабирование двумя пальцами, нажатие для подробностей и переход в профиль GitHub. Аватары и список встроены в приложение, без доступа к сети. Портировано из Duck-Detector.
- **Исходные значки APK** — при извлечении значка APK читается исходный растровый файл внутри пакета, без системного рендеринга, поэтому нет скруглений и масок.

## Улучшения

- **Плавность прокрутки** — у элементов списков и сеток убрана анимация размещения, быстрая прокрутка стала плавнее; перетаскивание, подсветка и переходы не изменены.

## Исправления

- Исправлено: после «Поделиться» файлом из QQ в Strata переход к папке файла не выполнялся.
- Исправлено: значки и миниатюры APK, изображений и видео в ограниченных папках (например, `/sdcard/Android/data`) теперь загружаются и корректно открываются и отправляются; перечисление ограниченных папок через root/Shizuku теперь использует один вызов `stat`, поэтому большие папки вроде `/data/data` открываются значительно быстрее.

## Благодарности

- Дизайн и реализация стены участников основаны на проекте Duck-Detector. Большое спасибо.

## Требования

- Android 7.0 (API 24) или новее.
- arm64-v8a, armeabi-v7a или x86_64.

---

<a id="فارسی"></a>

# Strata 2.1.0

Strata یک مدیر فایل رایگان و متن‌باز اندروید است: چند پنل، آرشیوها، ابزارهای APK و DEX، ویرایشگر کد، فضای ذخیره‌سازی شبکه‌ای و گاوصندوق رمزنگاری‌شده. بدون تبلیغات، حساب یا ردیابی.

این نسخه دریافت اشتراک سیستم و میان‌برهای صفحهٔ اشتراک، استخراج نماد اصلی APK، دیوار مشارکت‌کنندگان در صفحهٔ «درباره» و پیمایش روان‌تر فهرست فایل‌ها را اضافه می‌کند.

## ویژگی‌های جدید

- **دریافت اشتراک سیستم** — گزینهٔ تازهٔ «یافتن فایل» برنامه را از منوی اشتراک برنامه‌های دیگر (مثلاً QQ) باز می‌کند و مستقیماً به پوشهٔ فایل می‌رود؛ `SEND` / `SEND_MULTIPLE` با `EXTRA_STREAM` و مسیرهای `content://` مانند FileProvider در QQ پشتیبانی می‌شوند.
- **میان‌برهای صفحهٔ اشتراک** — نمایشگر تصویر، پخش‌کنندهٔ ویدیو، پخش‌کنندهٔ موسیقی، ویرایشگر متن، پیش‌نمایش Markdown و خوانندهٔ PDF هرکدام به‌عنوان گزینهٔ «باز کردن با» ثبت می‌شوند و کنار «یافتن فایل» فهرست کشویی می‌سازند (به الگوی MT Manager).
- **مشارکت‌کنندگان در صفحهٔ «درباره»** — دیوار لانه‌زنبوری آواتارها در پایین «تنظیمات ← درباره»: کشیدن، بزرگ‌نمایی با دو انگشت، ضربه برای جزئیات و باز کردن صفحهٔ GitHub. آواتارها و فهرست همراه برنامه‌اند و به شبکه دسترسی ندارند. برگرفته از Duck-Detector.
- **نماد اصلی APK** — هنگام استخراج نماد APK، تصویر اصلی درون بسته خوانده می‌شود و از رندر سیستم استفاده نمی‌شود، بنابراین گوشه‌های گرد یا ماسک ندارد.

## بهبودها

- **روانی پیمایش** — انیمیشن جای‌گیری از آیتم‌های فهرست و شبکه حذف شد و پیمایش سریع روان‌تر است؛ کشیدن، برجسته‌سازی و انتقال تغییری نکرده‌اند.

## رفع مشکل

- اشتراک فایل از QQ به Strata دیگر بی‌اثر نیست و به پوشهٔ فایل می‌رود.
- نمادها و پیش‌نمایش‌های APK، تصویر و ویدیو در پوشه‌های محدود (مانند `/sdcard/Android/data`) اکنون درست بارگذاری و باز یا اشتراک‌گذاری می‌شوند؛ فهرست پوشه‌های محدود از طریق root/Shizuku اکنون با یک فرمان `stat` انجام می‌شود و پوشه‌های بزرگی مانند `/data/data` بسیار سریع‌تر بارگذاری می‌شوند.

## قدردانی

- طراحی و پیاده‌سازی دیوار مشارکت‌کنندگان بر پایهٔ پروژهٔ Duck-Detector است. سپاس فراوان.

## نیازمندی‌ها

- Android 7.0 (API 24) یا جدیدتر.
- arm64-v8a، armeabi-v7a یا x86_64.

---

<a id="日本語"></a>

# Strata 2.1.0

ストラタは Android 向けの無料オープンソースファイルマネージャーです。2 ペイン、アーカイブ、APK/DEX ツール、コードエディタ、ネットワークストレージ、暗号化保管庫を備え、広告・アカウント・追跡はありません。

このリリースでは、システムの共有の受け取りと共有シートのショートカット、APK の元のアイコン抽出、About ページの貢献者ウォール、ファイル一覧のなめらかなスクロールを追加しました。

## 新機能

- **システム共有の受け取り** — 新しい「ファイルの場所を表示」入口で、他のアプリ（QQ など）の共有からストラタを開き、そのファイルのフォルダーへ直接移動します。`SEND` / `SEND_MULTIPLE` の `EXTRA_STREAM` を受け取り、QQ の FileProvider などの `content://` パスも解決します。
- **共有シートのショートカット** — 画像ビューアー、ビデオプレーヤー、音楽プレーヤー、テキストエディター、Markdown プレビュー、PDF リーダーをそれぞれ「開く方法」として登録し、システムの選択画面で「ファイルの場所を表示」と並ぶドロップダウンを形成します（MT マネージャーを参考）。
- **About ページの貢献者** — 設定 → このアプリについて の下部に蜂の巣状のアバターウォールを追加。ドラッグ、ピンチズーム、タップで詳細を表示し GitHub プロフィールを開けます。アバターと一覧はアプリに同梱され、ネットワークにアクセスしません。Duck-Detector から移植。
- **APK の元のアイコン** — APK アイコンの抽出時にパッケージ内の元のビットマップを直接読み取るため、システムの描画による角丸やマスクが付きません。

## 改善

- **スクロールの滑らかさ** — ファイル一覧とグリッドの項目から配置アニメーションを外し、高速スクロールが滑らかになりました。ドラッグ、フラッシュ、位置表示の動作は変わりません。

## 修正

- QQ からファイルを共有してストラタを選んでもファイルのフォルダーに移動しない問題を修正しました。
- 制限フォルダー（`/sdcard/Android/data` など）内の APK・画像・動画のアイコンとプレビューが読み込まれず、開く・共有が失敗する問題を修正しました。root/Shizuku 経由の制限フォルダー一覧は `stat` の単一呼び出しに変更され、`/data/data` のような大規模フォルダーの読み込みが大幅に速くなりました。

## 謝辞

- 貢献者ウォールのデザインと実装は Duck-Detector プロジェクトを参考にしています。心より感謝します。

## 動作要件

- Android 7.0（API 24）以上。
- arm64-v8a、armeabi-v7a、x86_64。
