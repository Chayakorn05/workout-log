# แผนปรับปรุง UI (UI Polish Plan) — v1.3.0

> เอกสารแผนการปรับโฉมหน้าตาและประสบการณ์ใช้งาน (UI/UX Polish) สำหรับแอป **Workout Log** อ้างอิงจากการตรวจสอบภาพหน้าจอจริงใน `docs/screenshots/`

---

## 1. หลักการออกแบบและข้อจำกัด
- **Dark-Mode High Contrast**: พื้นหลังเข้ม อ่านง่ายแม้อยู่ในยิมที่แสงน้อยหรือแสงจ้า ตัวอักษรหลักใช้ `onSurface` คมชัดไม่หม่น
- **One-Handed Gym Ergonomics**: ปุ่มหลักขนาดใหญ่ กดง่ายด้วยนิ้วโป้ง ช่องกรอกตัวเลขชัดเจนเมื่อโฟกัส
- **ไม่เปลี่ยนโครงสร้างฐานข้อมูล**: คง `AppDatabase` `version = 3` เดิม
- **ไม่เพิ่ม Dependency ภายนอก**: ใช้ Jetpack Compose, Material 3 และ Compose Canvas ที่มีอยู่แล้ว

---

## 2. สรุปจุดที่ควรปรับปรุงจากหน้าจอจริง (Visual Audit)
อ้างอิงจาก `phase2-home.png`, `phase3-workout.png`, `phase3-rest-timer.png`, `phase3-summary.png`, `phase5-e1rm.png`, `phase5-weekly-sets.png`:

1. **คอนทราสต์ข้อความในการ์ดดรอปลง**: การ์ดส่วนใหญ่ตั้งค่า `CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)` โดยไม่ได้กำหนด `contentColor = MaterialTheme.colorScheme.onSurface` ทำให้ข้อความหลักและตัวเลขเด่นในการ์ด (เช่น ชื่อตารางบน Home, ชื่อท่าใน Active Workout, ค่า e1RM ใน Analytics) แสดงผลเป็นสีเทาหม่น (`onSurfaceVariant`) แทนสีขาวคม
2. **การ์ดสถิติหน้า Summary สูงไม่เท่ากัน**: การ์ด `Volume` มีหน่วย `kg` ตกบรรทัดใหม่ ทำให้สูงกว่าการ์ด `เวลาซ้อม` และ `Working Sets`
3. **แถบเป้า 10–20 ในกราฟ Effective Sets ดูแยกเป็นกล่องๆ**: ปัจจุบันวาดกล่องสีเทาแยกทีละแถว ทำให้คล้ายแท่งข้อมูลอีกชุดมากกว่าโซนเป้าหมายต่อเนื่อง
4. **RestTimerBar และช่องกรอกเซ็ต**: แถบ `LinearProgressIndicator` ด้านบนตัดมุมเหลี่ยมเกินขอบมน `20.dp` ของการ์ด และตัวเลขในแถวที่ติ๊กจบเซ็ตแล้วจางลงเมื่อช่องถูกปิดการแก้ไข
5. **Empty State หน้า Home**: เมื่อยังไม่มี Progression Alert ครึ่งล่างหน้าจอจะโล่ง ไม่มีกรอบหรือไอคอนนำสายตา

---

## 3. แผนการทำงานแบ่งเป็น 3 เฟสย่อย

### เฟส A — Design System & Theme Foundation
**ไฟล์เป้าหมาย**:
- `app/src/main/java/com/chayakorn/workoutlog/ui/theme/Theme.kt`
- `app/src/main/java/com/chayakorn/workoutlog/ui/common/Common.kt`
- `app/src/main/java/com/chayakorn/workoutlog/ui/navigation/AppNavigation.kt`

