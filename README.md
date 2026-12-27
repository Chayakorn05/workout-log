# Workout Log 🏋️ — Science-Based Workout Tracker

[![CI](https://github.com/Chayakorn05/workout-log/actions/workflows/ci.yml/badge.svg)](https://github.com/Chayakorn05/workout-log/actions/workflows/ci.yml)

แอป Android บันทึกการฝึกเวทเทรนนิ่งตามหลักวิทยาศาสตร์การกีฬา: บันทึกน้ำหนัก × ครั้ง × RIR ทุกเซ็ต
แนะนำการเพิ่มน้ำหนักแบบ Double Progression อัตโนมัติ ทำงานออฟไลน์ 100% · ใช้มือเดียวได้ · โหมดมืดเป็นค่าเริ่มต้น

## สถานะ
เวอร์ชันปัจจุบัน: **1.28.0** (27 ธ.ค. 2026)

| เฟส | งาน | สถานะ |
|---|---|---|
| 1 | ฐานข้อมูลใหม่ · ข้อมูลตั้งต้น 14 ท่า · สูตรคำนวณ + unit test | ✅ |
| 2 | โครงแอป: ธีมมืด, Bottom Nav 4 แท็บ, Home, About | ✅ |
| 3 | Active Workout (บันทึกเซ็ต, Rest Timer เบื้องหลัง) + Workout Summary | ✅ |
| 4 | Routines & Exercise Manager, History | ✅ |
| 5 | Analytics (กราฟ e1RM, Effective Sets รายสัปดาห์) | ✅ |
| – | เตรียมใช้งานจริง: ค่าที่กรอกไม่หาย + Migration ฐานข้อมูล | ✅ |
| – | Release v1.1.0 (กุญแจของเจ้าของ + ไอคอนแอป) | ✅ |
| – | สลับตารางฝึกอัตโนมัติ A/B + ฐานข้อมูล v4 (v1.4.0) | ✅ |
| – | ตัวช่วย Warm-up + คำนวณแผ่นน้ำหนัก (v1.5.0) | ✅ |
| – | Patch v1.1.1 (ความเสถียร + แก้บั๊ก UX + คุณภาพโค้ด) | ✅ |
| – | Feature v1.2.0 (Backup/Restore JSON, แก้ไขเซ็ตย้อนหลัง, กู้คืนท่า, กลุ่มกล้ามเนื้อรอง) | ✅ |
| – | หน้า Home แบบใหม่และหน้าซ้อมแบบกระชับ (v1.6.0) | ✅ |
| – | Widget หน้าจอหลัก "รอบซ้อมถัดไป" (v1.13.0) | ✅ |
| – | บันทึกคาร์ดิโอและแคลอรีที่เผาผลาญ (v1.15.0) | ✅ |
| – | สำรองข้อมูลอัตโนมัติ (v1.17.0) | ✅ |
| – | เป้าน้ำหนักต่อท่า สรุปรายเดือน และสัดส่วนร่างกาย (v1.24.0) | ✅ |
| – | กรองประวัติตามท่าหรือตาราง และส่งออก CSV (v1.25.0) | ✅ |
| – | ไฟล์สำรองเล็กลง และกู้คืนประวัติหลายปีได้ (v1.26.0) | ✅ |
| – | อัปเดต library และรองรับ Android 16 (v1.27.0) | ✅ |
| – | อ่านชัด เข้าใจถูก: เติม RIR ที่ลืม และบอกช่วงที่ยังไม่จบในกราฟ (v1.28.0) | ✅ |

รายละเอียดแต่ละเฟส: [docs/PROGRESS.md](docs/PROGRESS.md) · แผนพัฒนาต่อ: [docs/ROADMAP.md](docs/ROADMAP.md) · แผนปรับปรุง: [docs/IMPROVEMENT_PLAN.md](docs/IMPROVEMENT_PLAN.md)

ภาพจาก v1.3.0 – v1.10.0:

<img src="docs/screenshots/subpage-session-detail.png" width="200"> <img src="docs/screenshots/subpage-exercise-library.png" width="200"> <img src="docs/screenshots/subpage-routine-editor.png" width="200"> <img src="docs/screenshots/subpage-settings.png" width="200"> <img src="docs/screenshots/v1100-home-deload.png" width="200"> <img src="docs/screenshots/v1100-workout-deload.png" width="200"> <img src="docs/screenshots/v190-home-bodyweight.png" width="200"> <img src="docs/screenshots/v190-analytics-bodyweight.png" width="200"> <img src="docs/screenshots/v180-analytics-strength.png" width="200"> <img src="docs/screenshots/v180-analytics-muscles.png" width="200"> <img src="docs/screenshots/v170-focus.png" width="200"> <img src="docs/screenshots/v170-rest-ring.png" width="200"> <img src="docs/screenshots/v170-summary-pr.png" width="200"> <img src="docs/screenshots/v160-home-bento.png" width="200"> <img src="docs/screenshots/v160-workout-compact.png" width="200"> <img src="docs/screenshots/v160-routines.png" width="200"> <img src="docs/screenshots/v160-history.png" width="200"> <img src="docs/screenshots/v150-weekly-volume.png" width="200"> <img src="docs/screenshots/v150-personal-records.png" width="200"> <img src="docs/screenshots/v150-warmup-helper.png" width="200"> <img src="docs/screenshots/v150-warmup-rows.png" width="200"> <img src="docs/screenshots/v140-home-rotation.png" width="200"> <img src="docs/screenshots/v140-routines-rotation.png" width="200"> <img src="docs/screenshots/v130-home.png" width="200"> <img src="docs/screenshots/v130-workout.png" width="200"> <img src="docs/screenshots/v130-rir-picker.png" width="200"> <img src="docs/screenshots/v130-summary.png" width="200">
<img src="docs/screenshots/v130-e1rm.png" width="200"> <img src="docs/screenshots/v130-weekly-sets.png" width="200"> <img src="docs/screenshots/v130-history.png" width="200"> <img src="docs/screenshots/v130-calendar.png" width="200">

เวอร์ชันก่อนหน้า:

<img src="docs/screenshots/phase2-home.png" width="200"> <img src="docs/screenshots/phase3-workout.png" width="200"> <img src="docs/screenshots/phase3-rest-timer.png" width="200"> <img src="docs/screenshots/phase3-summary.png" width="200">
<img src="docs/screenshots/phase4-routine-editor.png" width="200"> <img src="docs/screenshots/phase4-exercise-library.png" width="200"> <img src="docs/screenshots/phase4-session-detail.png" width="200">
<img src="docs/screenshots/phase5-e1rm.png" width="200"> <img src="docs/screenshots/phase5-weekly-sets.png" width="200">

## Tech stack
| ส่วน | ใช้อะไร |
|---|---|
| ภาษา | Kotlin |
| UI | Jetpack Compose + Material 3 |
| ฐานข้อมูล | Room (SQLite ในเครื่อง) |
| สถาปัตยกรรม | ViewModel + Flow (MVVM) |
| เทสต์ | JUnit 4: unit test 326 ข้อ (`app/src/test`) และ instrumented test 41 ข้อ (`app/src/androidTest`) |

## โครงสร้างโค้ด
```
app/src/main/java/com/chayakorn/workoutlog/
├── MainActivity.kt
├── ui/
│   ├── theme/Theme.kt        # ธีมมืด, ตัวอักษร, ขนาดมาตรฐาน
│   ├── navigation/           # Bottom Nav 4 แท็บ + routes
│   ├── home/                 # หน้า Home + HomeViewModel
│   ├── workout/              # หน้า Active Workout (ตารางเซ็ต, Rest Timer bar)
│   ├── summary/              # หน้า Workout Summary
│   ├── routines/             # แท็บ Routines + หน้าแก้ไขตาราง
│   ├── exercises/            # คลังท่า + หน้าสร้าง/แก้ไขท่า
│   ├── history/              # แท็บ History + รายละเอียดรอบซ้อม
│   ├── analytics/            # แท็บ Analytics + กราฟ (Compose Canvas)
│   ├── about/                # หน้า About + สำรอง/กู้คืนข้อมูล JSON
│   └── common/               # ส่วนที่ใช้ร่วมกัน (ช่องตัวเลข, กล่องยืนยัน, วันที่ภาษาไทย)
├── timer/                    # Rest Timer: alarm + การแจ้งเตือน (ทำงานตอนล็อกจอ)
├── data/                     # ฐานข้อมูล
│   ├── Entities.kt           # Exercise, Routine, RoutineExercise, WorkoutSession, SetLog, SetDraft
│   ├── MuscleGroup.kt        # กลุ่มกล้ามเนื้อ (ใช้นับ Effective Sets)
│   ├── Relations.kt          # ผลลัพธ์ query แบบ join
│   ├── ExerciseDao.kt        # คลังท่า
│   ├── RoutineDao.kt         # ตารางฝึก
│   ├── SessionDao.kt         # รอบการซ้อม + เซ็ต
│   ├── BackupDao.kt          # อ่าน/เขียน 5 ตารางหลักสำหรับสำรองข้อมูล
│   ├── BackupManager.kt      # Export/Restore ภายใต้ transaction เดียว
│   ├── SeedData.kt           # ตาราง "Full Body (Science-Based)" 14 ท่า
│   ├── DraftStore.kt         # บันทึกค่าที่กรอกค้างระหว่างซ้อม (ตามลำดับ ไม่หายเมื่อกด back)
│   ├── Converters.kt
│   └── AppDatabase.kt
└── domain/                   # ตรรกะล้วน ไม่ขึ้นกับ Android (เทสต์ง่าย)
    ├── BackupCodec.kt        # แปลงและตรวจไฟล์สำรอง JSON (pure Kotlin)
    ├── WorkoutMath.kt        # e1RM (Epley), Volume, Effective Sets
    ├── DoubleProgression.kt  # แนะนำเพิ่ม/คงน้ำหนัก
    ├── ProgressionAlerts.kt  # รายการท่าพร้อมเพิ่มน้ำหนัก (หน้า Home)
    ├── PersonalRecords.kt    # หา New PR
    ├── SetRows.kt            # ตรวจค่าที่กรอก, ป้าย W/1/2, จับคู่ Previous
    ├── RestTimerState.kt     # คำนวณเวลาพักที่เหลือ / ±15 วิ
    ├── SessionSummary.kt     # สรุปผลหลังจบคาบ
    ├── RoutineEditing.kt     # ตรวจค่าเป้าหมาย, เรียงลำดับท่า
    ├── ExerciseForm.kt       # ตรวจค่าฟอร์มท่า
    ├── HistoryGrouping.kt    # จัดกลุ่มประวัติตามเดือน
    ├── Analytics.kt          # จุดกราฟ e1RM, Effective Sets ต่อกลุ่มกล้ามเนื้อ
    ├── ChartScale.kt         # เส้นกริดแกนกราฟ
    ├── DraftRestore.kt       # กู้คืนแถวที่กรอกค้างไว้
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
1. เปิดโฟลเดอร์นี้ด้วย Android Studio (รุ่นที่รองรับ AGP 9.5) แล้วรอ Gradle sync · ต้องมี JDK 17 และ Android SDK 37.1
2. กด Run ▶ บน emulator หรือมือถือ (Android 8.0 / API 26 ขึ้นไป)

หรือจาก PowerShell:
```powershell
.\gradlew.bat assembleDebug
```

**เวอร์ชัน release สำหรับใช้งานจริง** (เซ็นด้วยกุญแจของเจ้าของโปรเจกต์ ต้องมีไฟล์ `keystore.properties` ตามตัวอย่างใน `keystore.properties.example`) ไฟล์อยู่ที่ `app/build/outputs/apk/release/app-release.apk`:
```powershell
.\gradlew.bat assembleRelease
```
ออกเวอร์ชันใหม่ทุกครั้งให้เพิ่ม `versionCode` ใน `app/build.gradle.kts` ก่อน build

ไฟล์ทดลอง preview (ย่อโค้ดด้วย R8 ประมาณ 1.4 MB · เซ็นด้วยกุญแจ debug จึงติดตั้งทับเวอร์ชัน debug ได้โดยข้อมูลไม่หาย) อยู่ที่ `app/build/outputs/apk/preview/app-preview.apk`:
```powershell
.\gradlew.bat assemblePreview
```
> ยังไม่ใช่ release จริง: ก่อนใช้งานระยะยาวหรือแจกคนอื่น ควรสร้างกุญแจ release ของตัวเอง (เปลี่ยนกุญแจภายหลังต้องถอนแอปเก่า = ข้อมูลหาย)
```powershell
.\gradlew.bat testDebugUnitTest
```

**CI บน GitHub** (`.github/workflows/ci.yml`): ทุก push / Pull Request เข้า `main` จะรัน unit test + lint + build debug APK อัตโนมัติ พร้อมเทสต์ฐานข้อมูลและ migration บน emulator (Android API 26 และ 36) ดูผลที่แท็บ Actions ของ repo (รายงานเทสต์และ APK เก็บเป็น artifact 14 วัน) · release ยัง build ในเครื่องเพราะกุญแจไม่ได้อยู่บน GitHub

ทดสอบ Migration ของฐานข้อมูล (ต้องเปิด emulator หรือต่อมือถือ · เทสต์จะถอนแอปออกหลังรันเสร็จ):
```powershell
.\gradlew.bat connectedDebugAndroidTest
```
