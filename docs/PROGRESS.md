# บันทึกความคืบหน้า

แผนทั้งหมด 5 เฟส · แต่ละเฟส build ได้และ commit แยกกัน

| เฟส | งาน | สถานะ |
|---|---|---|
| 1 | ฐานข้อมูลใหม่ · ข้อมูลตั้งต้น 14 ท่า · สูตรคำนวณ + unit test | ✅ เสร็จ |
| 2 | โครงแอป: ธีมมืด, Bottom Nav 4 แท็บ (navigation-compose), Home, About | ✅ เสร็จ |
| 3 | Active Workout (ตารางเซ็ต, Ghost Text, ปุ่ม RIR, สั่น, กันจอดับ, Rest Timer แบบ exact alarm + แจ้งเตือน) + Workout Summary | ✅ เสร็จ |
| 4 | Routines & Exercise Manager (แก้/เรียงท่า, คลังท่า), History | ✅ เสร็จ |
| 5 | Analytics (กราฟ e1RM รายท่า, Effective Sets รายสัปดาห์ต่อกลุ่มกล้ามเนื้อ) | ✅ เสร็จ |

| หลังเฟส | เตรียมใช้งานจริง: ค่าที่กรอกไม่หาย + Migration ของฐานข้อมูล | ✅ เสร็จ |

| release | เวอร์ชัน release เซ็นด้วยกุญแจของเจ้าของ + ไอคอนแอป (v1.1.0) | ✅ เสร็จ |
| patch | ปรับปรุงความเสถียร + แก้บั๊ก UX + คุณภาพโค้ด รอบที่ 1 (v1.1.1) | ✅ เสร็จ |
| feature | ฟีเจอร์ใช้งานระยะยาว: Backup/Restore, แก้ไขเซ็ตย้อนหลัง, กู้คืนท่า, secondaryGroup, DAO tests (v1.2.0) | ✅ เสร็จ |
| ui | ปรับโฉม UI ตาม docs/UI_POLISH_PLAN.md เฟส A–C (v1.3.0) | ✅ เสร็จ |
| feature | สลับตารางฝึกอัตโนมัติ (A/B rotation) + ฐานข้อมูล v4 (v1.4.0) | ✅ เสร็จ |
| ci | GitHub Actions: unit test + lint + build debug ทุก push/PR | ✅ เสร็จ |

---

## CI บน GitHub (2026-12-04)
- `.github/workflows/ci.yml` รันเมื่อ push / Pull Request เข้า `main` และกดรันเองได้ (workflow_dispatch)
- ขั้นตอน: JDK 17 (temurin) → cache Gradle → `testDebugUnitTest` → `lintDebug` → `assembleDebug` → อัปโหลดรายงานเทสต์/lint และ `app-debug.apk` เป็น artifact (เก็บ 14 วัน)
- push ใหม่ยกเลิกรอบเก่าที่ยังไม่เสร็จของ branch เดียวกัน · สิทธิ์ของ workflow อ่านอย่างเดียว (`contents: read`)
- ไม่รัน instrumented test (ต้องใช้ emulator ช้าและเปลือง) และไม่ build release (กุญแจไม่อยู่บน GitHub) → ยังรันในเครื่องตามเดิม


## สลับตารางฝึกอัตโนมัติ v1.4.0 (2026-12-04)
- **ฐานข้อมูล v4:** เพิ่มคอลัมน์ `routines.rotationOrder` (null = ไม่อยู่ในรอบ) ผ่าน `AutoMigration(3 → 4)` ข้อมูลเดิมอยู่ครบ · DAO ใหม่ `observeRotation`, `setRotation`, `observeLastFinishedRoutineId`
- **ตรรกะ** `domain/RoutineRotation.next`: ตารางถัดไป = ตัวถัดจากตารางของรอบที่จบล่าสุด (วนกลับตัวแรก) · ไม่มีประวัติหรือตารางล่าสุดไม่อยู่ในรอบ = ตัวแรก · รอบมีไม่ถึง 2 ตาราง = ใช้ตารางหลักแบบเดิม
- **Home:** การ์ดแสดงตารางถัดไป ป้าย "รอบสลับ" และลำดับ A → B · ปุ่ม "เปลี่ยนตาราง" เลือกตารางอื่นเฉพาะการเริ่มครั้งนี้ (ไม่บันทึก) · การซ้อมต่อรอบค้างทำงานเหมือนเดิม
- **Routines:** ส่วน "รอบการสลับตาราง" เพิ่ม/เอาออก/เลื่อนลำดับ · การ์ดตารางมีป้าย "รอบ A/B…" · ลบตารางในรอบแล้วลำดับที่เหลือเรียงใหม่
- **สำรองข้อมูล JSON:** เก็บ `rotationOrder` · ไฟล์สำรองเก่าที่ไม่มีฟิลด์นี้นำเข้าได้ · ลำดับซ้ำ/ติดลบถูกปรับเป็น 1..n
- **ทดสอบ:** unit test 89 เคส (เพิ่ม `RoutineRotationTest` 7 เคส + เคสสำรองข้อมูล) · lint 0 error · instrumented test บน emulator ผ่าน 8/8 รวม `migrate3To4_keepsDataAndSetsRotationOrderNull` และ `DaoAndDraftStoreTest` (เคลียร์หนี้ทดสอบของ 1.2.0)
- **ทดสอบ release บน emulator (2026-12-04):** ติดตั้ง release 1.3.0 → บันทึกรอบ Full Body → ติดตั้ง release 1.4.0 ทับ → ประวัติ/streak อยู่ครบ (migration v3 → v4 บนข้อมูลจริง) · สร้างตาราง "Upper Day" แล้วใส่ Full Body (A) + Upper Day (B) เข้ารอบ → Home เลือก B ถูก → ซ้อม B จบ → Home กลับเป็น A · "เปลี่ยนตาราง" เลือก B ชั่วคราวได้ (ป้าย "เปลี่ยนเฉพาะรอบนี้") แล้วยกเลิกรอบ → กลับเป็น A ตามลำดับ · ไม่มี crash · ภาพ `docs/screenshots/v140-*.png`
- release 1.4.0 (versionCode 11) เซ็นด้วยกุญแจเดิม อัปโหลด `WorkoutLog-1.4.0-release.apk` ขึ้น Google Drive แล้ว
- ระหว่างทดสอบ: สคริปต์แตะปุ่มเดิมหายไปพร้อม scratchpad เก่า ทำให้คำสั่งแตะ/พิมพ์บางส่วนไปโดนแอป Slip Tracker ที่เปิดอยู่บน emulator (ไม่ได้กดบันทึก) จึงเปลี่ยนมาใช้สคริปต์ที่เช็กทุกครั้งว่าแอปที่โฟกัสคือ Workout Log ก่อนแตะ


