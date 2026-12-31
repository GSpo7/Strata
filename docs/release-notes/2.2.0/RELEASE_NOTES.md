> [English](#English) · [简体中文](#简体中文) · [Русский](#Русский) · [فارسی](#فارسی) · [日本語](#日本語)

---

<a id="English"></a>

# Strata 2.2.0

Strata is a free, open-source Android file manager for power users: multi-pane browsing, archives, APK and DEX tools, a code editor, network storage and an encrypted vault. No ads, no accounts, no tracking.

## New features

- FFmpeg tools for media long-press menus and the selection toolbar: conversion, compression, trimming, audio extraction, mute, GIF, frame extraction, speed, rotate/flip, volume, concatenation, media info and custom arguments; hidden by default and configurable from the toolbar settings.
- CHM reader with a table of contents, a dedicated CHM icon, and page/title encoding detection (UTF-8, GBK and other charsets); CHM files also appear in the long-press "View content"/"Extract" actions and can be browsed in the archive viewer.
- Plugin packages can bundle an icon, preview images and preview videos; `.strp` files show the bundled icon in file lists.
- File API authorization appears as an overlay card above other apps and returns to the calling app; API app permissions gain a name/package search box, plus a vendor-only "background pop-up" permission entry on ROMs that need it.
- GSHZ (`.gshz`) compression, browsing and extraction; synced DSHZ library updates and removed the retired `.tar.dshz` support.
- The contributor roster and avatars are refreshed automatically by the push-triggered build workflow.
- APK icon extraction adds WEBP and ZIP options.
- SO editor gains a dynamic linking page and global search, parsing DT_NEEDED, SONAME, RPATH/RUNPATH and related entries.

## Improvements

- File list and archive loading overlays use the Material 3 shape-morph loader with a fading scrim.
- Video playback shows an ongoing notification; music and video playback request notification permission.
- Update history shows only real change sections per release (new features, improvements, fixes, behavior changes), keeping v1.0.0's Highlights; the update history entry icon was replaced.
- Cancelling an unfinished task shows a "cancelling" state; moves can also be cancelled.
- In three-pane mode, extracting to the other pane from the archive previewer targets the middle pane.
- Archive viewer compression/extraction tasks support hiding to background, notifications, the task sidebar and cancellation.

## Fixes

- The authorization dialog now appears above other apps and returns to the calling app.
- Fixed edge cases in plugin preview and media preview.

## Requirements

- Android 7.0 (API 24) or newer.
- arm64-v8a, armeabi-v7a or x86_64; the FFmpeg tools support arm64-v8a and x86_64 only.

---

<a id="简体中文"></a>

# Strata 2.2.0

Strata 是一款免费、开源的 Android 文件管理器，面向高级用户：多窗格浏览、压缩包、APK 与 DEX 工具、代码编辑器、网络存储与加密保险箱。无广告、无账号、无追踪。

## 新功能

- 媒体文件长按菜单与选择工具栏新增 FFmpeg 工具：格式转换、压缩、裁剪、提取音频、静音、GIF、抽帧、变速、旋转/翻转、音量、拼接、媒体信息与自定义命令；默认收纳在隐藏区，可在工具栏设置中移出。
- CHM 阅读器：支持目录和专用图标，并按页面/标题内容识别编码（UTF-8、GBK 等）；CHM 文件也可从长按菜单的“查看内容”“解压”以及压缩预览器中浏览和解压。
- 插件包支持内置图标以及预览图、预览视频；文件列表会显示插件内置图标。
- 文件 API 授权可在其它应用上方弹出确认卡片，回答后自动回到调用应用；API 应用权限页支持按应用名或包名搜索，并只在需要的国产 ROM 上显示“后台弹出界面”权限入口。
- 新增 GSHZ（.gshz）压缩与浏览/解压支持；同步 DSHZ 库更新并移除已取消的 .tar.dshz 支持。
- 贡献者名单与头像改由 push 触发的构建工作流自动刷新。
- 提供 APK 图标提取为 WEBP 或 ZIP 的选项。
- SO 编辑器新增动态链接信息页与全局搜索，并解析 DT_NEEDED、SONAME、RPATH/RUNPATH 等字段。

## 改进

- 文件列表和归档加载覆盖层改用 Material 3 形变加载动画，遮罩淡入淡出。
- 播放视频时显示持续通知；播放音乐与视频时请求通知权限。
- 更新历史只显示各版本真正的更新内容（新功能、改进、修复、行为变化等），v1.0.0 的“亮点”也会保留；更新历史入口图标已更换。
- 取消未完成的任务时，任务显示为“正在取消任务”；移动文件/目录也可以取消。
- 三窗格模式下，左右窗格在压缩预览器中“解压到另一窗格”会解压到中间窗格。
- 归档查看器的压缩/解压任务支持隐藏到后台、发送任务通知、在任务侧边栏显示与取消。

## 修复

- 修复授权询问弹窗无法覆盖其他应用、回答后跳回 Strata 的问题。
- 修复插件预览弹层和媒体预览在部分情况下异常的问题。

## 运行要求

- Android 7.0（API 24）或更高版本。
- arm64-v8a、armeabi-v7a 或 x86_64；FFmpeg 工具仅支持 arm64-v8a 与 x86_64。

---

<a id="Русский"></a>

# Strata 2.2.0

Strata — бесплатный файловый менеджер с открытым исходным кодом для Android: несколько панелей, архивы, инструменты APK и DEX, редактор кода, сетевое хранилище и шифрованное хранилище. Без рекламы, аккаунтов и слежки.

## Новое

- Инструменты FFmpeg в меню длительного нажатия для медиафайлов и панели выбора: конвертация, сжатие, обрезка, извлечение звука, отключение звука, GIF, кадры, скорость, поворот/отражение, громкость, склейка, сведения о медиа и свои аргументы; по умолчанию скрыты в настройках панели.
- Читалка CHM с оглавлением, отдельной иконкой и определением кодировки страниц/заголовков (UTF-8, GBK и другие); файлы CHM также доступны в действиях долгого нажатия «Просмотр содержимого»/«Извлечь» и в просмотрщике архивов.
- Плагины могут содержать значок, превью-изображения и видео; в списке файлов показывается значок `.strp`.
- Окно авторизации API показывается поверх других приложений и возвращает в вызывающее приложение; поиск приложений по имени и пакету и пункт «фоновое всплывающее окно» только на нужных прошивках.
- Поддержка GSHZ (`.gshz`): сжатие, просмотр и распаковка; синхронизирована библиотека DSHZ, удалена устаревшая поддержка `.tar.dshz`.
- Список участников и аватары обновляются автоматически в рабочем процессе сборки по push.
- Извлечение значков APK в WEBP и ZIP.
- В редакторе SO появились страница динамической компоновки и глобальный поиск (DT_NEEDED, SONAME, RPATH/RUNPATH).

## Улучшения

- Загрузочные оверлеи используют анимацию Material 3 с плавным затемнением.
- Видео показывает постоянное уведомление; музыка и видео запрашивают разрешение на уведомления.
- История обновлений показывает только реальные разделы изменений (сохранены «Главное» для v1.0.0); значок входа заменён.
- Отмена незавершённой задачи показывает состояние отмены; перемещение тоже можно отменить.
- В трёхпанельном режиме распаковка «в другую панель» попадает в среднюю панель.
- Задачи архиватора поддерживают скрытие в фон, уведомления, боковую панель задач и отмену.

## Исправления

- Диалог авторизации теперь отображается поверх других приложений и возвращает в вызывающее приложение.
- Исправлены крайние случаи предпросмотра плагинов и медиа.

## Требования

- Android 7.0 (API 24) или новее.
- arm64-v8a, armeabi-v7a или x86_64; инструменты FFmpeg только для arm64-v8a и x86_64.

---

<a id="فارسی"></a>

# Strata 2.2.0

Strata یک مدیر فایل رایگان و متن‌باز برای اندروید است: مرور چندپنجره‌ای، آرشیوها، ابزارهای APK و DEX، ویرایشگر کد، ذخیره‌سازی شبکه و گاوصندوق رمزگذاری‌شده. بدون تبلیغات، حساب یا ردیابی.

## ویژگی‌های جدید

- ابزارهای FFmpeg در منوی نگه‌داشتن فایل‌های رسانه و نوار انتخاب: تبدیل قالب، فشرده‌سازی، برش، استخراج صدا، بی‌صدا کردن، GIF، استخراج فریم، سرعت، چرخش/آینه، صدا، ادغام، اطلاعات رسانه و آرگومان‌های سفارشی؛ به‌طور پیش‌فرض پنهان است.
- خوانندهٔ CHM با فهرست مطالب، نماد اختصاصی و تشخیص کدگذاری صفحه/عنوان (UTF-8، GBK و غیره)؛ فایل‌های CHM در گزینه‌های فشار طولانی «مشاهدهٔ محتوا»/«استخراج» و در نمایشگر آرشیو نیز قابل مرور و استخراج هستند.
- بستهٔ افزونه می‌تواند نماد، تصاویر و ویدیوی پیش‌نمایش داشته باشد؛ فایل‌های `.strp` نماد داخلی را نشان می‌دهند.
- پنجرهٔ مجوز API روی برنامه‌های دیگر نمایش داده می‌شود و به برنامهٔ فراخوان برمی‌گردد؛ جستجوی برنامه‌ها و گزینهٔ «پنجرهٔ بازشوی پس‌زمینه» فقط در ROMهای نیازمند.
- پشتیبانی GSHZ (`.gshz`) برای ساخت، مرور و استخراج؛ همگام‌سازی کتابخانهٔ DSHZ و حذف پشتیبانی منسوخ `.tar.dshz`.
- فهرست و تصاویر مشارکت‌کنندگان در جریان ساخت با push به‌روز می‌شود.
- استخراج نماد APK به WEBP و ZIP.
- ویرایشگر SO دارای صفحهٔ پیوند پویا و جستجوی سراسری است (DT_NEEDED، SONAME، RPATH/RUNPATH).

## بهبودها

- پوشش بارگذاری با انیمیشن Material 3 و محو شدن پرده.
- پخش ویدیو اعلان پایدار نشان می‌دهد؛ موسیقی و ویدیو اجازهٔ اعلان می‌خواهند.
- تاریخچهٔ به‌روزرسانی فقط بخش‌های واقعی تغییرات را نشان می‌دهد (بخش «نکات اصلی» نسخهٔ 1.0.0 حفظ شده)؛ نماد ورودی تغییر کرد.
- لغو کار ناتمام حالت «در حال لغو» را نشان می‌دهد؛ جابه‌جایی فایل هم قابل لغو است.
- در حالت سه‌پنجره‌ای، استخراج به پنجرهٔ دیگر به پنجرهٔ میانی می‌رود.
- کارهای آرشیو از پنهان‌سازی در پس‌زمینه، اعلان، نوار وظایف و لغو پشتیبانی می‌کنند.

## اصلاحات

- پنجرهٔ مجوز حالا روی برنامه‌های دیگر نمایش داده می‌شود و به برنامهٔ فراخوان بازمی‌گردد.
- موارد لبه‌ای پیش‌نمایش افزونه و رسانه رفع شد.

## نیازمندی‌ها

- Android 7.0 (API 24) یا بالاتر.
- arm64-v8a، armeabi-v7a یا x86_64؛ ابزار FFmpeg فقط arm64-v8a و x86_64.

---

<a id="日本語"></a>

# Strata 2.2.0

Strata は無料のオープンソース Android ファイルマネージャーです。マルチペイン、アーカイブ、APK・DEX ツール、コードエディター、ネットワークストレージ、暗号化 Vault を備えています。広告・アカウント・追跡はありません。

## 新機能

- メディアファイルの長押しメニューと選択ツールバーに FFmpeg ツールを追加：形式変換、圧縮、トリム、音声抽出、ミュート、GIF、フレーム抽出、速度、回転/反転、音量、連結、メディア情報、カスタム引数。既定では非表示でツールバー設定から表示できます。
- 目次と専用アイコンを備えた CHM リーダー。ページやタイトルの文字コード（UTF-8、GBK など）を判定します。CHM ファイルは長押しの「内容を表示」「展開」とアーカイブビューアからも閲覧・展開できます。
- プラグインパッケージにアイコン、プレビュー画像、プレビュー動画を内蔵可能。ファイル一覧の `.strp` は内蔵アイコンを表示します。
- API の認可ダイアログが他アプリの上に表示され、応答後に呼び出し元へ戻ります。アプリ名・パッケージ検索と、必要な ROM にのみ表示される「バックグラウンドポップアップ」権限を追加。
- GSHZ（`.gshz`）の圧縮・閲覧・展開に対応。DSHZ ライブラリを同期し、廃止された `.tar.dshz` 対応を削除。
- コントリビューター一覧とアバターを push ビルドワークフローで自動更新。
- APK アイコンの WEBP・ZIP 抽出を追加。
- SO エディターに動的リンク情報ページと全体検索を追加（DT_NEEDED、SONAME、RPATH/RUNPATH）。

## 改善

- 読み込みオーバーレイを Material 3 の形状モーフアニメーションとフェードに変更。
- 動画再生中に常駐通知を表示し、音楽・動画の再生時に通知権限を要求。
- 更新履歴は実際の変更セクションのみ表示（v1.0.0 の「主な新機能」は保持）。入口アイコンも変更。
- 未完了タスクのキャンセル時に「キャンセル中」を表示。移動もキャンセル可能に。
- 3 ペインでは「他のペインへ展開」が中央ペインに展開されます。
- アーカイブ表示の圧縮・展開タスクがバックグラウンド非表示、通知、タスクサイドバー、キャンセルに対応。

## 修正

- 認可ダイアログが他アプリの上に表示され、呼び出し元へ戻るよう修正。
- プラグインとメディアのプレビューの境界ケースを修正。

## 動作要件

- Android 7.0（API 24）以上。
- arm64-v8a、armeabi-v7a、x86_64。FFmpeg ツールは arm64-v8a と x86_64 のみ対応。

---
