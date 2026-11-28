# แผนปรับปรุงระบบ (Improvement Plan)

บันทึกแผนการปรับปรุงและพัฒนาต่อยอดสำหรับแอป **Workout Log** แบ่งออกเป็น 2 รอบตามลำดับความสำคัญและความเสี่ยงของข้อมูล

---

## รอบที่ 1 — v1.1.1 (ความเสถียร + แก้บั๊ก UX + เก็บกวาดโค้ด)
> เป้าหมาย: ปิดจุดเสี่ยงด้าน concurrency/race condition, แก้บั๊ก UX ที่เจอในการใช้งานจริง และปรับปรุงคุณภาพโค้ดโดย **ไม่แก้ไขโครงสร้างฐานข้อมูล (DB version 3)**

### 1. ความเสถียรและความถูกต้องของข้อมูล
- [x] **ปิด Race Condition ของ `DraftStore` และ `ActiveWorkoutViewModel`**:
  - เพิ่ม `DraftStore.clearAndWait()` ให้รอคิวเขียน `save()` ที่ค้างอยู่ทั้งหมดก่อนลบ/จบรอบ
  - ติดตามงานเขียน DB (`pendingWrites`) และล็อกสถานะ `finishing` ระหว่างจบ/ยกเลิกรอบ ป้องกัน `SQLiteConstraintException` หรือการลบข้อมูลไม่ทัน
  - ครอบ `NonCancellable` ให้ `onUndoSet()` และ `onToggleWarmup()` เช่นเดียวกับ `onCompleteSet()`
- [x] **รองรับกรณีตารางฝึกถูกลบหรือเอาท่าออกระหว่างมีรอบซ้อมค้าง**:
  - ปุ่ม "ซ้อมต่อ" บนหน้า Home กดได้เสมอแม้ไม่มีตารางหลัก
  - หน้า Active Workout โหลดท่าที่มี `SetLog` บันทึกไปแล้วขึ้นมาแสดงด้วยแม้ท่านั้นจะถูกเอาออกจากตารางแล้ว
- [x] **ความถูกต้องของ Transaction ใน `RoutinesViewModel` & `RoutineEditorViewModel`**:
  - ตรวจสถานะตารางหลักจาก DB จริงภายใน `db.withTransaction` แทนการอ่าน `StateFlow`
  - กันท่าซ้ำในตารางเดียวเมื่อกดเพิ่มท่าเร็วๆ ด้วย `RoutineDao.containsExercise()`
  - เพิ่ม `ORDER BY re.position LIMIT 1` ใน `SessionDao.observeExercisesWithHistory()`
- [x] **แก้ `RestTimerController`**:
  - ล้างแจ้งเตือนค้างเมื่อตัวจับเวลาหมดอายุเกิน 60 วินาทีใน `init()`
  - ป้องกันการเรียก `complete()` ซ้อนด้วย `@Synchronized`
- [x] **อัปเดตช่วงสัปดาห์ตามเวลาจริง**:
  - รีเฟรชช่วงสัปดาห์ปัจจุบันเมื่อหน้า Home และ Analytics กลับมาโฟกัส (`LifecycleResumeEffect`)
  - กันกดปุ่ม Start Workout ซ้ำระหว่างสร้างรอบใหม่

### 2. ประสบการณ์ใช้งานจริง (UX) และข้อผิดพลาดหน้าจอ
- [x] **ลบแถวเซ็ตที่เพิ่มเกินได้ทันที**: แสดงปุ่ม ✕ สำหรับทุกแถวที่ยังไม่ติ๊กและไม่ใช่แถวสุดท้ายของท่านั้น (ไม่ต้องลบน้ำหนักออกก่อน)
- [x] **ไฮไลต์ขอบแดง Error แยกช่อง `kg` และ `Reps` ให้ตรงกับค่าที่ผิดจริง**
- [x] **แก้สถานะไม่พบข้อมูลใน `SummaryViewModel` / `SummaryScreen`**: ไม่ให้หมุน loading ค้างเมื่อไม่พบรอบซ้อม

### 3. คุณภาพโค้ด, Lint และเวอร์ชัน
- [x] **เปลี่ยน `SimpleDateFormat` เป็น `DateTimeFormatter`** ใน `ThaiDates` (thread-safe) และรวมฟังก์ชันจัดรูปแบบวันที่จาก `Charts.kt` และ `HomeScreen.kt` มาไว้ที่เดียว
- [x] **แก้ Lint `ObsoleteSdkInt`**: ย้าย `mipmap-anydpi-v26` เป็น `mipmap-anydpi`
- [x] **เพิ่ม Unit Tests** สำหรับกรณี input ผิดพลาดของ `SetInput` และการจัดรูปแบบวันที่ของ `ThaiDates`
- [x] **อัปเดตเวอร์ชันแพตช์** เป็น `1.1.1` (`versionCode = 8`)

---

## รอบที่ 2 — v1.2.0 (ฟีเจอร์ใช้งานระยะยาว)
> เป้าหมาย: เพิ่มความสามารถที่จำเป็นต่อการเก็บข้อมูลระยะยาวและการจัดการตาราง/คลังท่าที่สมบูรณ์ขึ้น

- [x] **Export / Import สำรองข้อมูล**: ส่งออกและนำเข้าไฟล์สำรองข้อมูลทั้งหมด (JSON) ด้วย Storage Access Framework (SAF) เพื่อย้ายเครื่องหรือกู้คืนได้โดยไม่พึ่ง Google Auto Backup (`BackupCodec`, `BackupDao`, `BackupManager`, `AboutScreen`)
- [x] **แก้ไขเซ็ตย้อนหลังในหน้า History (`SessionDetailScreen`)**: แก้ไขน้ำหนัก, จำนวนครั้ง, RIR, สถานะ Warm-up, โน้ต หรือเพิ่ม/ลบเซ็ตในรอบที่จบไปแล้วได้ (`SetEditForm`, `SetEditDialog`)
- [x] **หน้าดูและเลิกซ่อนท่าที่ Archive**: แสดงรายชื่อท่าที่ถูกซ่อน (`isArchived = 1`) ในคลังท่า พร้อมปุ่มกู้คืนกลับมาใช้งาน
- [x] **เลือกกลุ่มกล้ามเนื้อรอง (`secondaryGroup`) ในฟอร์มท่าฝึก**: รองรับการตั้ง/แก้กลุ่มรอง (นับ 0.5 Effective Set) สำหรับท่าที่สร้างเองและท่าที่มีอยู่
- [x] **เพิ่ม Instrumented Tests ชั้น DAO & `DraftStore`**: ทดสอบ SQL query สำคัญใน `SessionDao`, `RoutineDao`, `ExerciseDao`, การทำงานจริงของ `DraftStore` และ `BackupManager` บน SQLite (`DaoAndDraftStoreTest`)