**รายการงาน**:
- [x] สร้างคอมโพเนนต์การ์ดมาตรฐานกลาง `WorkoutCard` ใน `Common.kt` (กำหนด `contentColor = MaterialTheme.colorScheme.onSurface` เสมอ, มุมมน `16.dp`, ขอบบาง `1.dp` สี `outlineVariant`) เพื่อใช้แทน `Card` ที่ตั้งสีเองกระจัดกระจาย
- [x] เพิ่ม `fontFeatureSettings = "tnum"` (Tabular Figures) ให้สไตล์ตัวเลข/ตัวจับเวลาใน `Theme.kt` (หรือ helper style) เพื่อไม่ให้ตัวเลขกระตุกเวลาเปลี่ยนค่า
- [x] เพิ่มเส้นคั่นบาง `1.dp` (`HorizontalDivider` สี `outlineVariant`) เหนือ `NavigationBar` ใน `AppNavigation.kt` เพื่อแยกพื้นที่เนื้อหากับแถบเมนูล่าง

---

### เฟส B — หน้าหลักที่ใช้ในยิมทุกวัน (Home, Active Workout, Summary)
**ไฟล์เป้าหมาย**:
- `app/src/main/java/com/chayakorn/workoutlog/ui/home/HomeScreen.kt`
- `app/src/main/java/com/chayakorn/workoutlog/ui/workout/ActiveWorkoutScreen.kt`
- `app/src/main/java/com/chayakorn/workoutlog/ui/workout/WorkoutComponents.kt`
- `app/src/main/java/com/chayakorn/workoutlog/ui/summary/SummaryScreen.kt`

**รายการงาน**:
- [x] **Home (`HomeScreen.kt`)**:
  - ปรับ Routine Card เป็น **Hero Card** (พื้นผิวเข้มมีแถบ/ไล่เฉดเขียวมะนาวจางๆ + ป้าย `"ตารางหลัก"` + ปุ่ม `Start Workout` มุมมน `16.dp`)
  - การ์ดสถิติรายสัปดาห์ (`ซ้อมสัปดาห์นี้`, `Effective Sets`) ใช้ `WorkoutCard`, ใส่ไอคอนกำกับ และใช้ตัวเลข `tnum` สีคมชัด (`onSurface`)
  - ปรับส่วน `"พร้อมเพิ่มน้ำหนักรอบหน้า"` ตอนที่ยังไม่มีรายการ ให้แสดงเป็น Empty State Card พร้อมไอคอนและคำอธิบายสั้นๆ
- [x] **Active Workout (`ActiveWorkoutScreen.kt`, `WorkoutComponents.kt`)**:
  - เพิ่มแถบความคืบหน้ารวมทั้งรอบ (`LinearProgressIndicator`) ใต้ `TopAppBar` แสดงสัดส่วนเซ็ตที่ทำแล้วเทียบเป้าหมายทั้งหมด
  - ปรับหัวการ์ดท่า (`ExerciseCard`): แยก badge เลขลำดับท่ากับ badge `เสร็จ/เป้า` ที่เปลี่ยนเป็นสีเขียวมะนาวเมื่อทำครบเป้า
  - แปลงข้อความเวลาพักจาก `150 วิ` เป็นรูปแบบนาฬิกาที่อ่านเร็วกว่า เช่น `2:30` (หรือใช้ `Format.countdown(block.restSeconds * 1000L)`)
  - ช่องกรอก `NumberField` ในตารางเซ็ต: เพิ่มสีขอบ `primary` (เขียวมะนาว) เมื่อโฟกัส และคงความคมชัดของตัวเลขเมื่อติ๊กจบเซ็ตแล้ว พร้อมแอนิเมชันเปลี่ยนสีพื้นหลังแถวอย่างนุ่มนวล
  - คลิปแถบ `LinearProgressIndicator` ของ `RestTimerBar` ด้วย `.clip(RoundedCornerShape(20.dp))` (หรือ clip ทั้งการ์ด) เพื่อไม่ให้มุมแถบด้านบนตัดเหลี่ยมเกินขอบมน
