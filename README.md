# Workout Log 🏋️ — Science-Based Workout Tracker

แอป Android บันทึกการฝึกเวทเทรนนิ่งตามหลักวิทยาศาสตร์การกีฬา: บันทึกน้ำหนัก × ครั้ง × RIR ทุกเซ็ต
แนะนำการเพิ่มน้ำหนักแบบ Double Progression อัตโนมัติ ทำงานออฟไลน์ 100% · ใช้มือเดียวได้ · โหมดมืดเป็นค่าเริ่มต้น

## สถานะ
| เฟส | งาน | สถานะ |
|---|---|---|
| 1 | ฐานข้อมูลใหม่ · ข้อมูลตั้งต้น 14 ท่า · สูตรคำนวณ + unit test | ✅ |
| 2 | โครงแอป: ธีมมืด, Bottom Nav 4 แท็บ, Home, About | ⬜ |
| 3 | Active Workout (บันทึกเซ็ต, Rest Timer เบื้องหลัง) + Workout Summary | ⬜ |
| 4 | Routines & Exercise Manager, History | ⬜ |
| 5 | Analytics (กราฟ e1RM, Effective Sets รายสัปดาห์) | ⬜ |

ตอนนี้หน้าจอยังเป็นหน้าชั่วคราวที่แสดงตารางฝึกตั้งต้นเท่านั้น

## Tech stack
| ส่วน | ใช้อะไร |
|---|---|
| ภาษา | Kotlin |
| UI | Jetpack Compose + Material 3 |
| ฐานข้อมูล | Room (SQLite ในเครื่อง) |
| สถาปัตยกรรม | ViewModel + Flow (MVVM) |
| เทสต์ | JUnit 4 (`app/src/test`) |

## โครงสร้างโค้ด
```
app/src/main/java/com/chayakorn/workoutlog/
├── MainActivity.kt
├── data/                     # ฐานข้อมูล
│   ├── Entities.kt           # Exercise, Routine, RoutineExercise, WorkoutSession, SetLog
│   ├── MuscleGroup.kt        # กลุ่มกล้ามเนื้อ (ใช้นับ Effective Sets)
│   ├── Relations.kt          # ผลลัพธ์ query แบบ join
│   ├── ExerciseDao.kt        # คลังท่า
│   ├── RoutineDao.kt         # ตารางฝึก
│   ├── SessionDao.kt         # รอบการซ้อม + เซ็ต
│   ├── SeedData.kt           # ตาราง "Full Body (Science-Based)" 14 ท่า
│   ├── Converters.kt
│   └── AppDatabase.kt
└── domain/                   # ตรรกะล้วน ไม่ขึ้นกับ Android (เทสต์ง่าย)
    ├── WorkoutMath.kt        # e1RM (Epley), Volume, Effective Sets
    ├── DoubleProgression.kt  # แนะนำเพิ่ม/คงน้ำหนัก
    ├── PersonalRecords.kt    # หา New PR
    ├── Format.kt             # แสดงผลตัวเลข / Ghost Text
    └── Weeks.kt              # ช่วงสัปดาห์ (เริ่มวันจันทร์)
```

### ความสัมพันธ์ของข้อมูล
```
แม่แบบ (แก้ได้)                         ประวัติจริง (ไม่ถูกกระทบเมื่อแก้แม่แบบ)
Routine 1──* RoutineExercise *──1 Exercise 1──* SetLog *──1 WorkoutSession
```
ข้อตกลงที่ requirement ไม่ได้ระบุ ดูใน [docs/DECISIONS.md](docs/DECISIONS.md)

## วิธีรัน
1. เปิดโฟลเดอร์นี้ด้วย Android Studio แล้วรอ Gradle sync
2. กด Run ▶ บน emulator หรือมือถือ (Android 8.0 / API 26 ขึ้นไป)

หรือจาก PowerShell:
```powershell
.\gradlew.bat assembleDebug
```
```powershell
.\gradlew.bat testDebugUnitTest
```
