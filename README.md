# IJK Socials Android

پروژه اندروید ساده برای نمایش https://socials.ijk.ir/ در WebView.

## ساخت APK بدون Android Studio
1. وارد GitHub شو و یک مخزن جدید (New repository) بساز.
2. نام مخزن را `ijk-socials-android` بگذار و آن را روی **Public** قرار بده.
3. فایل ZIP پروژه را در گوشی یا کامپیوتر استخراج کن.
4. در صفحه مخزن GitHub، گزینه **Add file > Upload files** را بزن.
5. تمام فایل‌ها و پوشه‌های داخل پوشه `IJKSocialsAndroid` را انتخاب و بارگذاری کن؛ خود فایل ZIP را به‌تنهایی بارگذاری نکن.
6. روی **Commit changes** بزن و صبر کن تا workflow اجرا شود.
7. وارد زبانه **Actions** شو و اجرای **Build Android APK** را باز کن.
8. پس از سبز شدن وضعیت اجرا، پایین صفحه در بخش **Artifacts** فایل `IJK-Socials-debug-apk` را دانلود کن.
9. ZIP دانلودشده را استخراج کن؛ فایل `app-debug.apk` همان اپلیکیشن قابل نصب است.

اگر workflow خودکار اجرا نشد: Actions > Build Android APK > Run workflow.

این APK نسخه debug برای نصب و آزمایش است، نه نسخه release امضاشده برای انتشار عمومی.