- [x] **Workout Summary (`SummaryScreen.kt`)**:
  - เพิ่มส่วนหัวสรุปผลพร้อมไอคอนถ้วยรางวัล/ความสำเร็จ
  - ใช้ `Modifier.height(IntrinsicSize.Min)` กับ `Row` ของ `StatCard` ทั้ง 3 ช่อง และให้แต่ละการ์ดใช้ `.fillMaxHeight()` เพื่อความสูงเท่ากันทุกช่อง
  - จัดหน่วย `kg` ในการ์ด `Volume` ให้อยู่บรรทัดเดียวหรือวางตำแหน่งสม่ำเสมอไม่ดันการ์ดสูงผิดเพี้ยน

---

### เฟส C — หน้าข้อมูลและจัดการ (Analytics, History, Routines, About)
**ไฟล์เป้าหมาย**:
- `app/src/main/java/com/chayakorn/workoutlog/ui/analytics/Charts.kt`
- `app/src/main/java/com/chayakorn/workoutlog/ui/analytics/AnalyticsScreen.kt`
- `app/src/main/java/com/chayakorn/workoutlog/ui/history/HistoryScreens.kt`
- `app/src/main/java/com/chayakorn/workoutlog/ui/routines/RoutinesScreen.kt`
- `app/src/main/java/com/chayakorn/workoutlog/ui/routines/RoutineEditorScreen.kt`
- `app/src/main/java/com/chayakorn/workoutlog/ui/about/AboutScreen.kt`

**รายการงาน**:
- [x] **Analytics (`Charts.kt`, `AnalyticsScreen.kt`)**:
  - แก้คอนทราสต์ข้อความ/ตัวเลขในการ์ดให้ใช้สี `onSurface` ชัดเจน
  - กราฟเส้น `E1rmLineChart`: เติม gradient สีเขียว (`ChartSeriesColor`) จางๆ ใต้เส้นกราฟเพื่อเพิ่มน้ำหนักทางสายตาและอ่านแนวโน้มง่ายขึ้น
  - กราฟแท่ง `MuscleVolumeBars`: เปลี่ยนจากกล่องเทาแยกทีละแถว เป็นแถบโซนเป้าหมาย `10`–`20` ต่อเนื่องตลอดความสูงของกราฟพร้อมเส้นประแนวตั้งและหัวแกนกำกับ
  - แสดงป้ายสถานะของแต่ละกลุ่มกล้ามเนื้อ (`ตามเป้า` / `ต่ำกว่าเป้า` / `เกินเป้า`) ด้วยสีและพื้นหลัง pill ที่แยกความแตกต่างชัดเจน (ไม่พึ่งสีอย่างเดียว ยังคงข้อความไว้ครบ)
- [x] **History, Routines & About (`HistoryScreens.kt`, `RoutinesScreen.kt`, `RoutineEditorScreen.kt`, `AboutScreen.kt`)**:
  - ปรับการ์ดใน `HistoryScreen`, `SessionDetailScreen`, `RoutinesScreen`, `RoutineEditorScreen` และ `AboutScreen` มาใช้ `WorkoutCard` มาตรฐานเดียวกัน
  - จัดข้อมูลสรุปใน `SessionCard` (เวลาซ้อม / จำนวนท่า / จำนวนเซ็ต / Volume) เป็นป้ายข้อมูล (pill/chip ขนาดกะทัดรัด) ให้อ่านกวาดตาได้เร็ว

---

## 4. การตรวจสอบหลังทำเสร็จ (Verification Checklist)
- [x] รัน `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug` ผ่านครบ (unit test 71 เคส `0` failures, lint `0` errors · คำเตือน 45 ข้อเป็นเรื่องเวอร์ชัน dependency ทั้งหมด)
- [x] อัปเดตเวอร์ชันใน `app/build.gradle.kts` (`versionCode = 10`, `versionName = "1.3.0"`)
- [x] ทดสอบบน emulator (`Pixel_SlipTracker_36`) ตรวจคอนทราสต์, ความสูงการ์ด, ช่องโฟกัส และ RestTimerBar บนหน้าจอจริง
- [x] อัปเดตภาพหน้าจอใน `docs/screenshots/v130-*.png` และบันทึกความคืบหน้าใน `docs/PROGRESS.md`
