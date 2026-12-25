package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenTextTest {

    @Test fun `setName and setMenuButton format working and warmup sets`() {
        assertEquals("เซ็ต 1", SpokenText.setName(isWarmup = false, label = "1"))
        assertEquals("เซ็ต Warm-up 1", SpokenText.setName(isWarmup = true, label = "W", warmupIndex = 1))
        assertEquals("เซ็ต Warm-up 2", SpokenText.setName(isWarmup = true, label = "W", warmupIndex = 2))

        assertEquals("เซ็ต 1 ตัวเลือก", SpokenText.setMenuButton(isWarmup = false, label = "1"))
        assertEquals("เซ็ต Warm-up 1 ตัวเลือก", SpokenText.setMenuButton(isWarmup = true, label = "W", warmupIndex = 1))
    }

    @Test fun `weightField and repsField speak current value or unset with target`() {
        assertEquals(
            "น้ำหนัก เซ็ต 1 60.5 กิโลกรัม",
            SpokenText.weightField("เซ็ต 1", weightText = "60.5", targetWeightKg = 62.5),
        )
        assertEquals(
            "น้ำหนัก เซ็ต 1 ยังไม่ใส่",
            SpokenText.weightField("เซ็ต 1", weightText = "", targetWeightKg = null),
        )
        assertEquals(
            "น้ำหนัก เซ็ต 1 ยังไม่ใส่ เป้า 62.5 กิโลกรัม",
            SpokenText.weightField("เซ็ต 1", weightText = "  ", targetWeightKg = 62.5),
        )

        assertEquals(
            "จำนวนครั้ง เซ็ต 1 8 ครั้ง",
            SpokenText.repsField("เซ็ต 1", repsText = "8", minReps = 8, maxReps = 12),
        )
        assertEquals(
            "จำนวนครั้ง เซ็ต 1 ยังไม่ใส่ เป้า 8–12 ครั้ง",
            SpokenText.repsField("เซ็ต 1", repsText = "", minReps = 8, maxReps = 12),
        )
        assertEquals(
            "จำนวนครั้ง เซ็ต 2 ยังไม่ใส่ เป้า 10 ครั้ง",
            SpokenText.repsField("เซ็ต 2", repsText = "", minReps = 10, maxReps = 10),
        )
    }

    @Test fun `rirButton, rirState, and rirOption format values and unset state`() {
        assertEquals("RIR เซ็ต 1", SpokenText.rirButton("เซ็ต 1"))
        assertEquals("ยังไม่ใส่", SpokenText.rirState(null))
        assertEquals("0", SpokenText.rirState(0.0))
        assertEquals("1.5", SpokenText.rirState(1.5))
        assertEquals("3 ขึ้นไป", SpokenText.rirState(3.0))

        assertEquals("RIR 0", SpokenText.rirOption("0"))
        assertEquals("RIR 3 ขึ้นไป", SpokenText.rirOption("3+"))
    }

    @Test fun `tickAction and focusSetState include set name and completion state`() {
        assertEquals("จบเซ็ต 1", SpokenText.tickAction("เซ็ต 1", done = false))
        assertEquals("ยกเลิกเซ็ต 1", SpokenText.tickAction("เซ็ต 1", done = true))
        assertEquals("จบเซ็ต Warm-up 1", SpokenText.tickAction("เซ็ต Warm-up 1", done = false))

        assertEquals("เสร็จแล้ว", SpokenText.focusSetState(isDone = true))
        assertEquals("ยังไม่เสร็จ", SpokenText.focusSetState(isDone = false))
    }

    @Test fun `previousSet handles full, no-rir, and missing history`() {
        assertEquals(
            "ครั้งก่อน 60.5 กิโลกรัม 10 ครั้ง RIR 3 ขึ้นไป",
            SpokenText.previousSet("60.5kg x 10 @3+RIR"),
        )
        assertEquals(
            "ครั้งก่อน 60 กิโลกรัม 8 ครั้ง RIR 2",
            SpokenText.previousSet("60kg x 8 @2RIR"),
        )
        assertEquals(
            "ครั้งก่อน 60 กิโลกรัม 8 ครั้ง",
            SpokenText.previousSet("60kg x 8"),
        )
        assertEquals("ไม่มีข้อมูลครั้งก่อน", SpokenText.previousSet(null))
        assertEquals("ไม่มีข้อมูลครั้งก่อน", SpokenText.previousSet("  "))
    }

    @Test fun `restRemaining and adjustRest format Thai durations`() {
        assertEquals("เหลือ 1 นาที 37 วินาที", SpokenText.restRemaining(97_000L))
        assertEquals("เหลือ 1 นาที 37 วินาที", SpokenText.restRemaining(96_100L))
        assertEquals("เหลือ 1 นาที", SpokenText.restRemaining(60_000L))
        assertEquals("เหลือ 45 วินาที", SpokenText.restRemaining(45_000L))
        assertEquals("เหลือ 0 วินาที", SpokenText.restRemaining(0L))

        assertEquals("ลดเวลาพัก 15 วินาที", SpokenText.adjustRest(-15))
        assertEquals("เพิ่มเวลาพัก 15 วินาที", SpokenText.adjustRest(15))
    }
}
