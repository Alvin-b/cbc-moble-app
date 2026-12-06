package com.example.data

import java.util.Locale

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

/** Merge worker designs with the bundled curriculum fallback, as the main site does. */
fun schemeDesignKey(strand: String, subStrand: String): String {
    val label = strand.trim().replace(Regex("\\s+"), " ")
    val canonical = if (label.equals("measurements", ignoreCase = true)) "Measurement" else label
    return "${canonical.lowercase(Locale.ROOT)}::${subStrand.trim().lowercase(Locale.ROOT)}"
}

fun mergeSchemeDesigns(worker: List<SchemeCurriculumDesign>, bundled: List<SchemeCurriculumDesign>, subjectId: String = ""): List<SchemeCurriculumDesign> {
    fun canonical(raw: String): String {
        val value = raw.trim().replace(Regex("\\s+"), " ")
        return if (value.equals("measurements", ignoreCase = true)) "Measurement" else value
    }
    fun key(d: SchemeCurriculumDesign) = schemeDesignKey(canonical(d.strand), d.subStrand)
    fun score(d: SchemeCurriculumDesign) = d.outcomes.size * 3 + d.experiences.size * 2 + d.inquiry.size
    val best = linkedMapOf<String, SchemeCurriculumDesign>()
    (worker + bundled).forEach { raw ->
        if (raw.status.equals("disabled", true) || raw.strand.isBlank() || raw.subStrand.isBlank()) return@forEach
        val d = raw.copy(strand = canonical(raw.strand))
        val k = key(d)
        if (best[k] == null || score(d) > score(best.getValue(k))) best[k] = d
    }
    // The Android bundle has no pageStart field; preserve its source sequence only as the final fallback.
    val pageRank = bundled.mapIndexed { index, design -> schemeDesignKey(design.strand, design.subStrand) to (100000.0 + index) }.toMap()
    val mathOrder = listOf("numbers", "measurement", "geometry", "algebra", "data handling", "statistics and probability")
    val maths = subjectId in setOf("math", "math_p", "math_pp")
    fun rank(label: String, fallback: Double): Double {
        val numeric = Regex("^\\s*(\\d+(?:\\.\\d+)?)").find(label)?.groupValues?.get(1)?.toDoubleOrNull()
        if (numeric != null) return numeric
        val math = if (maths) mathOrder.indexOf(label.lowercase(Locale.ROOT)).takeIf { it >= 0 }?.let { 10000.0 + it } else null
        return math ?: fallback
    }
    return best.values.filter { d -> d.outcomes.any { it.isNotBlank() } && d.experiences.any { it.isNotBlank() } }
        .sortedWith { a, b ->
            val aFallback = pageRank[schemeDesignKey(a.strand, a.subStrand)] ?: Double.POSITIVE_INFINITY
            val bFallback = pageRank[schemeDesignKey(b.strand, b.subStrand)] ?: Double.POSITIVE_INFINITY
            val strandCompare = rank(a.strand, aFallback).compareTo(rank(b.strand, bFallback))
            if (strandCompare != 0) strandCompare else {
                val subA = pageRank[schemeDesignKey(a.strand, a.subStrand)] ?: Double.POSITIVE_INFINITY
                val subB = pageRank[schemeDesignKey(b.strand, b.subStrand)] ?: Double.POSITIVE_INFINITY
                val subCompare = rank(a.subStrand, subA).compareTo(rank(b.subStrand, subB))
                if (subCompare != 0) subCompare else naturalCompare(a.subStrand, b.subStrand)
            }
        }
}

private fun naturalCompare(a: String, b: String): Int {
    val x = a.lowercase(Locale.ROOT); val y = b.lowercase(Locale.ROOT)
    var i = 0; var j = 0
    while (i < x.length && j < y.length) {
        if (x[i].isDigit() && y[j].isDigit()) {
            val si = i; val sj = j
            while (i < x.length && x[i].isDigit()) i++
            while (j < y.length && y[j].isDigit()) j++
            val nx = x.substring(si, i).toBigIntegerOrNull(); val ny = y.substring(sj, j).toBigIntegerOrNull()
            val cmp = if (nx != null && ny != null) nx.compareTo(ny) else x.substring(si, i).compareTo(y.substring(sj, j))
            if (cmp != 0) return cmp
        } else {
            val cmp = x[i].compareTo(y[j]); if (cmp != 0) return cmp
            i++; j++
        }
    }
    return (x.length - i).compareTo(y.length - j)
}

private fun htmlEscape(value: String): String = value.replace("&", "&amp;").replace("<", "&lt;")
    .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")

/** Landscape print document matching the website's scheme columns (excluding web-only actions). */
fun schemePrintHtml(school: String, teacher: String, grade: String, subject: String, term: String, rows: List<SchemeEntry>): String {
    val columns = listOf("WK", "LSN", "STRAND", "SUB-STRAND", "SPECIFIC LEARNING OUTCOME", "LEARNING EXPERIENCES", "KEY INQUIRY QUESTION", "LEARNING RESOURCES", "ASSESSMENT METHODS", "REFL.")
    val header = columns.joinToString("") { "<th>${htmlEscape(it)}</th>" }
    val body = rows.joinToString("") { r ->
        listOf(r.weekNum.toString(), r.lesson, r.strand, r.subStrand, r.outcomes, r.experiences, r.kiq, r.resources, r.assessment, r.remarks)
            .joinToString("", "<tr>", "</tr>") { "<td>${htmlEscape(it).replace("\n", "<br>")}</td>" }
    }
    return """<!doctype html><html><head><meta charset="utf-8"><style>
        @page{size:landscape;margin:10mm}*{box-sizing:border-box}body{font-family:Arial,sans-serif;color:#000;margin:0}
        h2{text-align:center;font-size:14px;text-transform:uppercase;margin:0 0 8px}
        .meta{display:flex;justify-content:space-between;font-size:10px;margin-bottom:8px}
        table{width:100%;border-collapse:collapse;table-layout:fixed}th,td{border:1px solid #000;padding:3px;font-size:8px;vertical-align:top;overflow-wrap:anywhere}
        th{background:#eee;font-weight:bold;text-align:left}tr{break-inside:avoid}thead{display:table-header-group}
        </style></head><body><h2>${htmlEscape("$grade $subject schemes of work $term")}</h2>
        <div class="meta"><span><strong>SCHOOL NAME:</strong> ${htmlEscape(school)}</span><span><strong>TEACHER'S NAME:</strong> ${htmlEscape(teacher)}</span></div>
        <table><thead><tr>$header</tr></thead><tbody>$body</tbody></table></body></html>"""
}
