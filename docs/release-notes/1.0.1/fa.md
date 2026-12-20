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