## ปรับโฉม UI v1.3.0 (2026-11-29)
ทำตาม [UI_POLISH_PLAN.md](UI_POLISH_PLAN.md) ครบทั้ง 3 เฟส · ไม่แตะฐานข้อมูล (ยังเป็น version 3) · ไม่เพิ่ม dependency · ไม่เปลี่ยน logic
- **เฟส A:** การ์ดมาตรฐาน `WorkoutCard` (ข้อความสี onSurface คมชัด, มุมมน 16dp, ขอบบาง) · ตัวเลขแบบ tabular (`tnum`) ไม่กระตุก · เส้นคั่นเหนือเมนูล่าง
- **เฟส B:** Home การ์ดตารางหลักแบบเด่น + ไอคอนในการ์ดสถิติ + empty state · Active Workout แถบความคืบหน้าทั้งรอบ, badge ลำดับท่า/เสร็จต่อเป้า, เวลาพักแบบ 2:30, ขอบช่องกรอกตอนโฟกัส, แถบจับเวลามุมมน · Summary หัวข้อถ้วยรางวัล + การ์ดสถิติสูงเท่ากัน
- **เฟส C:** Analytics ไล่เฉดใต้กราฟเส้น, โซนเป้า 10–20 ต่อเนื่องพร้อมหัวแกน, ป้ายสถานะแบบ pill (มีข้อความเสมอ) · History ข้อมูลสรุปเป็นป้ายเล็ก · Routines/RoutineEditor/About ใช้การ์ดมาตรฐาน
- **หน้าซ้อมแบบกระชับ (ต่อจากแผน UI):**
  - แถวเซ็ตเหลือบรรทัดเดียว `Set · Previous (ย่อ เช่น 60×8 @2) · kg · Reps · RIR · ✓` จอหนึ่งเห็นได้เกือบ 2 ท่า (เดิมราว 1 ท่า)
  - RIR เป็นปุ่มเล็ก แตะแล้วเลือก 0 / 1 / 2 / 3+ / ไม่ระบุ (แทนปุ่ม 4 ปุ่มทุกแถว)
  - แตะช่อง Set เปิดเมนู Working set / Warm-up / ลบแถว (แทนการแตะสลับ W และปุ่ม ✕ แถวที่สอง)
  - ท่าที่ทำครบเป้าพับเหลือบรรทัดเดียว (✓ n/n + สรุป เช่น 65×6 · 65×6) แตะหัวการ์ดเพื่อกาง/พับเองได้ · ทำครบแล้วเลื่อนไปท่าถัดไปที่ยังไม่ครบให้อัตโนมัติ
  - แถบ "ทำแล้ว x/y เซ็ต" + ปุ่ม "ไปท่าที่ยังไม่เสร็จ" ใต้แถบความคืบหน้า
  - ทดสอบบน emulator: กรอกเซ็ต, เลือก RIR จากเมนู, ติ๊กครบ 2 เซ็ต → การ์ดพับ + เลื่อนไป Leg Press, เมนูช่อง Set, ตัวจับเวลาพัก, จบรอบ ไม่มี crash
