# บันทึกความคืบหน้า

แผนทั้งหมด 5 เฟส · แต่ละเฟส build ได้และ commit แยกกัน

| เฟส | งาน | สถานะ |
|---|---|---|
| 1 | ฐานข้อมูลใหม่ · ข้อมูลตั้งต้น 14 ท่า · สูตรคำนวณ + unit test | ✅ เสร็จ |
| 2 | โครงแอป: ธีมมืด, Bottom Nav 4 แท็บ (navigation-compose), Home, About | ✅ เสร็จ |
| 3 | Active Workout (ตารางเซ็ต, Ghost Text, ปุ่ม RIR, สั่น, กันจอดับ, Rest Timer แบบ exact alarm + แจ้งเตือน) + Workout Summary | ✅ เสร็จ |
| 4 | Routines & Exercise Manager (แก้/เรียงท่า, คลังท่า), History | ⬜ |
| 5 | Analytics (กราฟ e1RM รายท่า, Effective Sets รายสัปดาห์ต่อกลุ่มกล้ามเนื้อ) | ⬜ |

---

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
- ค่าที่พิมพ์ไว้แต่**ยังไม่ติ๊ก** อยู่ใน ViewModel: รอดการหมุนจอ แต่หายถ้ากด back ออกจากหน้าซ้อมหรือแอปถูกปิด (เซ็ตที่ติ๊กแล้วไม่หาย)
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
- `fallbackToDestructiveMigration()` ยังเปิดอยู่ **ต้องเปลี่ยนเป็น Migration จริงก่อนให้คนอื่นใช้**
- ค่าอุปกรณ์ (equipment) ในข้อมูลตั้งต้นเป็นค่าที่เดาไว้ requirement ไม่ได้ระบุ
- ยังไม่มี instrumented test ของ DAO (ต้องใช้ emulator)
