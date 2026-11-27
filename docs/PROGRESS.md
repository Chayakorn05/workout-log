# บันทึกความคืบหน้า

แผนทั้งหมด 5 เฟส · แต่ละเฟส build ได้และ commit แยกกัน

| เฟส | งาน | สถานะ |
|---|---|---|
| 1 | ฐานข้อมูลใหม่ · ข้อมูลตั้งต้น 14 ท่า · สูตรคำนวณ + unit test | ✅ เสร็จ |
| 2 | โครงแอป: ธีมมืด, Bottom Nav 4 แท็บ (navigation-compose), Home, About | ⬜ |
| 3 | Active Workout (ตารางเซ็ต, Ghost Text, ปุ่ม RIR, สั่น, กันจอดับ, Rest Timer แบบ Foreground Service + exact alarm) + Workout Summary | ⬜ |
| 4 | Routines & Exercise Manager (แก้/เรียงท่า, คลังท่า), History | ⬜ |
| 5 | Analytics (กราฟ e1RM รายท่า, Effective Sets รายสัปดาห์ต่อกลุ่มกล้ามเนื้อ) | ⬜ |

---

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