- **ความเนียน:** ยอดรวม Volume ใส่จุลภาค (`Format.volume` → `13,365 kg`) · ปุ่ม ✓ เด้งตอนติ๊กเซ็ต · หน้าสรุปไล่แสดง New PR ทีละรายการ + ถ้วยรางวัลเด้งเมื่อมี PR + หัวข้อบอกจำนวน PR · e1RM ในหน้าสรุปปัดทศนิยม 1 ตำแหน่ง
- **ปฏิทินใน History:** สลับ "รายการ / ปฏิทิน" · ปฏิทินรายเดือนเริ่มวันจันทร์ วันที่ซ้อมเป็นวงกลม (หลายรอบมีจุดเพิ่ม) วันนี้มีขอบ · แตะวันแล้วแสดงรอบของวันนั้น · `domain/Calendar.kt` (`monthGrid`, `sessionsByDay`) + `CalendarTest` 8 เคส
- **ซ้อมต่อเนื่อง (streak):** นับเป็นสัปดาห์ (จันทร์–อาทิตย์) ที่มีการซ้อมอย่างน้อย 1 ครั้งติดกัน · สัปดาห์นี้ยังไม่ซ้อมไม่ถือว่าขาด · แสดง "🔥 ซ้อมต่อเนื่อง N สัปดาห์" บน Home และหัวปฏิทิน (`Calendar.weeklyStreak`)
  - ทดสอบบน emulator ด้วยข้อมูลตัวอย่าง: ปฏิทิน พ.ย. ตรงกับวันที่ซ้อมจริง, streak 7 สัปดาห์ถูกต้อง, แตะวันแสดงรอบของวันนั้น, ทำ RDL 100 kg → หน้าสรุปขึ้น PR 2 รายการพร้อมแอนิเมชัน
- แก้เพิ่ม: ปิดช่องว่างและจุดท้ายแถบของ `LinearProgressIndicator` (ค่าเริ่มต้น Material 3) ให้เป็นแถบเรียบ
- ทดสอบ: unit test 71 เคสผ่าน, lint 0 error, ดูหน้าจอจริงบน emulator Android 16 (Home, Active Workout + ตัวจับเวลา, Summary, Analytics, History) ไม่มี crash · ภาพหน้าจอ `docs/screenshots/v130-*.png`
- **Release 1.3.0 (2026-11-30):** build ไฟล์ release (versionCode 10, 1.45 MB) เซ็นด้วยกุญแจเดียวกับ 1.1.0 (SHA-256 `9663c161…`) · ฐานข้อมูลยังเป็น version 3 จึงอัปเดตทับ 1.1.0/1.2.0 ได้โดยข้อมูลไม่หาย · ทดสอบ release บน emulator: ซ้อม → เมนู RIR → ติ๊กเซ็ต → สรุป → ปฏิทิน → Analytics ไม่มี crash · อัปโหลด `WorkoutLog-1.3.0-release.apk` ขึ้น Google Drive แล้ว
- ยังไม่ได้รัน instrumented test ของ 1.2.0 (`DaoAndDraftStoreTest`, `MigrationTest`) บน emulator


## ฟีเจอร์ใช้งานระยะยาว v1.2.0 (2026-11-29)
- **Export / Import สำรองข้อมูล JSON** (`BackupCodec`, `BackupDao`, `BackupManager`, `AboutViewModel`, `AboutScreen`): ส่งออกและนำเข้าข้อมูลทั้งหมด 5 ตารางผ่าน Storage Access Framework (SAF) โดยไม่เพิ่ม dependency ภายนอก พร้อมตรวจรูปแบบ, Foreign Key, ป้องกันไฟล์ใหญ่เกิน 10 MB และยืนยันก่อนแทนที่ข้อมูล
- **แก้ไข / เพิ่ม / ลบเซ็ตย้อนหลังในหน้า History** (`SetEditForm`, `SessionDetailViewModel`, `SessionDetailScreen`): แตะเซ็ตเพื่อแก้ kg, Reps, RIR, Warm-up, โน้ต หรือลบเซ็ต และเพิ่มเซ็ตใหม่ให้ท่าในรอบนั้นได้
- **ดูและกู้คืนท่าที่ซ่อนไว้ (Archive)** (`ExerciseDao`, `ExerciseLibraryViewModel`, `ExerciseLibraryScreen`): ส่วน "ท่าที่ซ่อนไว้" พับ/กางได้ในคลังท่า พร้อมปุ่ม "กู้คืน"
- **กลุ่มกล้ามเนื้อรอง (`secondaryGroup`)** (`ExerciseForm`, `ExerciseEditorScreen`): เลือก/แก้กลุ่มกล้ามเนื้อรอง (นับ 0.5 Effective Set) ได้ทั้งท่าใหม่และท่าเดิม
- **เทสต์เพิ่ม**: `BackupCodecTest`, `ExerciseFormTest`, `SetEditFormTest` (unit tests) และ `DaoAndDraftStoreTest` (`androidTest`) · เพิ่ม `versionCode = 9` (`1.2.0`)

