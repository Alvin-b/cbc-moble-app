package com.example

import com.example.data.CbePathwaySummary
import com.example.data.CurriculumData
import com.example.data.ElimuPrintUtils
import com.example.data.ElimuUtils
import com.example.data.LessonPlanEntry
import com.example.data.PipelineStage
import com.example.data.PlanFormState
import com.example.data.RecordFormState
import com.example.data.RecordOfWorkEntry
import com.example.data.ReportCardPrintData
import com.example.data.SchemeEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CbeEnhancementsTest {

    @Test
    fun sameTerm_matchesWithOrWithoutYear() {
        assertTrue(ElimuUtils.sameTerm("Term 3", "Term 3 2026"))
        assertTrue(ElimuUtils.sameTerm("term 2 2026", "TERM 2"))
        assertTrue(ElimuUtils.sameTerm("Term 1 2026", "Term 1 2026"))
        assertFalse(ElimuUtils.sameTerm("Term 1 2026", "Term 2 2026"))
        assertFalse(ElimuUtils.sameTerm("Term 3 2025", "Term 3 2026"))
    }

    @Test
    fun subBandLevel_coversAllKnecEightPointBoundaries() {
        assertEquals("", ElimuUtils.subBandLevel(null))
        assertEquals("EE1", ElimuUtils.subBandLevel(100))
        assertEquals("EE1", ElimuUtils.subBandLevel(90))
        assertEquals("EE2", ElimuUtils.subBandLevel(89))
        assertEquals("EE2", ElimuUtils.subBandLevel(75))
        assertEquals("ME1", ElimuUtils.subBandLevel(74))
        assertEquals("ME1", ElimuUtils.subBandLevel(62))
        assertEquals("ME2", ElimuUtils.subBandLevel(61))
        assertEquals("ME2", ElimuUtils.subBandLevel(50))
        assertEquals("AE1", ElimuUtils.subBandLevel(49))
        assertEquals("AE1", ElimuUtils.subBandLevel(38))
        assertEquals("AE2", ElimuUtils.subBandLevel(37))
        assertEquals("AE2", ElimuUtils.subBandLevel(25))
        assertEquals("BE1", ElimuUtils.subBandLevel(24))
        assertEquals("BE1", ElimuUtils.subBandLevel(12))
        assertEquals("BE2", ElimuUtils.subBandLevel(11))
        assertEquals("BE2", ElimuUtils.subBandLevel(0))
    }

    @Test
    fun subBandScore_roundTripsWithFourAndEightPointRubrics() {
        val bands = listOf("EE1", "EE2", "ME1", "ME2", "AE1", "AE2", "BE1", "BE2")
        bands.forEach { band ->
            val score = ElimuUtils.subBandScore(band)
            assertTrue("Expected non-null score for $band", score != null)
            assertEquals(band, ElimuUtils.subBandLevel(score))
            assertEquals(band.take(2), ElimuUtils.performanceLevel(score))
        }
        assertEquals("EE", ElimuUtils.performanceLevel(ElimuUtils.subBandScore("EE")))
        assertEquals("ME", ElimuUtils.performanceLevel(ElimuUtils.subBandScore("ME")))
        assertEquals("AE", ElimuUtils.performanceLevel(ElimuUtils.subBandScore("AE")))
        assertEquals("BE", ElimuUtils.performanceLevel(ElimuUtils.subBandScore("BE")))
        assertNull(ElimuUtils.subBandScore("UNKNOWN"))
    }

    @Test
    fun curriculumSubjectsAndPwperAllocations_matchKicdStructure() {
        assertEquals(5, CurriculumData.subjectsForClass("PP1 Alpha").size)
        assertEquals(5, CurriculumData.subjectsForClass("PP2 Beta").size)
        assertEquals(7, CurriculumData.subjectsForClass("Grade 1 Alpha").size)
        assertEquals(7, CurriculumData.subjectsForClass("Grade 3 Gamma").size)
        assertEquals(8, CurriculumData.subjectsForClass("Grade 4 Gamma").size)
        assertEquals(8, CurriculumData.subjectsForClass("Grade 6 Beta").size)
        assertEquals(9, CurriculumData.subjectsForClass("Grade 7 Eta").size)
        assertEquals(9, CurriculumData.subjectsForClass("Grade 9 Beta").size)

        assertEquals(5, CurriculumData.recommendedLessonsPerWeek("PP1 Alpha", "Language Activities"))
        assertEquals(2, CurriculumData.recommendedLessonsPerWeek("Grade 2 Beta", "Indigenous Language"))
        assertEquals(4, CurriculumData.recommendedLessonsPerWeek("Grade 5 Alpha", "Agriculture & Nutrition"))
        assertEquals(4, CurriculumData.recommendedLessonsPerWeek("Grade 8 Alpha", "Pre-Technical Studies"))
        assertNull(CurriculumData.recommendedLessonsPerWeek("Grade 8 Alpha", "Nonexistent Area"))
    }

    @Test
    fun pathwayAndRemediationSuggestions_returnValidGuidance() {
        assertEquals("STEM", CurriculumData.pathwayCategoryFor("Integrated Science"))
        assertEquals("STEM", CurriculumData.pathwayCategoryFor("math"))
        assertEquals("Arts & Sports Science", CurriculumData.pathwayCategoryFor("Creative Arts & Sports"))
        assertEquals("Social Sciences", CurriculumData.pathwayCategoryFor("Kiswahili"))

        val tips = CurriculumData.remediationSuggestionsFor("Grade 7", "Agriculture & Nutrition")
        assertTrue(tips.isNotEmpty())
        assertTrue(tips.size <= 3)

        val fallbackTips = CurriculumData.remediationSuggestionsFor("Grade 7", "Unknown Area")
        assertEquals(3, fallbackTips.size)
        assertTrue(fallbackTips.first().contains("Unknown Area"))
    }

    @Test
    fun printUtils_escapesHtmlAndFormatsAllOfficialOutputs() {
        val escaped = ElimuPrintUtils.htmlEscape("<script>alert(\"A & B's\")</script>")
        assertEquals("&lt;script&gt;alert(&quot;A &amp; B&#39;s&quot;)&lt;/script&gt;", escaped)
        assertFalse(escaped.contains("<script>"))

        val plan = LessonPlanEntry(
            id = "lp1",
            className = "Grade 7 Eta",
            subject = "Mathematics",
            date = "2026-10-12",
            time = "8:20 AM - 9:00 AM",
            boys = "18",
            girls = "20",
            strand = "1.0 Numbers",
            subStrand = "1.1 Whole Numbers",
            outcomes = "Read & write whole numbers",
            kiq = "How do we apply place value?",
            competencies = "Critical thinking",
            values = "Responsibility",
            pcis = "Financial literacy",
            resources = "Number cards",
            organisation = "Group pairs",
            introduction = "Review place value",
            development = "Work through examples <guided>",
            conclusion = "Exit check",
            summary = "Key rules",
            extendedActivities = "Home practice",
            assessment = "Oral quiz",
            reflection = "Learners grasped concept",
            previousKnowledge = "Counting up to 10,000",
            differentiation = "Provide number blocks for AE/BE learners",
            documentStatus = "Confirmed"
        )
        val planHtml = ElimuPrintUtils.lessonPlanPrintHtml("Elimu <Primary>", "Tr. Jane", plan)
        assertTrue(planHtml.contains("CBC / CBE OFFICIAL LESSON PLAN"))
        assertTrue(planHtml.contains("Elimu &lt;Primary&gt;"))
        assertTrue(planHtml.contains("Work through examples &lt;guided&gt;"))
        assertTrue(planHtml.contains("Counting up to 10,000"))
        assertTrue(planHtml.contains("Provide number blocks for AE/BE learners"))
        assertTrue(planHtml.contains("Confirmed"))

        val record = RecordOfWorkEntry(
            id = "rw1",
            className = "Grade 7 Eta",
            subject = "Mathematics",
            week = "Week 1",
            weekNum = 1,
            date = "2026-10-12",
            lesson = "1",
            status = "Partially covered",
            strand = "1.0 Numbers",
            work = "Covered place value & rounding",
            reflect = "Good engagement",
            signed = "Tr. Jane",
            homework = "Exercise 1B",
            reason = "Time was insufficient",
            nextAction = "Continue remaining activity in next lesson",
            documentStatus = "Confirmed",
            reviewStatus = "approved",
            reviewComment = "Well sequenced follow-up"
        )
        val recordsHtml = ElimuPrintUtils.recordsOfWorkPrintHtml(
            school = "Elimu Academy",
            teacher = "Tr. Jane",
            className = "Grade 7 Eta",
            subject = "Mathematics",
            term = "Term 3",
            records = listOf(record)
        )
        assertTrue(recordsHtml.contains("RECORDS OF WORK COVERED"))
        assertTrue(recordsHtml.contains("Covered place value &amp; rounding"))
        assertTrue(recordsHtml.contains("Exercise 1B"))
        assertTrue(recordsHtml.contains("Time was insufficient"))
        assertTrue(recordsHtml.contains("Continue remaining activity in next lesson"))
        assertTrue(recordsHtml.contains("HOD review: Well sequenced follow-up"))
        assertTrue(recordsHtml.contains("HOD: approved"))
        assertTrue(recordsHtml.contains("Headteacher / DOS Check"))

        assertTrue(ElimuUtils.isFullyCoveredStatus("Fully covered"))
        assertTrue(ElimuUtils.isFullyCoveredStatus("Taught"))
        assertFalse(ElimuUtils.isFullyCoveredStatus("Partially covered"))
        assertTrue(ElimuUtils.isPartiallyCoveredStatus("Partially covered"))
        assertTrue(ElimuUtils.needsCarryOverStatus("Partially covered"))
        assertTrue(ElimuUtils.needsCarryOverStatus("Not taught"))
        assertTrue(ElimuUtils.needsCarryOverStatus("Rescheduled"))
        assertFalse(ElimuUtils.needsCarryOverStatus("Fully covered"))

        val reportHtml = ElimuPrintUtils.reportCardPrintHtml(
            ReportCardPrintData(
                schoolName = "Elimu Academy",
                teacherName = "Tr. Jane",
                className = "Grade 7 Eta",
                learnerName = "Achieng Otieno",
                term = "Term 3 2026",
                average = 78,
                overallLevel = "EE",
                subBand = "EE2",
                attendancePercent = 95,
                presentDays = 19,
                recordedDays = 20,
                subjectRows = listOf(Triple("Mathematics", 82, 80)),
                competencies = listOf("Critical thinking"),
                values = listOf("Respect"),
                evidenceItems = emptyList(),
                pathway = CbePathwaySummary(
                    stemAvg = 81,
                    socialAvg = 74,
                    artsAvg = 76,
                    recommendedPathway = "STEM",
                    cslCount = 2,
                    sbaAvg = 80,
                    kjseaProjectedAvg = 79
                ),
                supportTips = listOf("Keep practicing word problems."),
                teacherComment = "Consistent effort."
            )
        )
        assertTrue(reportHtml.contains("CBE LEARNER REPORT CARD"))
        assertTrue(reportHtml.contains("Senior School Pathway Readiness"))
        assertTrue(reportHtml.contains("<th>SBA</th>"))
        assertTrue(reportHtml.contains("EE2"))

        val brief = ElimuPrintUtils.parentProgressBriefText(
            school = "Elimu Academy",
            className = "Grade 4 Gamma",
            learnerName = "Imani Wekesa",
            term = "Term 3 2026",
            average = 42,
            overallLevel = "AE",
            subBand = "AE1",
            attendancePct = 88,
            weakAreas = listOf("Mathematics"),
            tips = listOf("Practice multiplication tables daily."),
            teacherComment = "Shows steady effort."
        )
        assertTrue(brief.contains("Parent Progress Brief"))
        assertTrue(brief.contains("AE (AE1)"))
        assertTrue(brief.contains("Areas needing extra support: Mathematics"))
        assertTrue(brief.contains("Suggested home activities (PE&E):"))
    }

    @Test
    fun buildPipelineItems_connectsSchemesPlansAndRecordsAcrossAllStages() {
        val s1 = SchemeEntry(
            id = "sch-1", className = "Grade 7 Eta", subject = "Mathematics",
            week = "Week 1", weekNum = 1, lesson = "1", strand = "Numbers",
            subStrand = "Whole Numbers", outcomes = "Read numbers", experiences = "Discuss",
            kiq = "How?", resources = "Charts", assessment = "Oral", curriculumId = 1
        )
        val s2 = s1.copy(id = "sch-2", weekNum = 1, lesson = "2", subStrand = "Place Value")
        val s3 = s1.copy(id = "sch-3", week = "Week 2", weekNum = 2, lesson = "1", subStrand = "Fractions")
        val s4 = s1.copy(id = "sch-4", week = "Week 2", weekNum = 2, lesson = "2", subStrand = "Decimals")
        val s5 = s1.copy(id = "sch-5", week = "Week 3", weekNum = 3, lesson = "1", subStrand = "Percentages")
        val s6 = s1.copy(id = "sch-6", week = "Week 3", weekNum = 3, lesson = "2", subStrand = "Ratios")

        val planForS2 = LessonPlanEntry(
            id = "lp-2", className = "Grade 7 Eta", subject = "Mathematics", date = "2026-10-05",
            time = "8:20", boys = "15", girls = "15", strand = "Numbers", subStrand = "Place Value",
            outcomes = "", kiq = "", competencies = "", values = "", pcis = "", resources = "",
            organisation = "", introduction = "", development = "", conclusion = "", summary = "",
            extendedActivities = "", assessment = "", reflection = "",
            schemeId = "sch-2", weekNum = 1, lessonNum = 2
        )
        // Fallback match by className + subject + weekNum + lessonNum (empty schemeId)
        val planForS3 = planForS2.copy(
            id = "lp-3", subStrand = "Fractions", schemeId = "", weekNum = 2, lessonNum = 1
        )

        val recTaught = RecordOfWorkEntry(
            id = "rw-3", className = "Grade 7 Eta", subject = "Mathematics",
            week = "Week 2", weekNum = 2, date = "2026-10-06", lesson = "1",
            status = "Fully covered", strand = "Numbers", work = "Covered Fractions",
            reflect = "Good", signed = "", schemeId = "", lessonPlanId = "lp-3"
        )
        val recFollowUp = recTaught.copy(
            id = "rw-4", week = "Week 2", weekNum = 2, lesson = "2",
            status = "Partially covered", schemeId = "sch-4", lessonPlanId = ""
        )
        val recReturned = recTaught.copy(
            id = "rw-5", week = "Week 3", weekNum = 3, lesson = "1",
            status = "Fully covered", schemeId = "sch-5", lessonPlanId = "",
            reviewStatus = "returned", reviewComment = "Add reflection"
        )
        val recApproved = recTaught.copy(
            id = "rw-6", week = "Week 3", weekNum = 3, lesson = "2",
            status = "Fully covered", schemeId = "sch-6", lessonPlanId = "",
            reviewStatus = "approved"
        )

        // Pass unsorted schemes to verify chronological sorting
        val items = ElimuUtils.buildPipelineItems(
            schemes = listOf(s6, s3, s1, s5, s2, s4),
            plans = listOf(planForS2, planForS3),
            records = listOf(recTaught, recFollowUp, recReturned, recApproved)
        )

        assertEquals(listOf("sch-1", "sch-2", "sch-3", "sch-4", "sch-5", "sch-6"), items.map { it.scheme.id })
        assertEquals(PipelineStage.NOT_PLANNED, items[0].stage)
        assertNull(items[0].lessonPlan)
        assertNull(items[0].record)

        assertEquals(PipelineStage.PLANNED, items[1].stage)
        assertEquals("lp-2", items[1].lessonPlan?.id)

        assertEquals(PipelineStage.TAUGHT, items[2].stage)
        assertEquals("lp-3", items[2].lessonPlan?.id)
        assertEquals("rw-3", items[2].record?.id)

        assertEquals(PipelineStage.NEEDS_FOLLOW_UP, items[3].stage)
        assertEquals(PipelineStage.RETURNED, items[4].stage)
        assertEquals(PipelineStage.APPROVED, items[5].stage)

        assertEquals("", PlanFormState().editingId)
        assertEquals("", RecordFormState().editingId)
    }

    @Test
    fun offlinePipelineBuilders_createCompleteLinkedPlanAndRecordAndAdvanceStages() {
        val scheme = SchemeEntry(
            id = "sch-offline-1",
            className = "Grade 5 Alpha",
            subject = "Mathematics",
            week = "Week 3",
            weekNum = 3,
            lesson = "2",
            strand = "Numbers",
            subStrand = "Fractions",
            outcomes = "Identify and represent fractions using models",
            experiences = "• Fold paper strips into equal parts\n• Shade given fractions on fraction charts",
            kiq = "How can we represent parts of a whole?",
            resources = "Paper strips, fraction charts",
            assessment = "Observation and oral questions",
            term = "Term 3",
            curriculumId = 502
        )

        // Stage 1: Before planning
        val beforeItems = ElimuUtils.buildPipelineItems(
            schemes = listOf(scheme),
            plans = emptyList(),
            records = emptyList()
        )
        assertEquals(1, beforeItems.size)
        assertEquals(PipelineStage.NOT_PLANNED, beforeItems.first().stage)

        // Stage 2: Create offline lesson plan from scheme
        val plan = ElimuUtils.createOfflineLessonPlan(
            scheme = scheme,
            dateIso = "2026-10-14",
            time = "9:00 AM - 9:35 AM",
            competencies = "Critical thinking, Collaboration",
            values = "Responsibility",
            pcis = "Financial literacy",
            planId = "lp-offline-1"
        )
        assertEquals("lp-offline-1", plan.id)
        assertEquals("sch-offline-1", plan.schemeId)
        assertEquals(3, plan.weekNum)
        assertEquals(2, plan.lessonNum)
        assertEquals("local", plan.syncStatus)
        assertEquals("Draft", plan.documentStatus)
        assertTrue(plan.introduction.contains("How can we represent parts of a whole?"))
        assertTrue(plan.development.contains("Step 1 (10 min): Fold paper strips into equal parts"))
        assertTrue(plan.development.contains("Step 2 (15 min): Shade given fractions on fraction charts"))
        assertTrue(plan.conclusion.isNotBlank())
        assertTrue(plan.previousKnowledge.contains("Numbers"))
        assertTrue(plan.differentiation.isNotBlank())

        val plannedItems = ElimuUtils.buildPipelineItems(
            schemes = listOf(scheme),
            plans = listOf(plan),
            records = emptyList()
        )
        assertEquals(PipelineStage.PLANNED, plannedItems.first().stage)
        assertEquals("lp-offline-1", plannedItems.first().lessonPlan?.id)

        // Stage 3: Mark taught offline -> creates linked Record of Work
        val planWithReflection = plan.copy(reflection = "Learners folded halves and quarters accurately.")
        val record = ElimuUtils.createOfflineRecordOfWork(
            scheme = scheme,
            plan = planWithReflection,
            dateIso = "2026-10-14",
            classSize = 38,
            absences = 2,
            recordId = "rw-offline-1"
        )
        assertEquals("rw-offline-1", record.id)
        assertEquals("sch-offline-1", record.schemeId)
        assertEquals("lp-offline-1", record.lessonPlanId)
        assertEquals("Fully covered", record.status)
        assertEquals("38", record.classSize)
        assertEquals("2", record.absences)
        assertEquals("Learners folded halves and quarters accurately.", record.reflect)
        assertEquals(plan.extendedActivities, record.homework)
        assertEquals("local", record.syncStatus)

        val taughtItems = ElimuUtils.buildPipelineItems(
            schemes = listOf(scheme),
            plans = listOf(planWithReflection),
            records = listOf(record)
        )
        assertEquals(PipelineStage.TAUGHT, taughtItems.first().stage)
        assertEquals("rw-offline-1", taughtItems.first().record?.id)

        // Fallback draft when experiences are blank
        val emptyScheme = scheme.copy(id = "sch-offline-2", experiences = "", kiq = "", assessment = "")
        val fallbackPlan = ElimuUtils.createOfflineLessonPlan(emptyScheme, planId = "lp-offline-2")
        assertTrue(fallbackPlan.development.contains("Fractions"))
        assertTrue(fallbackPlan.introduction.contains("Fractions"))
        assertEquals("Observation, oral questioning, and learner work", fallbackPlan.assessment)

        // Record created with default remarks when plan reflection is empty
        val fallbackRecord = ElimuUtils.createOfflineRecordOfWork(
            scheme = emptyScheme,
            plan = fallbackPlan,
            classSize = 0,
            absences = null,
            recordId = "rw-offline-2"
        )
        assertEquals("Taught as planned. Outcomes achieved.", fallbackRecord.reflect)
        assertEquals("", fallbackRecord.classSize)
        assertEquals("", fallbackRecord.absences)
    }
}
