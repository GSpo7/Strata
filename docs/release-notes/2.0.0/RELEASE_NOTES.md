> [English](#english) · [简体中文](#简体中文) · [Русский](#русский) · [فارسی](#فارسی) · [日本語](#日本語)

---

<a id="english"></a>

# Strata 2.0.0

Strata is a free, open-source Android file manager for power users: multi-pane browsing, archives, APK and DEX tools, a code editor, network storage and an encrypted vault. No ads, no accounts, no tracking.

This release adds the file API, an SO editor, Base64 tools, resumable update downloads and many interface and reliability improvements.

## New features

- **File API** — Settings → File API adds a master switch, system permission checks/jumps (all-files access, display over other apps, background usage, app list access) and per-app policies (ask every time / silently allow / always deny). Apps call `content://<application id>.api` with `ContentResolver.call`, `content call` from ADB/Termux/DSH Go or any compatible client; the default policy shows a request dialog.
- **SO editor** — a read-only ELF browser with overview, sections, symbols, imports, exports and strings. Its interface is only modeled after the MT Manager SO editor (UI imitation only).
- **Base64 tools** — long-press a file to convert it to Base64 with copy and save-as-`.base64` buttons; opening a `.base64` file offers conversion back to the original file. Multi-select conversions use a scrollable dialog and ignore folders.
- **Update downloads** — pause and resume with HTTP Range continuation, cancel removes the downloaded data, old files are removed before a new download, and update installation honours the third-party installer setting (otherwise the system package installer).
- **Drag and drop settings** — choose ask/copy/move when dropping files (default move), adjust the folder-hover confirmation delay, turn long-press dragging off, or restrict dragging to selected items. (contributed by @GSpo7 in #1)
- **Bookmarks** — the add button is now a Select menu with File (ACTION_OPEN_DOCUMENT) and Folder (ACTION_OPEN_DOCUMENT_TREE) choices; SAF tree bookmarks are no longer shown as cloud storage.
- **Update history** — a separate page in Settings; **Feedback** opens a new GitHub issue.
- **Database editor** — rebuilt with filters, paging, schema view, row insertion and an MT-style layout, still supporting restricted folders.
- **Text editor** — scroll bars only react on their thumbs, so editing the last line no longer hits the progress bar.
- **/storage navigation** — virtual `/storage` and `/storage/emulated` listings keep every ancestor reachable without root or Shizuku.
- **Tasks** — copy/move progress is indeterminate, running tasks show a notification with a cancel action, and pressing back twice (or the button) cancels the task.
- **Web file manager** — English, Simplified Chinese, Russian, Persian and Japanese UI with a language picker.
- **Plugins** — `minApp` is required, must be at least 20000 (v2.0.0), and must not exceed the installed version.
- **Donations** — the 9008 appreciation label was changed.
- **Fixes** — deleting files no longer crashes when a file row still references a removed media or APK file; README files now note single-person maintenance and invite collaboration.

## Requirements

- Android 7.0 (API 24) or newer.
- arm64-v8a, armeabi-v7a or x86_64.

---

<a id="简体中文"></a>

# Strata 2.0.0

Strata 是一款免费、开源的 Android 文件管理器，面向高级用户：多窗格浏览、压缩包、APK 与 DEX 工具、代码编辑器、网络存储与加密保险箱。无广告、无账号、无追踪。

本次更新加入文件 API、SO 编辑器、Base64 工具、可断点续传的更新下载，以及多项界面与稳定性改进。

## 新功能

- **文件 API** — 设置中新增文件 API 页，含总开关、系统权限检测与跳转（所有文件访问、显示在其他应用上层、后台策略、应用列表权限）以及按应用策略（每次询问 / 静默允许 / 一律拒绝）。应用可通过 `ContentResolver.call`、ADB/Termux/DSH Go 中的 `content call` 调用 `content://<应用 ID>.api`；默认策略会弹出请求对话框。
- **SO 编辑器** — 只读 ELF 浏览器，提供概览、节区、符号、导入、导出与字符串视图；界面仅仿照 MT 管理器 SO 编辑器的界面。
- **Base64 工具** — 长按文件可转为 Base64，支持复制与另存为 `.base64`；点击 `.base64` 可转换回原文件。多选转换在可滚动弹窗中逐个展示，并忽略目录。
- **更新下载** — 支持暂停/继续（HTTP Range 断点续传），取消会删除已下载数据，重新下载前删除旧文件；安装遵循第三方安装器设置，未设置时交给系统软件包安装程序。
- **文件拖动设置** — 放下文件时可选每次询问/复制/移动（默认移动），可调整拖动到文件夹上的悬停确认时间、关闭长按拖动或仅允许拖动已选项目。（由 @GSpo7 在 #1 贡献）
- **书签** — 添加按钮改为「选择」菜单，包含文件（ACTION_OPEN_DOCUMENT）和目录（ACTION_OPEN_DOCUMENT_TREE）；SAF 目录树书签不再显示为云储存。
- **更新历史** — 设置中新增独立页面；**反馈**入口跳转到 GitHub 新建议题。
- **DB 编辑器** — 重新制作，支持筛选、分页、查看表结构、添加行，并保留受限目录适配。
- **文本编辑器** — 滚动进度条只有在触摸滑块时才响应，编辑最后一行不再误触。
- **/storage 导航** — 为 `/storage` 与 `/storage/emulated` 提供虚拟目录，无 root 或 Shizuku 时也能逐级返回。
- **任务** — 复制/移动进度改为不确定进度，任务运行时显示带取消操作的通知，连续两次返回或点击按钮可取消任务。
- **浏览器界面多语言** — 网页版文件管理器支持英语、简体中文、俄语、波斯语和日语，并可切换语言。
- **插件限制** — `minApp` 改为必填，最低为 20000（v2.0.0），且不得高于已安装版本。
- **赞赏** — 9008 赞赏码文案已更改。
- **修复** — 删除文件后不再因文件行仍引用已删除的媒体或 APK 文件而闪退；各语言 README 增加单人维护与欢迎合作的说明。

## 运行要求

- Android 7.0（API 24）或更高版本。
- arm64-v8a、armeabi-v7a 或 x86_64。

---

<a id="русский"></a>

# Strata 2.0.0

Strata — бесплатный файловый менеджер для Android с открытым исходным кодом: две панели, архивы, инструменты APK и DEX, редактор кода, сетевые хранилища и зашифрованный сейф. Без рекламы, аккаунтов и отслеживания.

В этом выпуске добавлены файловый API, редактор SO, инструменты Base64, загрузка обновлений с продолжением и множество улучшений интерфейса и надёжности.

## Новое

- **Файловый API** — в настройках появился раздел с общим переключателем, проверкой и переходами к системным разрешениям (доступ ко всем файлам, поверх других приложений, фоновая работа, список приложений) и политиками для каждого приложения (спрашивать каждый раз / разрешить без вопросов / всегда запрещать). Приложения вызывают `content://<id приложения>.api` через `ContentResolver.call`, `content call` в ADB/Termux/DSH Go или совместимый клиент; по умолчанию показывается диалог запроса.
- **Редактор SO** — просмотр ELF (обзор, секции, символы, импорт, экспорт, строки) только для чтения. Интерфейс лишь имитирует редактор SO в MT Manager.
- **Base64** — долгое нажатие на файл преобразует его в Base64 с копированием и сохранением в `.base64`; открытие `.base64` предлагает обратное преобразование. Для нескольких файлов используется прокручиваемый диалог, папки пропускаются.
- **Загрузка обновлений** — пауза и продолжение через HTTP Range, отмена удаляет загруженные данные, перед новой загрузкой удаляются старые файлы; установка учитывает настройку стороннего установщика (иначе — системный установщик).
- **Настройки перетаскивания** — действие при отпускании (спрашивать/копировать/переместить, по умолчанию переместить), задержка подтверждения при наведении на папку, отключение перетаскивания удержанием и режим «только выделенные элементы». (вклад: @GSpo7, #1)
- **Закладки** — кнопка добавления стала меню «Выбрать» с пунктами «Файл» (ACTION_OPEN_DOCUMENT) и «Папка» (ACTION_OPEN_DOCUMENT_TREE); SAF-закладки больше не отображаются как облачные хранилища.
- **История обновлений** — отдельная страница настроек; **Отзыв** открывает создание issue на GitHub.
- **Редактор БД** — переработан: фильтры, постраничная загрузка, схема таблицы, добавление строк и раскладка в духе MT; поддержка ограниченных папок сохранена.
- **Текстовый редактор** — полосы прокрутки реагируют только на бегунок, поэтому последняя строка больше не задевает прогресс-бар.
- **Навигация /storage** — виртуальные каталоги `/storage` и `/storage/emulated` позволяют подниматься без root и Shizuku.
- **Задачи** — прогресс копирования/перемещения неопределённый, выполняемая задача показывает уведомление с отменой, двойное нажатие «Назад» или кнопка отменяет задачу.
- **Веб-менеджер** — интерфейс на английском, китайском, русском, персидском и японском с выбором языка.
- **Плагины** — `minApp` обязателен, не ниже 20000 (v2.0.0) и не выше установленной версии.
- **Пожертвования** — изменена подпись для 9008.
- **Исправления** — удаление файлов больше не вызывает падение, если строка ещё ссылается на удалённый медиафайл или APK; README отмечен как поддерживаемый одним человеком.

---

<a id="فارسی"></a>

# Strata 2.0.0

Strata یک مدیر فایل رایگان و متن‌باز اندروید است: چند پنل، آرشیوها، ابزارهای APK و DEX، ویرایشگر کد، فضای ذخیره‌سازی شبکه‌ای و گاوصندوق رمزنگاری‌شده. بدون تبلیغات، حساب یا ردیابی.

این نسخه API فایل، ویرایشگر SO، ابزارهای Base64، دانلود قابل‌ادامهٔ به‌روزرسانی و بهبودهای متعدد رابط و پایداری را اضافه می‌کند.

## ویژگی‌های جدید

- **API فایل** — در تنظیمات با کلید اصلی، بررسی و رفتن به مجوزهای سیستم (دسترسی همهٔ فایل‌ها، نمایش روی برنامه‌های دیگر، کار پس‌زمینه، فهرست برنامه‌ها) و سیاست هر برنامه (هر بار بپرس / بی‌صدا اجازه بده / همیشه رد کن). برنامه‌ها از `ContentResolver.call` یا `content call` در ADB/Termux/DSH Go به `content://<شناسهٔ برنامه>.api` فراخوانی می‌کنند؛ سیاست پیش‌فرض پنجرهٔ درخواست را نمایش می‌دهد.
- **ویرایشگر SO** — مرور فقط‌خواندنی ELF با نمای کلی، بخش‌ها، نمادها، واردات، صادرات و رشته‌ها. رابط فقط از ویرایشگر SO در MT Manager تقلید کرده است.
- **Base64** — با نگه‌داشتن فایل می‌توان آن را به Base64 تبدیل و کپی یا با پسوند `.base64` ذخیره کرد؛ باز کردن `.base64` تبدیل به فایل اصلی را پیشنهاد می‌دهد. تبدیل چند فایل در پنجره‌ای قابل‌پیمایش است و پوشه‌ها نادیده گرفته می‌شوند.
- **دانلود به‌روزرسانی** — توقف و ادامه با HTTP Range، لغو داده‌های دانلودشده را حذف می‌کند، فایل‌های قدیمی پیش از دانلود جدید پاک می‌شوند و نصب تنظیم نصب‌کنندهٔ شخص ثالث را رعایت می‌کند.
- **تنظیمات کشیدن و رها کردن** — انتخاب پرسیدن/کپی/انتقال (پیش‌فرض انتقال)، تنظیم زمان تأیید هنگام نگه‌داشتن روی پوشه، خاموش‌کردن کشیدن با نگه‌داشتن و محدودکردن کشیدن به موارد انتخاب‌شده. (مشارکت از @GSpo7 در #1)
- **نشانک‌ها** — دکمهٔ افزودن به منوی «انتخاب» با گزینه‌های «فایل» (ACTION_OPEN_DOCUMENT) و «پوشه» (ACTION_OPEN_DOCUMENT_TREE) تبدیل شد؛ نشانک‌های درخت SAF دیگر به‌عنوان فضای ابری نمایش داده نمی‌شوند.
- **تاریخچهٔ به‌روزرسانی** — صفحه‌ای جداگانه در تنظیمات؛ **بازخورد** یک issue جدید در GitHub باز می‌کند.
- **ویرایشگر پایگاه‌داده** — بازسازی‌شده با پالایه، صفحه‌بندی، نمایش ساختار جدول، افزودن سطر و چیدمانی شبیه MT، با پشتیبانی پوشه‌های محدود.
- **ویرایشگر متن** — نوارهای پیمایش فقط روی دستگیره واکنش می‌دهند تا نوشتن در سطر آخر نوار پیشرفت را لمس نکند.
- **مسیر /storage** — فهرست‌های مجازی `/storage` و `/storage/emulated` بدون root یا Shizuku امکان بازگشت مرحله‌به‌مرحله را می‌دهند.
- **کارها** — پیشرفت کپی/انتقال نامعین است، کار در حال اجرا اعلان با دکمهٔ لغو نشان می‌دهد و دو بار زدن بازگشت یا دکمه کار را لغو می‌کند.
- **مدیر فایل وب** — رابط به انگلیسی، چینی ساده، روسی، فارسی و ژاپنی با انتخاب زبان.
- **افزونه‌ها** — `minApp` اجباری است، حداقل 20000 (v2.0.0) و نباید از نسخهٔ نصب‌شده بیشتر باشد.
- **قدردانی** — برچسب 9008 تغییر کرد.
- **رفع مشکل** — حذف فایل دیگر وقتی ردیفی به فایل رسانه/APK حذف‌شده اشاره دارد باعث کرش نمی‌شود؛ READMEها نگهداری تک‌نفره و دعوت به همکاری را ذکر می‌کنند.

---

<a id="日本語"></a>

# Strata 2.0.0

ストラタは Android 向けの無料オープンソースファイルマネージャーです。2 ペイン、アーカイブ、APK/DEX ツール、コードエディタ、ネットワークストレージ、暗号化保管庫を備え、広告・アカウント・追跡はありません。

このリリースではファイル API、SO エディタ、Base64 ツール、再開可能な更新ダウンロード、各種 UI・信頼性の改善を追加しました。

## 新機能

- **ファイル API** — 設定にファイル API ページを追加。全体スイッチ、システム権限の確認と移動（全ファイルアクセス、他のアプリの上に表示、バックグラウンド動作、アプリ一覧）、アプリごとのポリシー（毎回確認 / 通知なしで許可 / 常に拒否）。`ContentResolver.call` や ADB・Termux・DSH Go の `content call` から `content://<アプリ ID>.api` を呼び出せます。既定ポリシーでは要求ダイアログを表示します。
- **SO エディタ** — 概要・セクション・シンボル・インポート・エクスポート・文字列を表示する読み取り専用 ELF ビューアー。インターフェースだけ MT Manager の SO エディタを模倣しています。
- **Base64 ツール** — ファイルを長押しして Base64 に変換し、コピーや `.base64` として保存が可能。`.base64` を開くと元ファイルへの変換ボタンが表示されます。複数選択時はスクロール可能なダイアログに一覧表示し、フォルダーは無視します。
- **更新ダウンロード** — HTTP Range で一時停止・再開、キャンセルでダウンロード済みデータを削除、新しいダウンロード前に旧ファイルを削除。インストールはサードパーティインストーラー設定に従い、未設定ならシステムのインストーラーを使用します。
- **ドラッグ＆ドロップ設定** — ドロップ時の動作（毎回確認/コピー/移動、既定は移動）、フォルダーホバー時の確認時間、長押しドラッグの無効化、選択項目のみドラッグを設定できます。（@GSpo7 が #1 で貢献）
- **ブックマーク** — 追加ボタンを「選択」メニューに変更し、ファイル（ACTION_OPEN_DOCUMENT）とフォルダー（ACTION_OPEN_DOCUMENT_TREE）を選べます。SAF のツリーブックマークはクラウドストレージとして表示されなくなりました。
- **更新履歴** — 設定に独立したページを追加。**フィードバック**は GitHub の新しい issue を開きます。
- **データベースエディター** — フィルター、ページング、テーブル構造表示、行追加を備えて再実装し、制限フォルダーにも対応。
- **テキストエディター** — スクロールバーはつまみ上でのみ反応するため、最終行の編集で進行バーに触れなくなりました。
- **/storage ナビゲーション** — `/storage` と `/storage/emulated` の仮想一覧により root や Shizuku なしでも上位へ移動できます。
- **タスク** — コピー/移動の進捗を不確定表示にし、実行中のタスクはキャンセル操作付き通知を表示。戻るを 2 回押すかボタンでタスクをキャンセルできます。
- **Web ファイルマネージャー** — 英語・簡体字中国語・ロシア語・ペルシャ語・日本語の UI と言語選択。
- **プラグイン** — `minApp` を必須にし、20000（v2.0.0）以上かつインストール済みバージョン以下に制限。
- **寄付** — 9008 の表示文言を変更。
- **修正** — 削除済みのメディア/APK をファイル行が参照していても削除時にクラッシュしなくなりました。README に単独メンテナンスと協力歓迎を記載しました。