### ทดสอบบน emulator (Android 16)
- `testDebugUnitTest` ผ่าน **71/71 เคส** · `connectedDebugAndroidTest` ผ่าน **7/7 เคส** (`MigrationTest` 2 + `DaoAndDraftStoreTest` 5) ✅
- Build signed release APK (`app-release.apk` ขนาด **1.35 MB**, R8 minify) ผ่านและไม่มี warning จาก Kotlin compiler ✅
- ทดสอบ Release APK บน emulator จริง: Home → About ("เวอร์ชัน 1.2.0" + ส่งออก/นำเข้า JSON) → Start Workout (กรอกเซ็ต + Rest Timer bar) → Finish → Summary → History Detail (ปุ่มแก้ไข/เพิ่มเซ็ต) → คลังท่า / Exercise Editor ("กลุ่มกล้ามเนื้อรอง") ทำงานครบ ไม่มี crash (`AndroidRuntime:E` ว่างเปล่า) ✅
- **ติดตั้ง release ทับตัวเองแล้วข้อมูลอยู่ครบ** (ซ้อมสัปดาห์นี้ 1 ครั้ง / Effective Sets 1 เซ็ต) ✅

---

## แพตช์ v1.1.1 (2026-11-29)
- แผนปรับปรุงทั้งหมด (รอบที่ 1 และรอบที่ 2) บันทึกไว้ใน [docs/IMPROVEMENT_PLAN.md](IMPROVEMENT_PLAN.md)
- ปิด Race Condition ระหว่าง `DraftStore` กับการจบ/ลบรอบใน `ActiveWorkoutViewModel` (`clearAndWait`, `pendingWrites`, `finishing`, `NonCancellable` บน `onUndoSet` / `onToggleWarmup`)
- รองรับกรณีตารางฝึกถูกลบหรือเอาท่าออกระหว่างมีรอบซ้อมค้าง (ปุ่ม "ซ้อมต่อ" กดได้เสมอ และแสดงท่าที่มี `SetLog` ไปแล้วในหน้า Active Workout)
- ปรับ Transaction ของ `RoutinesViewModel` / `RoutineEditorViewModel` ให้อ่านสถานะจาก DB โดยตรงและกันท่าซ้ำในตารางเดียว
- แก้ `RestTimerController` ให้ล้างแจ้งเตือนค้างเมื่อหมดอายุเกิน 60 วินาที และป้องกัน `complete()` ซ้อนด้วย `@Synchronized`
- อัปเดตช่วงสัปดาห์บนหน้า Home / Analytics อัตโนมัติเมื่อกลับมาโฟกัส และกันกด Start Workout ซ้ำ
- แก้ UX หน้า Active Workout: ลบแถวเซ็ตที่ยังไม่ติ๊กได้ทันที (เหลืออย่างน้อย 1 แถว) และแสดงขอบแดง Error แยกช่อง `kg` / `Reps` ตามค่าที่ผิดจริง
- แก้หน้า `SummaryScreen` ไม่ให้หมุนค้างเมื่อไม่พบรอบซ้อม, เปลี่ยน `ThaiDates` เป็น `DateTimeFormatter` (thread-safe), ย้าย `mipmap-anydpi-v26` เป็น `mipmap-anydpi`, เพิ่ม `versionCode = 8` (`1.1.1`)

---

## Release v1.1.0 (2026-11-27)
- **เซ็นด้วยกุญแจ release ของเจ้าของโปรเจกต์** (เก็บไว้นอกโฟลเดอร์โปรเจกต์, alias `workoutlog`) · รหัสผ่านอยู่ใน `keystore.properties` ที่ไม่ขึ้น git (ดูรูปแบบใน `keystore.properties.example`)
- release เปิด R8 ย่อโค้ด + ตัด resource → APK 1.39 MB
- ไอคอนแอป: ดัมเบลสีเขียวมะนาวบนพื้นมืด (adaptive + monochrome)
- ทดสอบบน emulator: ติดตั้ง → บันทึกเซ็ต → ตัวจับเวลาพัก → สรุป → History → Analytics ทำงานครบ ไม่มี crash · **ติดตั้ง release ทับตัวเองแล้วข้อมูลอยู่ครบ** ✅
- เปลี่ยนจาก debug/preview มาเป็น release ต้องถอนแอปเก่าก่อน (กุญแจคนละตัว) ข้อมูลในเครื่องหาย 1 ครั้ง หลังจากนั้นอัปเดตทับได้ตลอด
- อัปโหลด `WorkoutLog-1.1.0-release.apk` ขึ้น Google Drive แล้ว

### ⚠️ กุญแจ release
- ต้องสำรองไฟล์ `.jks` + รหัสผ่านไว้ที่ปลอดภัย ถ้าหาย จะอัปเดตแอปทับไม่ได้อีก (ต้องถอนแอป = ข้อมูลหาย)
- ทุกครั้งที่ออกเวอร์ชันใหม่: เพิ่ม `versionCode` ใน `app/build.gradle.kts` แล้ว `.\gradlew.bat assembleRelease`

## build "preview" สำหรับติดตั้งลงมือถือ (2026-11-27)
- เพิ่ม build type `preview`: R8 ย่อโค้ด + ตัด resource ที่ไม่ใช้ → APK **1.4 MB** (debug 17 MB) · เซ็นด้วยกุญแจ debug, applicationId เดิม → ติดตั้งทับเวอร์ชัน debug ได้ ข้อมูลไม่หาย
- ทดสอบบน emulator: ติดตั้งทับข้อมูลเดิม → Home / History / รายละเอียด / Analytics / แก้ตาราง / เริ่มซ้อม / ติ๊กเซ็ต + ตัวจับเวลาพัก / ยกเลิกเซ็ต / ยกเลิกรอบ ทำงานครบ ไม่มี crash
- อัปโหลด `WorkoutLog-1.0.1.apk` ขึ้น Google Drive ของเจ้าของโปรเจกต์แล้ว
- ยังไม่ใช่ release: ต้องสร้างกุญแจ release ก่อนใช้งานระยะยาว

