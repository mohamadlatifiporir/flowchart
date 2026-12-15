# GerehSaz — کامپایل APK مستقیماً روی گوشی

این نسخه سورس پروژه را به Kotlin/XML/Gradle تبدیل می‌کند و APK را با Gradle روی خود دستگاه اندرویدی می‌سازد. موتور کامپایل محلی Termux و ابزارهای بومی ARM64 است؛ GitHub Actions یا سرور بیلد در ساخت پروژه‌های شما دخالت ندارند.

## راه‌اندازی یک‌باره

1. **Termux** را از [F-Droid](https://f-droid.org/packages/com.termux/) نصب و یک‌بار باز کنید.
2. در ترمینال Termux اجرا کنید:

```bash
pkg update -y
pkg install -y openjdk-21 android-sdk curl unzip
mkdir -p ~/.termux
printf 'allow-external-apps=true\n' > ~/.termux/termux.properties
termux-reload-settings
```

3. در تنظیمات Android، صفحهٔ اطلاعات برنامهٔ گره‌ساز را باز کنید و در «مجوزهای بیشتر» مجوز **Run commands in Termux environment** را فعال کنید.

## ساخت APK از داخل گره‌ساز

1. پروژه را باز کنید.
2. به بخش «کامپایل و خروجی APK» بروید.
3. «شروع کامپایل و ساخت» را بزنید.
4. Termux باز می‌شود؛ Gradle، JDK و Android SDK روی CPU و RAM همان گوشی اجرا می‌شوند.
5. پس از ساخت موفق، APK از طریق اتصال محلی `127.0.0.1` به حافظهٔ خصوصی گره‌ساز برمی‌گردد؛ سپس دکمهٔ ذخیرهٔ APK واقعی را بزنید.

**حریم خصوصی:** فایل پروژه فقط از طریق loopback همان دستگاه به Termux منتقل می‌شود. سورس یا APK به GitHub Actions یا سرور بیلد ارسال نمی‌شود. دانلود اولیهٔ ابزارها، Gradle و کتابخانه‌های Maven اینترنت می‌خواهد؛ پس از cache شدن وابستگی‌ها، بیلدهای بعدی می‌توانند با وابستگی‌های ذخیره‌شده آفلاین اجرا شوند.

ابزارها: OpenJDK 21، Gradle 8.9، Android Gradle Plugin 8.7.3، Termux `android-sdk` و AAPT2 بومی Termux. خروجی پیش‌فرض Debug و با debug keystore محلی Gradle امضا می‌شود.
