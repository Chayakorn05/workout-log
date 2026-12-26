import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp) // KSP ใช้สร้างโค้ดของ Room ให้อัตโนมัติตอน build
}

/*
 * กุญแจ release อ่านจากไฟล์ keystore.properties ที่ root ของโปรเจกต์ (ไม่ขึ้น git)
 * ดูตัวอย่างใน keystore.properties.example · ถ้าไม่มีไฟล์ จะ build release ไม่ได้ แต่ debug/preview ใช้ได้ตามปกติ
 */
val keystoreFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply { if (keystoreFile.exists()) keystoreFile.inputStream().use(::load) }

android {
    namespace = "com.chayakorn.workoutlog"
    // Compose รุ่นนี้ต้อง compile กับ 37.1 ขึ้นไป (ไม่กระทบ targetSdk และ minSdk)
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.chayakorn.workoutlog"
        minSdk = 26
        targetSdk = 36
        versionCode = 33
        versionName = "1.27.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // ใช้ R8 แบบเดียวกับ preview (ทดสอบแล้วว่าทำงานครบ)
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // เวอร์ชันสำหรับติดตั้งลงมือถือก่อนมีกุญแจ release: ย่อโค้ดด้วย R8 (ไฟล์เล็กและเร็วกว่า debug)
        // แต่เซ็นด้วยกุญแจ debug และใช้ applicationId เดิม จึงติดตั้งทับเวอร์ชัน debug ได้โดยข้อมูลไม่หาย
        create("preview") {
            initWith(getByName("debug"))
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            matchingFallbacks += listOf("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // MigrationTest อ่านไฟล์ schema ของแต่ละ version จาก app/schemas
    sourceSets {
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }
    buildFeatures {
        compose = true
        buildConfig = true // ใช้ BuildConfig.VERSION_NAME ในหน้า About
    }
}

// Room export schema ของแต่ละ version ไว้ที่ app/schemas (ควร commit ไว้ ใช้เขียน/ทดสอบ Migration)
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // แอปไม่ได้ใช้ตรงๆ (มากับ Navigation) แต่ room-testing ต้องใช้รุ่นนี้ และเทสต์ใช้รุ่นใหม่กว่าแอปไม่ได้
    constraints {
        implementation(libs.kotlinx.serialization.core)
    }

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