## เตรียมใช้งานจริง (2026-11-27) · v1.0.1

### ค่าที่กรอกระหว่างซ้อมไม่หายอีกต่อไป (requirement ข้อ 7)
- ตารางใหม่ `set_drafts` เก็บทุกแถวของหน้า Active Workout (น้ำหนัก, ครั้ง, RIR, W/Working, เซ็ตที่ติ๊กแล้ว) บันทึกทุกครั้งที่แก้ไข
- `DraftStore` เขียนผ่านคิวเดียวใน scope ของแอป: งานเขียนที่ค้างตอนกด back ยังทำจนเสร็จ และการโหลดจะรอให้เขียนเสร็จก่อนเสมอ
- กู้คืนด้วย `DraftRestore.merge`: ค่าจาก `set_logs` เป็นข้อมูลจริงเสมอ, draft ที่อ้างเซ็ตที่ถูกยกเลิกกลายเป็นแถวที่ยังไม่ติ๊ก, เซ็ตที่ไม่มี draft ต่อท้าย
- การ insert เซ็ตตอนกดติ๊กเป็น `NonCancellable` (กด back ทันทีหลังติ๊กก็ไม่หาย)
- จบหรือยกเลิกรอบ → ลบ draft ของรอบนั้น

### Migration ของฐานข้อมูล
- DB version 3 + `AutoMigration(2 → 3)` (เพิ่มตาราง set_drafts) ข้อมูลเดิมอยู่ครบ
- เลิกใช้ `fallbackToDestructiveMigration()` → เหลือ `fallbackToDestructiveMigrationFrom(1)` (ล้างได้เฉพาะ DB ของ v0.1)
- `androidTest/MigrationTest`: สร้าง DB v2 ที่มีข้อมูล → migrate → ตรวจ schema ตรงกับที่ Room คาด + ข้อมูลยังอยู่, และเปิดด้วย Room จริงแล้วใช้ตาราง draft ได้
- คำสั่งรัน: `.\gradlew.bat connectedDebugAndroidTest` (ต้องเปิด emulator หรือต่อมือถือ · เทสต์จะถอนแอปออกหลังรันเสร็จ)

### ทดสอบ
- unit test 61 เคส ผ่านทั้งหมด (เพิ่ม `DraftRestoreTest` 5 เคส) · instrumented `MigrationTest` 2 เคส ผ่านบน Android 16
- **อัปเดตแอปทับ DB v2 จริงบน emulator** → user_version = 3, ประวัติ 1 รอบ 2 เซ็ต + โน้ตอยู่ครบ ✅
- พิมพ์ 70 kg × 7 @RIR 1 (ไม่ติ๊ก) → กด back → force-stop แอป → เปิดใหม่ → "ซ้อมต่อ" → ค่ายังอยู่ครบ ✅
- ยกเลิกรอบ → set_drafts ว่าง ✅

---

## เฟส 5 — Analytics (2026-11-27) · v1.0.0

### ทำแล้ว
- **กราฟเส้น e1RM รายท่า** (`ui/analytics/`): เลือกท่าด้วยชิปเลื่อนแนวนอน (เรียงตามลำดับในตารางหลัก), 1 จุดต่อรอบ = e1RM ดีที่สุดของรอบ, แกน x ตามเวลาจริง, ตัวเลขเด่นด้านบน (ค่าล่าสุด + เปลี่ยนไปเท่าไรตั้งแต่ครั้งแรก), แตะ/ลากเพื่อดูแต่ละรอบ (เส้นประ + จุดใหญ่ + วันที่/เซ็ตที่ดีที่สุด), ปุ่ม "ดูเป็นตาราง"
- **กราฟแท่ง Effective Sets รายสัปดาห์ต่อกลุ่มกล้ามเนื้อ**: แถบจางแสดงช่วงเป้า 10–20, ตัวเลข + สถานะเป็นข้อความ (ต่ำกว่าเป้า / ตามเป้า / เกินเป้า), เลื่อนดูสัปดาห์ก่อนหน้าได้, แสดงกลุ่มในตารางหลักเสมอแม้เป็น 0, สรุป "ตามเป้า x จาก y กลุ่ม"
- วาดด้วย Compose Canvas (ไม่เพิ่ม library) · สีข้อมูล `#6CA436` ผ่าน dataviz validator บนพื้นการ์ดมืด (lightness band, chroma, contrast ≥ 3:1) · เส้น 2dp, จุด 8dp มีขอบสีพื้น 2dp, แท่งปลายมน 4dp, กริดจาง
- **ตรรกะใหม่ + unit test 5 เคส** (รวม 56): `Analytics` (e1rmTrend, weeklyEffectiveSets, VolumeStatus), `ChartScale` (เส้นกริดเลขกลม)
- ลบหน้าชั่วคราว (`PlaceholderScreen`) — ทุกหน้าตาม requirement ทำครบแล้ว

