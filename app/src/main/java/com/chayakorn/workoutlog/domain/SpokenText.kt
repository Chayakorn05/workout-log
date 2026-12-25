package com.chayakorn.workoutlog.domain

/** ข้อความภาษาไทยสำหรับ TalkBack ในตารางเซ็ต โหมดโฟกัส และตัวจับเวลาพัก */
object SpokenText {

    /** ชื่อเซ็ตสำหรับอ่าน เช่น "เซ็ต 1" หรือ "เซ็ต Warm-up 1" */
    fun setName(isWarmup: Boolean, label: String, warmupIndex: Int = 1): String =
        if (isWarmup) "เซ็ต Warm-up $warmupIndex" else "เซ็ต $label"

    /** คำอธิบายปุ่มเลขเซ็ตในตาราง (เปิดเมนูสลับ Warm-up / ลบแถว) */
    fun setMenuButton(isWarmup: Boolean, label: String, warmupIndex: Int = 1): String =
        "${setName(isWarmup, label, warmupIndex)} ตัวเลือก"

    /** คำอธิบายช่องกรอกน้ำหนัก (kg) — รวมค่าปัจจุบันหรือบอกสถานะยังไม่ใส่/เป้า */
    fun weightField(
        setName: String,
        weightText: String,
        targetWeightKg: Double? = null,
    ): String {
        val trimmed = weightText.trim()
        return when {
            trimmed.isNotEmpty() -> "น้ำหนัก $setName $trimmed กิโลกรัม"
            targetWeightKg != null -> "น้ำหนัก $setName ยังไม่ใส่ เป้า ${Format.kg(targetWeightKg)} กิโลกรัม"
            else -> "น้ำหนัก $setName ยังไม่ใส่"
        }
    }

    /** คำอธิบายช่องกรอกจำนวนครั้ง (Reps) — รวมค่าปัจจุบันหรือบอกสถานะยังไม่ใส่และเป้า */
    fun repsField(
        setName: String,
        repsText: String,
        minReps: Int,
        maxReps: Int,
    ): String {
        val trimmed = repsText.trim()
        if (trimmed.isNotEmpty()) {
            return "จำนวนครั้ง $setName $trimmed ครั้ง"
        }
        val target = if (minReps == maxReps) "เป้า $minReps ครั้ง" else "เป้า $minReps–$maxReps ครั้ง"
        return "จำนวนครั้ง $setName ยังไม่ใส่ $target"
    }

    /** คำอธิบายปุ่ม RIR ในตาราง */
    fun rirButton(setName: String): String = "RIR $setName"

    /** stateDescription ของปุ่ม RIR ในตาราง */
    fun rirState(rir: Double?): String =
        if (rir == null) "ยังไม่ใส่" else rirValue(Format.rir(rir))

    /** คำอธิบายปุ่มเลือก RIR ในโหมดโฟกัส เช่น "RIR 0", "RIR 3 ขึ้นไป" */
    fun rirOption(label: String): String = "RIR ${rirValue(label)}"

    /** คำอธิบายปุ่มติ๊กจบ/ยกเลิกเซ็ตในตาราง */
    fun tickAction(setName: String, done: Boolean): String =
        if (done) "ยกเลิก$setName" else "จบ$setName"

    /** stateDescription ของปุ่มเลขเซ็ตในโหมดโฟกัส */
    fun focusSetState(isDone: Boolean): String =
        if (isDone) "เสร็จแล้ว" else "ยังไม่เสร็จ"

    /** แปลงข้อความ Previous จาก Format.previous (เช่น "60.5kg x 10 @3+RIR") เป็นคำพูด */
    fun previousSet(previousText: String?): String {
        if (previousText.isNullOrBlank()) return "ไม่มีข้อมูลครั้งก่อน"
        val trimmed = previousText.trim()
        val atParts = trimmed.split(" @", limit = 2)
        val mainPart = atParts[0]
        val rirPart = atParts.getOrNull(1)?.removeSuffix("RIR")?.trim()
        val xParts = mainPart.split("kg x ", limit = 2)
        if (xParts.size != 2) return "ครั้งก่อน $trimmed"

        val kg = xParts[0].trim()
        val reps = xParts[1].trim()
        return buildString {
            append("ครั้งก่อน ").append(kg).append(" กิโลกรัม ").append(reps).append(" ครั้ง")
            if (!rirPart.isNullOrEmpty()) {
                append(" RIR ").append(rirValue(rirPart))
            }
        }
    }

    /** เวลาพักที่เหลือ ใช้การปัดขึ้นให้ตรงกับ Format.countdown */
    fun restRemaining(remainingMillis: Long): String {
        val totalSec = (remainingMillis.coerceAtLeast(0) + 999) / 1000
        val min = totalSec / 60
        val sec = totalSec % 60
        return when {
            min > 0 && sec > 0 -> "เหลือ $min นาที $sec วินาที"
            min > 0 -> "เหลือ $min นาที"
            else -> "เหลือ $sec วินาที"
        }
    }

    /** คำอธิบายปุ่มปรับเวลาพัก ±วินาที */
    fun adjustRest(deltaSeconds: Int): String = if (deltaSeconds < 0) {
        "ลดเวลาพัก ${-deltaSeconds} วินาที"
    } else {
        "เพิ่มเวลาพัก $deltaSeconds วินาที"
    }

    private fun rirValue(formatted: String): String =
        if (formatted.trim() == "3+") "3 ขึ้นไป" else formatted.trim()
}
