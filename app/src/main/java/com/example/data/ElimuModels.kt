package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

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
    val category: String = "",
    val syncStatus: String = "local",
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
    val learnerId: String = "",
    val photoPath: String = "",
    val isCsl: Boolean = false,
    val criteriaSummary: String = ""
)

data class SupportLearnerSummary(
    val learnerIndex: Int,
    val learnerId: String,
    val learnerName: String,
    val average: Int?,
    val overallLevel: String,
    val subBand: String,
    val weakAreas: List<String>,
    val suggestedActivities: List<String>,
    val attendancePercent: Int
)

data class CbePathwaySummary(
    val stemAvg: Int?,
    val socialAvg: Int?,
    val artsAvg: Int?,
    val recommendedPathway: String,
    val cslCount: Int,
    val sbaAvg: Int?,
    val kjseaProjectedAvg: Int?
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
    val lessonNum: Int = 0,
    val syncStatus: String = "local",
    val previousKnowledge: String = "",
    val differentiation: String = "",
    val documentStatus: String = "Draft"
)

data class PipelineStatus(
    val total: Int = 0,
    val planned: Int = 0,
    val taught: Int = 0,
    val approved: Int = 0,
    val returned: Int = 0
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
    val homework: String = "",
    val syncStatus: String = "local",
    val reason: String = "",
    val nextAction: String = "",
    val documentStatus: String = "Draft",
    val reviewStatus: String = "",
    val reviewComment: String = ""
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
    val lessonNum: Int = 0,
    val previousKnowledge: String = "",
    val differentiation: String = "",
    val documentStatus: String = "Draft",
    val editingId: String = ""
)

data class RecordFormState(
    val subj: String = "",
    val from: String = "",
    val week: String = "Week 1",
    val weekNum: Int = 0,
    val date: String = "",
    val lesson: String = "",
    val status: String = "Fully covered",
    val strand: String = "",
    val work: String = "",
    val reflect: String = "",
    val schemeId: String = "",
    val lessonPlanId: String = "",
    val topic: String = "",
    val subStrand: String = "",
    val classSize: String = "",
    val absences: String = "",
    val homework: String = "",
    val reason: String = "",
    val nextAction: String = "",
    val documentStatus: String = "Draft",
    val editingId: String = ""
)

enum class PipelineStage {
    NOT_PLANNED,
    PLANNED,
    NEEDS_FOLLOW_UP,
    TAUGHT,
    RETURNED,
    APPROVED
}

data class PipelineLessonItem(
    val scheme: SchemeEntry,
    val lessonPlan: LessonPlanEntry?,
    val record: RecordOfWorkEntry?,
    val stage: PipelineStage
)

object ElimuUtils {
    private val kenyaLocale = Locale("en", "KE")

    fun isFullyCoveredStatus(status: String): Boolean =
        status.equals("Fully covered", ignoreCase = true) || status.equals("Taught", ignoreCase = true)

    fun isPartiallyCoveredStatus(status: String): Boolean =
        status.equals("Partially covered", ignoreCase = true)

    fun needsCarryOverStatus(status: String): Boolean =
        status.equals("Partially covered", ignoreCase = true) ||
            status.equals("Not taught", ignoreCase = true) ||
            status.equals("Rescheduled", ignoreCase = true)

    fun buildPipelineItems(
        schemes: List<SchemeEntry>,
        plans: List<LessonPlanEntry>,
        records: List<RecordOfWorkEntry>
    ): List<PipelineLessonItem> = schemes
        .sortedWith(compareBy({ it.weekNum }, { it.lesson.toIntOrNull() ?: 1 }))
        .map { scheme ->
            val matchedPlan = plans.lastOrNull { p ->
                (p.schemeId.isNotBlank() && p.schemeId == scheme.id) ||
                    (p.className == scheme.className &&
                        p.subject == scheme.subject &&
                        p.weekNum > 0 &&
                        p.weekNum == scheme.weekNum &&
                        p.lessonNum.toString() == scheme.lesson.trim())
            }
            val matchedRecord = records.lastOrNull { r ->
                (r.schemeId.isNotBlank() && r.schemeId == scheme.id) ||
                    (matchedPlan != null && r.lessonPlanId.isNotBlank() && r.lessonPlanId == matchedPlan.id) ||
                    (r.className == scheme.className &&
                        r.subject == scheme.subject &&
                        r.weekNum == scheme.weekNum &&
                        r.lesson.trim() == scheme.lesson.trim())
            }
            val stage = when {
                matchedRecord?.reviewStatus.equals("returned", ignoreCase = true) -> PipelineStage.RETURNED
                matchedRecord?.reviewStatus.equals("approved", ignoreCase = true) -> PipelineStage.APPROVED
                matchedRecord != null && needsCarryOverStatus(matchedRecord.status) -> PipelineStage.NEEDS_FOLLOW_UP
                matchedRecord != null -> PipelineStage.TAUGHT
                matchedPlan != null -> PipelineStage.PLANNED
                else -> PipelineStage.NOT_PLANNED
            }
            PipelineLessonItem(
                scheme = scheme,
                lessonPlan = matchedPlan,
                record = matchedRecord,
                stage = stage
            )
        }