### ทดสอบบน emulator (Android 16)
- ใส่ข้อมูลตัวอย่าง 13 รอบย้อนหลัง 6 สัปดาห์ลงสำเนาฐานข้อมูล → กราฟ e1RM ของ RDL ขึ้นถูกต้อง (62 → 76 kg) ✅
- แตะจุดบนกราฟ → ตัวเลขเด่นและเส้นประเปลี่ยนตาม ✅ · มุมมองตารางถูกต้อง ✅
- กราฟแท่ง 9 กลุ่ม (รวม Glutes จากกลุ่มรอง 0.5) + ช่วงเป้า ✅
- ทดสอบเสร็จแล้ว **คืนฐานข้อมูลเดิมของ emulator** (ข้อมูลตัวอย่างไม่ได้อยู่ในแอปหรือใน repo)

### หมายเหตุ
- ตัวเลข "Effective Sets" บนหน้า Home นับจำนวนเซ็ตจริง ส่วนกราฟแท่งนับต่อกลุ่มกล้ามเนื้อ (รวมกลุ่มรอง 0.5) ผลรวมของกราฟจึงอาจมากกว่าตัวเลขบน Home

## เฟส 4 — Routines, คลังท่า, History (2026-11-27) · v0.4.0

### ทำแล้ว
- **แท็บ Routines** (`ui/routines/`): รายการตาราง (ตารางหลักขึ้นก่อน + จำนวนท่า), สร้างตารางใหม่, ตั้งเป็นตารางหลัก, ลบตาราง (ถ้าลบตารางหลัก ตารางแรกที่เหลือเป็นตารางหลักแทน · ประวัติยังอยู่)
- **แก้ไขตาราง**: แก้ชื่อ/คำอธิบาย, เลื่อนลำดับขึ้น/ลง, เอาท่าออก (ลำดับเรียงใหม่อัตโนมัติ), เพิ่มท่าจากคลัง (ค้นหาได้, แสดงเฉพาะท่าที่ยังไม่อยู่ในตาราง), แก้เป้าหมายรายท่า: เซ็ต, ครั้งต่ำสุด–สูงสุด, RIR, พัก, น้ำหนักที่เพิ่มต่อรอบ (เว้นว่าง = ค่ามาตรฐานของท่า) พร้อมตรวจค่า
- **คลังท่า** (`ui/exercises/`): รายการท่า, สร้าง/แก้ไขท่า (ชื่อ, กลุ่มกล้ามเนื้อหลัก, กล้ามเนื้อเป้าหมาย, อุปกรณ์, ค่าเพิ่มน้ำหนัก, เวลาพัก, คำแนะนำฟอร์ม), กันชื่อซ้ำ, ลบท่า: ถ้ายังไม่เคยบันทึกเซ็ต = ลบจริง · ถ้ามีประวัติแล้ว = ซ่อน (archive) เพื่อเก็บประวัติ
- **แท็บ History** (`ui/history/`): รายการรอบซ้อมจัดกลุ่มตามเดือน (วันเวลา, ตาราง, เวลาซ้อม, จำนวนท่า/เซ็ต, Volume, โน้ต)
- **รายละเอียดรอบซ้อม**: ทุกท่า ทุกเซ็ต (W/1/2, น้ำหนัก × ครั้ง, RIR), Volume และ e1RM ต่อท่า, สรุป Working/Effective Sets, แก้ไขบันทึกเพิ่มเติม, ลบรอบ (ยืนยันก่อน)
- **ตรรกะใหม่ + unit test 12 เคส** (รวม 51): `TargetForm`, `ExerciseForm` (ตรวจค่า), `RoutineOrder` (ย้าย/เรียงลำดับใหม่), `HistoryGrouping` (จัดกลุ่มตามเดือน)

### ทดสอบบน emulator (Android 16)
- History: รายการ + รายละเอียด (60 kg × 8 @RIR 2/1, Volume 960, e1RM 76) ✅ · บันทึกโน้ตแล้วขึ้นในรายการ ✅
- แก้เป้าหมาย: ใส่ครั้งสูงสุด < ต่ำสุด → ขึ้นข้อความผิดพลาด ✅ · บันทึกค่าใหม่แล้วรายการอัปเดต ✅
- เลื่อนลำดับลง/ขึ้น ✅ (คืนค่าตามข้อมูลตั้งต้นแล้ว)
- สร้างท่า "Calf Raise" → เพิ่มเข้าตารางเป็นท่าที่ 15 → ลบจากคลัง (ยังไม่มีประวัติ = ลบจริง) → หายจากตารางด้วย ✅
- สร้างตาราง "Upper Lower" + เพิ่มท่า → ตั้งเป็นตารางหลัก → ลบ → Full Body กลับเป็นตารางหลักอัตโนมัติ ✅

### ยังไม่ได้ทดสอบบนเครื่อง
- ลบท่าที่มีประวัติแล้ว (กรณี archive) — ไม่อยากซ่อนท่าในข้อมูลตั้งต้น และยังไม่มีปุ่มเลิกซ่อน
- ลบรอบซ้อมจาก History

