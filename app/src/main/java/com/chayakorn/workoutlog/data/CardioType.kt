package com.chayakorn.workoutlog.data

/** ประเภทกิจกรรมคาร์ดิโอ */
enum class CardioType(val displayName: String) {
    TREADMILL("ลู่วิ่ง"),
    WALK("เดิน"),
    RUN("วิ่ง"),
    BIKE("จักรยาน"),
    ELLIPTICAL("Elliptical"),
    ROWING("กรรเชียงบก"),
    STAIRS("เดินขึ้นบันได"),
    OTHER("อื่นๆ"),
}

/** ระดับความหนักของคาร์ดิโอ (ใช้เลือกค่า MET) */
enum class CardioIntensity(val displayName: String) {
    LIGHT("เบา"),
    MODERATE("ปานกลาง"),
    HARD("หนัก"),
}
