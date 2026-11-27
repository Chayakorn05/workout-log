# Workout Log 🏋️

แอป Android สำหรับบันทึกการออกกำลังกาย: เพิ่มท่า แล้วบันทึกแต่ละเซ็ตว่าใช้ **น้ำหนักเท่าไร** และ **กี่ครั้ง**

## ฟีเจอร์ (v0.1)
- เพิ่ม / ลบท่าออกกำลังกาย (กันชื่อซ้ำ)
- บันทึกเซ็ต: น้ำหนัก (kg) + จำนวนครั้ง พร้อมวันเวลาอัตโนมัติ
- ดูประวัติเซ็ตของแต่ละท่า (ล่าสุดอยู่บน) และลบเซ็ตที่กรอกผิด
- ข้อมูลเก็บในเครื่อง (ไม่ต้องใช้อินเทอร์เน็ต)

## Tech stack
| ส่วน | ใช้อะไร |
|---|---|
| ภาษา | Kotlin |
| UI | Jetpack Compose + Material 3 |
| ฐานข้อมูล | Room (SQLite ในเครื่อง) |
| สถาปัตยกรรม | ViewModel + Flow (MVVM แบบง่าย) |

## โครงสร้างโค้ด
```
app/src/main/java/com/chayakorn/workoutlog/
├── MainActivity.kt          # จุดเริ่มแอป + สลับหน้า
├── data/
│   ├── Exercise.kt          # ตาราง exercises (ท่า)
│   ├── WorkoutSet.kt        # ตาราง workout_sets (เซ็ต: น้ำหนัก, จำนวนครั้ง)
│   ├── WorkoutDao.kt        # คำสั่ง SQL
│   └── AppDatabase.kt       # สร้างฐานข้อมูล
└── ui/
    ├── WorkoutViewModel.kt  # ตัวกลางระหว่าง UI กับฐานข้อมูล + ตรวจค่าที่กรอก
    ├── ExerciseListScreen.kt   # หน้ารายการท่า
    └── ExerciseDetailScreen.kt # หน้าบันทึกเซ็ต + ประวัติ
```

### ความสัมพันธ์ของข้อมูล
```
Exercise (1) ──── (หลาย) WorkoutSet
  id, name           id, exerciseId, weightKg, reps, performedAt
```
ลบท่า → เซ็ตของท่านั้นถูกลบตาม (Foreign Key `CASCADE`)

## วิธีรัน
1. เปิดโฟลเดอร์นี้ด้วย Android Studio แล้วรอ Gradle sync
2. กด Run ▶ บน emulator หรือมือถือ (Android 8.0 / API 26 ขึ้นไป)

หรือ build จาก PowerShell:
```powershell
.\gradlew.bat assembleDebug
```

## ไอเดียต่อยอด
- [ ] จัดกลุ่มเซ็ตเป็น "วันที่เล่น" (Workout session)
- [ ] กราฟความคืบหน้าน้ำหนักต่อท่า
- [ ] แสดง Personal Record (PR) และ volume (น้ำหนัก × ครั้ง)
- [ ] Unit test สำหรับ `parseSetInput` และ DAO