### ข้อจำกัด
- ยังไม่มีหน้าแสดง/เลิกซ่อนท่าที่ archive ไว้ (ชื่อท่าที่ซ่อนยังกันไม่ให้สร้างชื่อซ้ำ)
- History แสดงเป็นรายการ ยังไม่มีมุมมองปฏิทิน (requirement ให้เลือกได้อย่างใดอย่างหนึ่ง)
- เปลี่ยนชื่อท่าในคลัง ชื่อในประวัติเก่าจะเปลี่ยนตามด้วย (ประวัติอ้างอิง id ของท่า)

## เฟส 3 — Active Workout, Rest Timer, Summary (2026-11-27) · v0.3.0

### ทำแล้ว
- **Active Workout** (`ui/workout/`)
  - แถบบน: เวลาซ้อมรวม, ปุ่มกันจอดับ (จำค่าไว้, ค่าเริ่มต้นเปิด), ปุ่ม Finish
  - การ์ดท่า 1–14: ชื่อ, กล้ามเนื้อ, เป้าเซ็ต×ครั้ง, RIR, เวลาพัก, ตัวนับ `เสร็จ/เป้า`, ป้าย Double Progression, โน้ตฟอร์มพับ/กาง
  - ตารางเซ็ต: ปุ่ม Set สลับ W ⇄ เลข, Ghost Text `60kg x 8 @2RIR`, ช่อง kg/Reps แป้นตัวเลข, ปุ่ม RIR 0/1/2/3+, ปุ่มติ๊กใหญ่ (สั่น + บันทึก DB ทันที + เริ่มพัก), กดติ๊กซ้ำเพื่อยกเลิก, เพิ่ม/ลบแถว
  - เติมน้ำหนักล่วงหน้า: น้ำหนักใหม่ที่แนะนำ > น้ำหนักรอบก่อน
  - กลับไปหน้า Home ได้โดยไม่จบรอบ → ปุ่มเปลี่ยนเป็น "ซ้อมต่อ"
  - จบรอบที่ไม่มีเซ็ต = ยกเลิกรอบ (ไม่ลงประวัติ)
- **Rest Timer** (`timer/RestTimerController.kt`)
  - เก็บเวลาที่จะครบใน SharedPreferences (แอปถูกปิดก็นับต่อถูก) · ปุ่ม −15 / +15 / ข้าม
  - `AlarmManager.setExactAndAllowWhileIdle` → `RestTimerReceiver` แจ้งเตือนความสำคัญสูงพร้อมเสียง/สั่น
  - ระหว่างพัก มีแจ้งเตือนนับถอยหลัง (chronometer ของระบบ) บน status bar
  - สิทธิ์: `POST_NOTIFICATIONS` (ขอตอนเข้าหน้าซ้อมครั้งแรก), `USE_EXACT_ALARM` (Android 13+), `SCHEDULE_EXACT_ALARM` (Android 12)
  - ไม่ใช้ Foreground Service: alarm + การแจ้งเตือนของระบบพอแล้ว และไม่ต้องขอสิทธิ์ FGS
- **Workout Summary** (`ui/summary/`): เวลาซ้อม, Total Volume, Working Sets, New PR (น้ำหนัก/e1RM), คำแนะนำรอบถัดไป (ท่าที่ควรเพิ่มน้ำหนักขึ้นก่อน)
- **ตรรกะใหม่ + unit test 11 เคส** (รวม 42): `SetInput` (ตรวจค่า, กัน NaN/Infinity), `SetRows` (ป้าย W/1/2, จับคู่ Previous, น้ำหนักแนะนำ), `RestTimerState`, `SessionSummaries`, `Format.countdown/duration`

### ทดสอบบน emulator (Android 16)
- เริ่มซ้อม → ขอสิทธิ์แจ้งเตือน → กรอก 60 kg × 8 @RIR 2 → ติ๊ก → ตัวจับเวลาพัก 2:30 เริ่มเอง ✅
- ลดเวลาด้วย −15 แล้ว **ล็อกจอ** → ครบเวลา alarm ดังและแจ้งเตือน "ครบเวลาพักแล้ว" (channel ความสำคัญสูง) ✅
- **ปิดแอปแล้วเปิดใหม่** → ปุ่ม "ซ้อมต่อ" → เซ็ตที่ติ๊กแล้วยังอยู่ครบ ✅
- Finish → สรุป: Volume 960 kg, 2 Working Sets, แนะนำ RDL เพิ่มเป็น 65 kg ✅
- Home: ซ้อม 1 ครั้ง, Effective Sets 2, Progression Alert ของ RDL ✅
- รอบใหม่: Ghost Text `60kg x 8 @2RIR` / `@1RIR`, เติม 65 kg ล่วงหน้า, สลับ W แล้วเลขเซ็ตเรียงใหม่ ✅
- Finish รอบที่ไม่มีเซ็ต → ยกเลิกรอบ กลับ Home ✅

