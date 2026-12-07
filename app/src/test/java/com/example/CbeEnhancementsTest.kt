package com.example

import com.example.data.CbePathwaySummary
import com.example.data.CurriculumData
import com.example.data.ElimuPrintUtils
import com.example.data.ElimuUtils
import com.example.data.LessonPlanEntry
import com.example.data.RecordOfWorkEntry
import com.example.data.ReportCardPrintData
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
            reflection = "Learners grasped concept"
        )
        val planHtml = ElimuPrintUtils.lessonPlanPrintHtml("Elimu <Primary>", "Tr. Jane", plan)
        assertTrue(planHtml.contains("CBC / CBE OFFICIAL LESSON PLAN"))
        assertTrue(planHtml.contains("Elimu &lt;Primary&gt;"))
        assertTrue(planHtml.contains("Work through examples &lt;guided&gt;"))

        val record = RecordOfWorkEntry(
            id = "rw1",
            className = "Grade 7 Eta",
            subject = "Mathematics",
            week = "Week 1",
            weekNum = 1,
            date = "2026-10-12",
            lesson = "1",
            status = "Taught",
            strand = "1.0 Numbers",
            work = "Covered place value & rounding",
            reflect = "Good engagement",
            signed = "Tr. Jane",
            homework = "Exercise 1B"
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
}
