package com.example.model

object PluginCatalog {
    val allPlugins: List<PluginDef> = listOf(
        PluginDef(
            id = "plugin_okhttp",
            name = "OkHttp Network Client",
            version = "4.12.0",
            author = "Square",
            descriptionFa = "اجرای درخواست‌های سریع HTTP GET/POST، مدیریت Timeout و هدرهای شبکه",
            gradleDependency = "com.squareup.okhttp3:okhttp:4.12.0",
            permissions = listOf("android.permission.INTERNET"),
            installed = true,
            compatibleMinSdk = 21
        ),
        PluginDef(
            id = "plugin_sqlite",
            name = "SQLite & Local Vault",
            version = "2.7.0",
            author = "GerehSaz Core",
            descriptionFa = "ذخیره‌سازی پایدار جدول‌ها، کوئری‌های SQL و تنظیمات کلید-مقدار",
            gradleDependency = "",
            installed = true,
            compatibleMinSdk = 21
        ),
        PluginDef(
            id = "plugin_coil",
            name = "Coil Image Loader",
            version = "2.7.0",
            author = "Coil Contributors",
            descriptionFa = "بارگذاری کش‌شده تصاویر از اینترنت و منابع محلی در ImageView",
            gradleDependency = "io.coil-kt:coil:2.7.0",
            permissions = listOf("android.permission.INTERNET"),
            compatibleMinSdk = 21
        ),
        PluginDef(
            id = "plugin_lottie",
            name = "Lottie Vector Animations",
            version = "6.5.2",
            author = "Airbnb",
            descriptionFa = "پخش انیمیشن‌های برداری JSON در صفحات اپلیکیشن",
            gradleDependency = "com.airbnb.android:lottie:6.5.2",
            compatibleMinSdk = 21
        ),
        PluginDef(
            id = "plugin_retrofit",
            name = "Retrofit REST API",
            version = "2.11.0",
            author = "Square",
            descriptionFa = "تبدیل خودکار سرویس‌های REST و JSON به مدل‌های کاتلین",
            gradleDependency = "com.squareup.retrofit2:retrofit:2.11.0",
            permissions = listOf("android.permission.INTERNET"),
            compatibleMinSdk = 21
        ),
        PluginDef(
            id = "plugin_location",
            name = "Play Services Location",
            version = "21.3.0",
            author = "Google",
            descriptionFa = "دریافت موقعیت مکانی GPS با مجوز کاربر و مصرف بهینه باتری",
            gradleDependency = "com.google.android.gms:play-services-location:21.3.0",
            permissions = listOf("android.permission.ACCESS_COARSE_LOCATION"),
            compatibleMinSdk = 21
        )
    )
}