### ข้อจำกัดที่รู้อยู่
- ~~ค่าที่พิมพ์ไว้แต่ยังไม่ติ๊กหายเมื่อกด back / แอปถูกปิด~~ → แก้แล้วใน v1.0.1 (ตาราง set_drafts)
- ถ้าเครื่องรีสตาร์ทระหว่างพัก alarm จะหาย (ไม่ได้ทำ BOOT_COMPLETED)
- เสียง/สั่นตอนครบเวลาพักขึ้นกับการตั้งค่าแจ้งเตือนของเครื่อง (เช่น โหมดห้ามรบกวน)
- `USE_EXACT_ALARM` ถ้าจะลง Play Store ต้องชี้แจงว่าเป็นแอปจับเวลา

## เฟส 2 — โครงแอป, Home, About (2026-11-27) · v0.2.0

### ทำแล้ว
- **ธีมมืด** (`ui/theme/Theme.kt`): พื้นเกือบดำ สีหลักเขียวมะนาวคอนทราสต์สูง ตัวอักษรใหญ่ขึ้น ~10–15% · ปุ่มหลักสูง 72dp · splash เป็นพื้นมืด (Android 12+)
- **Bottom Navigation 4 แท็บ** (`ui/navigation/AppNavigation.kt`): Home / Routines / History / Analytics ด้วย navigation-compose · จำสถานะแต่ละแท็บ · หน้า About และ Active Workout เป็นหน้าเต็มจอ (ไม่มีแถบล่าง) · รองรับ edge-to-edge (Android 15)
- **Home** (`ui/home/`): การ์ดตารางฝึกหลัก + ปุ่ม Start Workout ใหญ่ · สรุปสัปดาห์นี้ (จำนวนครั้งที่ซ้อม, Effective Sets) · Smart Progression Alert (คำนวณใหม่อัตโนมัติเมื่อมีรอบซ้อมจบ)
- **About** (`ui/about/`): ชื่อ, เวอร์ชัน (จาก `BuildConfig`), อธิบาย RIR / Double Progression / Offline-First / สูตร และข้อจำกัดความรับผิดชอบ
- `domain/ProgressionAlerts.kt` + unit test 2 เคส (รวมทั้งหมด 31 เคส ผ่านครบ)
- ทดสอบบน emulator (Android 16): เปิดแอป → ข้อมูลตั้งต้น 14 ท่าขึ้น, สลับแท็บ, เปิด/ปิด About ได้ ไม่มี crash · ภาพหน้าจอใน `docs/screenshots/`

### ยังไม่ได้ทดสอบ
- ตัวเลขสรุปสัปดาห์และ Progression Alert ตอนมีข้อมูลจริง (ยังบันทึกการซ้อมไม่ได้จนกว่าจะถึงเฟส 3) ตอนนี้ตรวจแค่ตรรกะด้วย unit test
- Routines / History / Analytics / Active Workout ยังเป็นหน้าชั่วคราว

## เฟส 1 — ฐานข้อมูลและตรรกะ (2026-11-27)

### ทำแล้ว
- **Entity ใหม่ 5 ตาราง** (`data/Entities.kt`): `Exercise`, `Routine`, `RoutineExercise`, `WorkoutSession`, `SetLog` แยกแม่แบบออกจากประวัติจริง
  - `SetLog → Exercise` เป็น `RESTRICT` ท่าที่มีประวัติลบไม่ได้ ใช้ `isArchived` แทน
  - `WorkoutSession.endedAt = null` = รอบที่ยังซ้อมอยู่ (กู้คืนได้เมื่อแอปถูกปิดกลางคัน)
- **DAO 3 ตัว**: `ExerciseDao`, `RoutineDao`, `SessionDao` รวม query ที่เฟสถัดไปต้องใช้แล้ว (เซ็ตรอบล่าสุดสำหรับ Ghost Text/Progression, ประวัติสำหรับ PR, เซ็ตรายสัปดาห์พร้อมกลุ่มกล้ามเนื้อ)
- **ข้อมูลตั้งต้น** (`data/SeedData.kt`): "Full Body (Science-Based)" 14 ท่าตาม requirement ใส่ตอนเปิดฐานข้อมูลที่ยังว่าง (`onOpen`)
- **ตรรกะ** (`domain/`): e1RM (Epley ≤ 12 ครั้ง), Total Volume, Effective Sets, Double Progression + ข้อความแนะนำ, New PR, จัดรูปแบบตัวเลข/Ghost Text, ช่วงสัปดาห์
- **Unit test** 29 เคส (`app/src/test`)
- DB version 2 + export schema ไว้ที่ `app/schemas/`
- หน้าจอชั่วคราว (ธีมมืด) แสดงตารางฝึกตั้งต้น ไว้ตรวจข้อมูล · ลบหน้าจอของ v0.1 ออก

### ข้อควรระวังสำหรับเฟสถัดไป
- ~~`fallbackToDestructiveMigration()` ยังเปิดอยู่~~ → เปลี่ยนเป็น Migration จริงแล้วใน v1.0.1
- ค่าอุปกรณ์ (equipment) ในข้อมูลตั้งต้นเป็นค่าที่เดาไว้ requirement ไม่ได้ระบุ
- ยังไม่มี instrumented test ของ DAO (ต้องใช้ emulator)
