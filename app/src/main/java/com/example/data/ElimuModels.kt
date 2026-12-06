package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class CurriculumItem(
    val id: Int,
    val grade: String,
    val subject: String,
    val strandNo: String,
    val strand: String,
    val subStrandNo: String,
    val subStrand: String,
    val lessons: Int?,
    val outcomes: List<String>,
    val experiences: List<String>,
    val kiq: String,
    val competencies: String,
    val values: String,
    val pcis: String
)

data class SubjectInfo(
    val code: String,
    val name: String
)

data class TimetableSlot(
    val time: String,
    val subject: String,
    val className: String
)

data class TimetableEntry(
    val className: String,
    val day: String,
    val period: Int,
    val time: String,
    val subject: String = ""
)

enum class AttendanceStatus(val code: String, val label: String) {
    PRESENT("p", "Present"),
    ABSENT("a", "Absent")
}

data class ObservationItem(
    val id: String,
    val className: String,
    val learnerName: String,
    val note: String,
    val dateDisplay: String,
    val learnerId: String = "",
    val day: String = ""
)

data class EvidenceItem(
    val id: String,
    val className: String,
    val learnerName: String,
    val learningArea: String,
    val activity: String,
    val tool: String,
    val competency: String,
    val value: String,
    val level: String,
    val evidence: String,
    val feedback: String,
    val reflection: String,
    val nextStep: String,
    val date: String,
    val syncStatus: String = "local",
    val learnerId: String = ""
)

data class SchemeEntry(
    val id: String,
    val className: String,
    val subject: String,
    val week: String,
    val weekNum: Int,
    val lesson: String,
    val strand: String,
    val subStrand: String,
    val outcomes: String,
    val experiences: String,
    val kiq: String,
    val resources: String,
    val assessment: String,
    val curriculumId: Int?,
    val term: String = "Term 3",
    val remarks: String = ""
)

data class LessonPlanEntry(
    val id: String,
    val className: String,
    val subject: String,
    val date: String,
    val time: String,
    val boys: String,
    val girls: String,
    val strand: String,
    val subStrand: String,
    val outcomes: String,
    val kiq: String,
    val competencies: String,
    val values: String,
    val pcis: String,
    val resources: String,
    val organisation: String,
    val introduction: String,
    val development: String,
    val conclusion: String,
    val summary: String,
    val extendedActivities: String,
    val assessment: String,
    val reflection: String,
    val schemeId: String = "",
    val term: String = "Term 3",
    val weekNum: Int = 0,
    val lessonNum: Int = 0
)

data class RecordOfWorkEntry(
    val id: String,
    val className: String,
    val subject: String,
    val week: String,
    val weekNum: Int,
    val date: String,
    val lesson: String,
    val status: String,
    val strand: String,
    val work: String,
    val reflect: String,
    val signed: String,
    val schemeId: String = "",
    val lessonPlanId: String = "",
    val topic: String = "",
    val subStrand: String = "",
    val classSize: String = "",
    val absences: String = "",
    val homework: String = ""
)

data class SchemeFormState(
    val subj: String = "",
    val week: String = "Week 1",
    val lesson: String = "",
    val cid: String = "",
    val strand: String = "",
    val sub: String = "",
    val outcomes: String = "",
    val experiences: String = "",
    val kiq: String = "",
    val resources: String = "",
    val assessment: String = ""
)

data class PlanFormState(
    val subj: String = "",
    val from: String = "",
    val cid: String = "",
    val date: String = "",
    val time: String = "",
    val boys: String = "",
    val girls: String = "",
    val strand: String = "",
    val sub: String = "",
    val outcomes: String = "",
    val kiq: String = "",
    val comps: String = "",
    val values: String = "",
    val pcis: String = "",
    val resources: String = "",
    val org: String = "",
    val intro: String = "",
    val dev: String = "",
    val concl: String = "",
    val summary: String = "",
    val ext: String = "",
    val assess: String = "",
    val reflect: String = "",
    val schemeId: String = "",
    val term: String = "Term 3",
    val weekNum: Int = 0,
    val lessonNum: Int = 0
)