    fun buildLessonDevelopmentDraft(experiences: String, topicFallback: String): String {
        val expLines = experiences
            .lines()
            .map { it.trim().removePrefix("•").removePrefix("-").trim() }
            .filter { it.isNotBlank() && !it.startsWith("The learner is guided", ignoreCase = true) }
        if (expLines.isEmpty()) {
            val topic = topicFallback.ifBlank { "the lesson topic" }
            return "Step 1 (10 min): Teacher introduces $topic and models key examples.\n" +
                "Step 2 (15 min): Learners explore activities in pairs or small groups.\n" +
                "Step 3 (10 min): Learners share findings and complete guided practice."
        }
        return expLines.take(3).mapIndexed { index, step ->
            val duration = when (index) {
                0 -> "10 min"
                1 -> "15 min"
                else -> "10 min"
            }
            "Step ${index + 1} ($duration): $step"
        }.joinToString("\n")
    }

    fun createOfflineLessonPlan(
        scheme: SchemeEntry,
        dateIso: String = todayIso(),
        time: String = "",
        competencies: String = "",
        values: String = "",
        pcis: String = "",
        defaultTerm: String = "Term 3",
        planId: String = UUID.randomUUID().toString()
    ): LessonPlanEntry {
        val leadKiq = scheme.kiq.lines().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        val topicLabel = scheme.subStrand.ifBlank { scheme.strand.ifBlank { scheme.subject } }
        return LessonPlanEntry(
            id = planId,
            className = scheme.className,
            subject = scheme.subject,
            date = dateIso.ifBlank { todayIso() },
            time = time,
            boys = "",
            girls = "",
            strand = scheme.strand,
            subStrand = scheme.subStrand,
            outcomes = scheme.outcomes,
            kiq = scheme.kiq,
            competencies = competencies,
            values = values,
            pcis = pcis,
            resources = scheme.resources,
            organisation = "Whole class introduction, pairs and small groups, individual practice",
            introduction = if (leadKiq.isNotBlank()) {
                "Review previous lesson and pose key inquiry question: $leadKiq (5 min)."
            } else {
                "Review prior learning and introduce $topicLabel (5 min)."
            },
            development = buildLessonDevelopmentDraft(scheme.experiences, topicLabel),
            conclusion = "Summarise key learning points and check understanding through quick oral questions (5 min).",
            summary = "Key concepts on $topicLabel.",
            extendedActivities = "Learners apply $topicLabel at home using locally available resources.",
            assessment = scheme.assessment.ifBlank { "Observation, oral questioning, and learner work" },
            reflection = "",
            schemeId = scheme.id,
            term = scheme.term.ifBlank { defaultTerm },
            weekNum = scheme.weekNum.coerceAtLeast(1),
            lessonNum = scheme.lesson.toIntOrNull() ?: 1,
            syncStatus = "local",
            previousKnowledge = "Prior experiences in ${scheme.strand.ifBlank { scheme.subject }}.",
            differentiation = "Provide concrete aids and peer support for AE/BE learners; enrichment task for EE learners.",
            documentStatus = "Draft"
        )
    }

