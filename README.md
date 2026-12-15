# GerehSaz — کامپایل APK مستقیماً روی گوشی

این نسخه سورس پروژه را به Kotlin/XML/Gradle تبدیل می‌کند و APK را با Gradle روی همان دستگاه اندرویدی می‌سازد. موتور کامپایل محلی Termux و ابزارهای بومی ARM64 است؛ GitHub Actions یا سرور بیلد در ساخت پروژه‌های شما دخالت ندارند.

## راه‌اندازی یک‌باره

1. **Termux** را از [F-Droid](https://f-droid.org/packages/com.termux/) نصب و یک‌بار باز کنید.
2. در ترمینال Termux اجرا کنید:

```bash
pkg update -y
pkg install -y openjdk-21 android-sdk apksigner d8 zipalign curl unzip
mkdir -p ~/.termux
printf 'allow-external-apps=true\n' > ~/.termux/termux.properties
termux-reload-settings
```

3. در تنظیمات Android، صفحهٔ اطلاعات برنامهٔ گره‌ساز را باز کنید و در «مجوزهای بیشتر» مجوز **Run commands in Termux environment** را فعال کنید.
4. بهتر است برای Termux محدودیت باتری را هم بردارید تا Android هنگام کامپایل طولانی آن را متوقف نکند.

## ساخت APK از داخل گره‌ساز

1. پروژه را باز کنید.
2. به بخش «کامپایل و خروجی APK» بروید.
3. «شروع کامپایل و ساخت» را بزنید.
4. Termux باز می‌شود؛ Gradle، JDK و Android SDK روی CPU و RAM همان گوشی اجرا می‌شوند.
5. پس از ساخت، APK با zipalign و apksigner بومی Termux امضا و بررسی می‌شود و از طریق اتصال محلی 127.0.0.1 به حافظهٔ خصوصی گره‌ساز برمی‌گردد؛ سپس دکمهٔ ذخیرهٔ APK واقعی را بزنید.

**حریم خصوصی:** فایل پروژه فقط از طریق loopback همان دستگاه به Termux منتقل می‌شود. سورس یا APK به GitHub Actions یا سرور بیلد ارسال نمی‌شود. بیلد اول برای نصب ابزارها، دریافت Gradle و کتابخانه‌های Maven به اینترنت نیاز دارد. پس از نصب ابزارها و cache شدن همهٔ وابستگی‌ها، در صورت قطع اینترنت بیلدهای بعدی به‌صورت خودکار با حالت آفلاین Gradle اجرا می‌شوند.

## ابزارهای محلی

- OpenJDK 21
- Gradle 8.9
- Android Gradle Plugin 8.7.3
- Termux android-sdk و AAPT2 بومی Termux
- Termux-native zipalign و apksigner
- Debug keystore محلی در فضای خصوصی Termux

منابع: [RUN_COMMAND Intent](https://github.com/termux/termux-app/wiki/RUN_COMMAND-Intent) و [Termux-Based-Native-Builder](https://github.com/GeoFFerDev/Termux-Based-Native-Builder).
