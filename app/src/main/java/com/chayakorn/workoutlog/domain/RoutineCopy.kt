package com.chayakorn.workoutlog.domain

import java.util.Locale

/** สร้างชื่อแนะนำเมื่อคัดลอกตารางฝึก */
object RoutineCopy {

    private val COPY_SUFFIX = Regex("""(?:\s+\(สำเนา(?:\s+\d+)?\))+$""")

    fun suggestName(source: String, existing: Collection<String>): String {
        val trimmed = source.trim()
        val stripped = trimmed.replace(COPY_SUFFIX, "").trim()
        val base = stripped.ifEmpty { trimmed }
        val existingKeys = existing.mapTo(HashSet()) { it.trim().lowercase(Locale.ROOT) }

        val firstCandidate = "$base (สำเนา)"
        if (firstCandidate.lowercase(Locale.ROOT) !in existingKeys) return firstCandidate

        var index = 2
        while (true) {
            val candidate = "$base (สำเนา $index)"
            if (candidate.lowercase(Locale.ROOT) !in existingKeys) return candidate
            index++
        }
    }
}
