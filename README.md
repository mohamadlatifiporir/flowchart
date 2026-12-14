# GerehSaz — Android Native App Builder

اپلیکیشن اندرویدی ساخت برنامه Native با طراحی Compose، ویرایشگر رابط کاربری، بلوک‌ها و فلوچارت، اجرای زنده و تولید سورس Kotlin/XML/Gradle.

## خروجی APK از داخل گوشی

در تنظیمات IDE، مخزن GitHub و یک Fine-grained Personal Access Token وارد کنید. توکن باید برای همین مخزن این دسترسی‌ها را داشته باشد:

- Contents: Read and write
- Actions: Read and write
- Metadata: Read-only

سپس وارد یک پروژه شوید و از بخش «ساخت و کد» گزینهٔ «شروع کامپایل و ساخت» را بزنید. اپ، فایل‌های سورس تولیدشده را در شاخه‌ای موقت به مخزن می‌فرستد، Workflow مربوط به GitHub Actions را اجرا می‌کند، منتظر پایان Gradle می‌ماند و Artifact واقعی APK را به گوشی دانلود می‌کند. در پایان دکمهٔ «دریافت APK واقعی و قابل نصب» ظاهر می‌شود.

توکن با کلید غیرقابل‌استخراج Android Keystore رمزگذاری و در DataStore خصوصی اپ ذخیره می‌شود؛ توکن در سورس پروژه، ZIP خروجی یا شاخهٔ موقت قرار نمی‌گیرد. آن را با دیگران به اشتراک نگذارید. برای لغو دسترسی، توکن را از GitHub حذف کنید.

## بیلد خود اپ در GitHub Actions

Workflow فایل `.github/workflows/android-apk.yml` با هر push به شاخهٔ `main` یا اجرای دستی از تب Actions، اپ اصلی را با Gradle کامپایل می‌کند و APK را با نام `android-apk` به‌عنوان Artifact نگه می‌دارد.

برای دانلود بیلد: مخزن را در GitHub باز کنید، به Actions بروید، اجرای موفق `Android APK Build` را انتخاب و فایل `android-apk` را دانلود کنید. ZIP را باز کرده و APK را نصب کنید.

## ساخت محلی

پیش‌نیازها: Android Studio، JDK 17 یا جدیدتر و Android SDK مطابق compileSdk پروژه.

```bash
chmod +x gradlew
./gradlew --no-daemon clean testDebugUnitTest assembleDebug
```

خروجی: `app/build/outputs/apk/debug/app-debug.apk`

بیلد پیش‌فرض Debug است و با کلید Debug خود Gradle امضا می‌شود؛ برای نصب و آزمایش روی گوشی قابل استفاده است. برای انتشار عمومی و به‌روزرسانی کاربران، باید Release را با یک keystore شخصی و امن امضا کنید.

CI build verification trigger.
