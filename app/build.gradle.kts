plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "ir.romanism.reader"
    compileSdk = 36
    compileSdkExtension = 19

    defaultConfig {
        applicationId = "ir.romanism.reader"
        minSdk = 28
        targetSdk = 36
        versionCode = 21
        versionName = "1.4.15"
    }

    // امضای ریلیز فقط وقتی فعال می‌شود که فایل کی‌استور از طریق پراپرتی‌های
    // Gradle داده شده باشد (مثلاً از سکرت‌های گیت‌هاب اکشن). بدون آن، بیلد
    // ریلیز بدون امضا ساخته می‌شود تا امضای اشتباه جای امضای اصلی را نگیرد.
    // کی‌استور هرگز داخل ریپو نیست؛ همان یک کی‌استور برای همه‌ی نسخه‌ها
    // استفاده می‌شود تا آپدیت سر جایش نصب شود.
    signingConfigs {
        val keystorePath = properties["RELEASE_KEYSTORE_FILE"] as String?
        val keystoreFile = keystorePath?.let { File(it) }
        if (keystoreFile != null && keystoreFile.exists()) {
            create("release") {
                storeFile = keystoreFile
                storePassword = properties["RELEASE_KEYSTORE_PASSWORD"] as String?
                keyAlias = properties["RELEASE_KEY_ALIAS"] as String?
                keyPassword = properties["RELEASE_KEY_PASSWORD"] as String?
            }
        }
    }

    buildTypes {
        // کوچک‌سازی (R8) موقتاً خاموش است: نسخه‌ی ۱٫۴ موقع باز شدن کرش
        // می‌کرد و مظنون اصلی حذف‌شدن چیزی لازم موقع کوچک‌سازی است.
        // وقتی علت دقیق پیدا شد، با قوانین نگه‌دارنده‌ی کامل برمی‌گردد.
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let {
                signingConfig = it
            }
        }
    }

    packaging {
        jniLibs {
            keepDebugSymbols.add("**/*.so")
        }
    }

    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation("com.google.android.material:material:1.13.0")
    implementation("org.json:json:20240303")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // ریدر قوی PDF جتپک (زوم/اسکرول روان، جست‌وجوی متن، انتخاب و کپی متن)
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.fragment:fragment-ktx:1.8.9")
    implementation("androidx.pdf:pdf-viewer-fragment:1.0.0-beta01")
    implementation("androidx.pdf:pdf-ink:1.0.0-beta01")
}