    fun createOfflineRecordOfWork(
        scheme: SchemeEntry?,
        plan: LessonPlanEntry?,
        dateIso: String = todayIso(),
        classSize: Int = 0,
        absences: Int? = null,
        remarks: String = "Taught as planned. Outcomes achieved.",
        recordId: String = UUID.randomUUID().toString()
    ): RecordOfWorkEntry {
        val className = scheme?.className ?: plan?.className.orEmpty()
        val subject = scheme?.subject ?: plan?.subject.orEmpty()
        val strand = scheme?.strand ?: plan?.strand.orEmpty()
        val subStrand = scheme?.subStrand ?: plan?.subStrand.orEmpty()
        val weekNum = (scheme?.weekNum ?: plan?.weekNum ?: 1).coerceAtLeast(1)
        val lesson = scheme?.lesson?.ifBlank { null }
            ?: plan?.lessonNum?.takeIf { it > 0 }?.toString()
            ?: "1"
        val strandJoined = if (strand.isNotBlank() && subStrand.isNotBlank()) {
            "$strand \u203A $subStrand"
        } else {
            subStrand.ifBlank { strand }
        }
        val topicLabel = subStrand.ifBlank { strand.ifBlank { subject } }
        return RecordOfWorkEntry(
            id = recordId,
            className = className,
            subject = subject,
            week = "Week $weekNum",
            weekNum = weekNum,
            date = dateIso.ifBlank { todayIso() },
            lesson = lesson,
            status = "Fully covered",
            strand = strandJoined,
            work = "Covered $topicLabel.",
            reflect = plan?.reflection?.takeIf { it.isNotBlank() } ?: remarks,
            signed = "",
            schemeId = scheme?.id ?: plan?.schemeId.orEmpty(),
            lessonPlanId = plan?.id.orEmpty(),
            topic = topicLabel,
            subStrand = subStrand,
            classSize = classSize.takeIf { it > 0 }?.toString().orEmpty(),
            absences = absences?.toString().orEmpty(),
            homework = plan?.extendedActivities?.takeIf { it.isNotBlank() }
                ?: "Complete practice exercise from textbook or workbook.",
            syncStatus = "local",
            documentStatus = "Draft"
        )
    }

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

    fun subBandLevel(score: Int?): String {
        if (score == null) return ""
        return when {
            score >= 90 -> "EE1"
            score >= 75 -> "EE2"
            score >= 62 -> "ME1"
            score >= 50 -> "ME2"
            score >= 38 -> "AE1"
            score >= 25 -> "AE2"
            score >= 12 -> "BE1"
            else -> "BE2"
        }
    }

    fun subBandScore(level: String): Int? = when (level.trim().uppercase()) {
        "EE" -> 88
        "ME" -> 65
        "AE" -> 40
        "BE" -> 20
        "EE1" -> 95
        "EE2" -> 82
        "ME1" -> 68
        "ME2" -> 55
        "AE1" -> 43
        "AE2" -> 30
        "BE1" -> 18
        "BE2" -> 6
        else -> null
    }

    fun levelFullName(level: String): String = when (level.uppercase()) {
        "EE" -> "Exceeding expectations"
        "EE1" -> "Exceeding expectations 1 (Exceptional)"
        "EE2" -> "Exceeding expectations 2 (High)"
        "ME" -> "Meeting expectations"
        "ME1" -> "Meeting expectations 1 (Strong)"
        "ME2" -> "Meeting expectations 2 (Standard)"
        "AE" -> "Approaching expectations"
        "AE1" -> "Approaching expectations 1 (Developing)"
        "AE2" -> "Approaching expectations 2 (Emerging)"
        "BE" -> "Below expectations"
        "BE1" -> "Below expectations 1 (Foundational)"
        "BE2" -> "Below expectations 2 (Needs intensive support)"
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

    fun currentYear(): Int {
        return Calendar.getInstance().get(Calendar.YEAR)
    }

    fun currentTermLabel(): String {
        val month = Calendar.getInstance().get(Calendar.MONTH)
        val termNum = (month / 4 + 1).coerceIn(1, 3)
        return "Term $termNum ${currentYear()}"
    }

    fun sameTerm(a: String, b: String): Boolean {
        val normA = a.trim().lowercase()
        val normB = b.trim().lowercase()
        if (normA == normB) return true
        val numA = Regex("term\\s*(\\d+)").find(normA)?.groupValues?.getOrNull(1)
        val numB = Regex("term\\s*(\\d+)").find(normB)?.groupValues?.getOrNull(1)
        if (numA == null || numB == null || numA != numB) return false
        val yearA = Regex("(20\\d{2})").find(normA)?.groupValues?.getOrNull(1)
        val yearB = Regex("(20\\d{2})").find(normB)?.groupValues?.getOrNull(1)
        return yearA == null || yearB == null || yearA == yearB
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