data class RecordFormState(
    val subj: String = "",
    val from: String = "",
    val week: String = "Week 1",
    val weekNum: Int = 0,
    val date: String = "",
    val lesson: String = "",
    val status: String = "Taught",
    val strand: String = "",
    val work: String = "",
    val reflect: String = "",
    val schemeId: String = "",
    val lessonPlanId: String = "",
    val topic: String = "",
    val subStrand: String = "",
    val classSize: String = "",
    val absences: String = "",
    val homework: String = ""
)

object ElimuUtils {
    private val kenyaLocale = Locale("en", "KE")

    fun initials(name: String): String {
        return name.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .map { it.first().uppercaseChar() }
            .joinToString("")
            .take(2)
            .ifEmpty { "?" }
    }

    fun performanceLevel(score: Int?): String {
        if (score == null) return ""
        return when {
            score >= 75 -> "EE"
            score >= 50 -> "ME"
            score >= 25 -> "AE"
            else -> "BE"
        }
    }

    fun levelFullName(level: String): String = when (level) {
        "EE" -> "Exceeding expectations"
        "ME" -> "Meeting expectations"
        "AE" -> "Approaching expectations"
        "BE" -> "Below expectations"
        else -> ""
    }

    fun defaultLevelComment(level: String): String = when (level) {
        "EE" -> "Excellent work this term. Keep challenging yourself."
        "ME" -> "Good progress this term. Keep up the steady effort."
        "AE" -> "Shows improvement. More practice at home will help."
        else -> "Needs extra support. Let us work together to improve."
    }

    fun gradeOf(className: String): String {
        val match = Regex("(PP\\d+|Grade \\d+)").find(className)
        return match?.value ?: ""
    }

    fun isoDate(date: Date): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(date)
    }

    fun todayIso(): String = isoDate(Date())

    fun parseIso(iso: String): Calendar {
        val parts = iso.split("-")
        val cal = Calendar.getInstance()
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].toIntOrNull()
            if (y != null && m != null && d != null) {
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, m - 1)
                cal.set(Calendar.DAY_OF_MONTH, d)
            }
        }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    fun mondayOf(cal: Calendar): Calendar {
        val m = cal.clone() as Calendar
        m.set(Calendar.HOUR_OF_DAY, 0)
        m.set(Calendar.MINUTE, 0)
        m.set(Calendar.SECOND, 0)
        m.set(Calendar.MILLISECOND, 0)
        val dow = m.get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
        val offset = (dow + 5) % 7 // Mon->0, Tue->1..Sun->6
        m.add(Calendar.DAY_OF_MONTH, -offset)
        return m
    }

    fun addDays(cal: Calendar, days: Int): Calendar {
        val copy = cal.clone() as Calendar
        copy.add(Calendar.DAY_OF_MONTH, days)
        return copy
    }

    fun shortDate(cal: Calendar): String {
        val fmt = SimpleDateFormat("d MMM", kenyaLocale)
        return fmt.format(cal.time)
    }

    fun todayDisplay(): String {
        val fmt = SimpleDateFormat("EEEE, d MMMM", kenyaLocale)
        return fmt.format(Date())
    }

    fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun currentYear(): Int {
        return Calendar.getInstance().get(Calendar.YEAR)
    }

    fun currentTermLabel(): String {
        val month = Calendar.getInstance().get(Calendar.MONTH)
        val termNum = (month / 4 + 1).coerceIn(1, 3)
        return "Term $termNum ${currentYear()}"
    }

    fun attKey(dateIso: String, className: String, learnerIndex: Int): String =
        "$dateIso|$className|$learnerIndex"

    fun attKey(dateIso: String, className: String, learnerId: String): String =
        "$dateIso|$className|$learnerId"

    fun markKey(className: String, learnerIndex: Int, subjectCode: String): String =
        "$className|$learnerIndex|$subjectCode"

    fun markKey(className: String, learnerId: String, subjectCode: String): String =
        "$className|$learnerId|$subjectCode"

    fun learnerKey(className: String, learnerIndex: Int): String =
        "$className|$learnerIndex"

    fun learnerKey(className: String, learnerId: String): String =
        "$className|$learnerId"
}
