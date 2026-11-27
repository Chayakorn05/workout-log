// ไฟล์ build ระดับโปรเจกต์: ประกาศ plugin ที่ใช้ แต่ยังไม่ apply (apply ใน app/build.gradle.kts)
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
