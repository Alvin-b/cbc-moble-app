package com.example.data

data class SchemeLessonSlot(val week: Int, val lesson: Int)

fun parseSchemeBreakWeeks(text: String): List<Int>? {
    if (text.isBlank()) return emptyList()
    val weeks = linkedSetOf<Int>()
    for (part in text.split(',')) {
        val match = Regex("^(\\d+)(?:\\s*-\\s*(\\d+))?$").matchEntire(part.trim()) ?: return null
        val start = match.groupValues[1].toIntOrNull() ?: return null
        val end = match.groupValues[2].takeIf(String::isNotEmpty)?.toIntOrNull() ?: start
        if (start < 1 || end > 40 || end < start) return null
        (start..end).forEach(weeks::add)
    }
    return weeks.sorted()
}

/** Keep slot placement and calendar validation aligned with web/src/elimu/lib/scheme-schedule.ts. */
fun teachingSchemeSlots(
    calendar: SchemeCalendar,
    occupied: List<SchemeLessonSlot> = emptyList()
): List<SchemeLessonSlot> {
    if (calendar.startWeek < 1 || calendar.endWeek > 40 || calendar.endWeek < calendar.startWeek ||
        calendar.lessonsPerWeek !in 1..20 || calendar.firstLesson !in 1..calendar.lessonsPerWeek ||
        calendar.lastLesson !in 1..calendar.lessonsPerWeek ||
        (calendar.startWeek == calendar.endWeek && calendar.firstLesson > calendar.lastLesson) ||
        calendar.breakWeeks.any { it !in 1..40 }
    ) return emptyList()
    val used = occupied.map { "${it.week}:${it.lesson}" }.toSet()
    val breaks = calendar.breakWeeks.toSet()
    return buildList {
        for (week in calendar.startWeek..calendar.endWeek) {
            if (week in breaks) continue
            val first = if (week == calendar.startWeek) calendar.firstLesson else 1
            val last = if (week == calendar.endWeek) calendar.lastLesson else calendar.lessonsPerWeek
            for (lesson in first..last) {
                if ("$week:$lesson" !in used) add(SchemeLessonSlot(week, lesson))
            }
        }
    }
}

/** Proportionally allocate all free lessons while retaining at least one per selected sub-strand. */
fun fitSchemeLessonCounts(suggested: List<Int>, capacity: Int): List<Int>? {
    if (capacity < suggested.size || capacity < 0) return null
    if (suggested.isEmpty()) return emptyList()
    val weights = suggested.map { it.coerceAtLeast(1) }
    val total = weights.sum().toDouble()
    val shares = weights.map { (capacity - weights.size) * it / total }
    val result = shares.map { 1 + kotlin.math.floor(it).toInt() }.toMutableList()
    val extra = capacity - result.sum()
    shares.indices.sortedWith(compareByDescending<Int> { shares[it] - kotlin.math.floor(shares[it]) }.thenBy { it })
        .take(extra).forEach { result[it]++ }
    return result
}
