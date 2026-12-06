package com.example

import com.example.data.SchemeCalendar
import com.example.data.SchemeCurriculumDesign
import com.example.data.SchemeEntry
import com.example.data.SchemeLessonSlot
import com.example.data.fitSchemeLessonCounts
import com.example.data.mergeSchemeDesigns
import com.example.data.parseSchemeBreakWeeks
import com.example.data.schemePrintHtml
import com.example.data.teachingSchemeSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchemeScheduleTest {
    @Test
    fun parsesBreakWeekListsAndRangesLikeWebBuilder() {
        assertEquals(listOf(2, 3, 8, 9), parseSchemeBreakWeeks("8-9, 2-3"))
        assertEquals(emptyList<Int>(), parseSchemeBreakWeeks(""))
        assertNull(parseSchemeBreakWeeks("8, bad"))
        assertNull(parseSchemeBreakWeeks("9-8"))
    }

    @Test
    fun reservesBreaksOccupiedSlotsAndTermEdges() {
        val calendar = SchemeCalendar(
            startWeek = 1,
            endWeek = 3,
            firstLesson = 2,
            lastLesson = 1,
            lessonsPerWeek = 2,
            breakWeeks = listOf(2)
        )
        assertEquals(
            listOf(SchemeLessonSlot(1, 2), SchemeLessonSlot(3, 1)),
            teachingSchemeSlots(calendar, listOf(SchemeLessonSlot(1, 1), SchemeLessonSlot(3, 2)))
        )
    }

    @Test
    fun fitsSelectedSubstrandsWithinFreeCapacity() {
        assertEquals(listOf(3, 2, 2), fitSchemeLessonCounts(listOf(3, 2, 2), 7))
        assertEquals(listOf(1, 1), fitSchemeLessonCounts(listOf(2, 1), 2))
        assertEquals(emptyList<Int>(), fitSchemeLessonCounts(emptyList(), 0))
    }

    @Test
    fun workerSkeletonDoesNotHideCompleteBundledDesignAndNumericOrderIsUsed() {
        fun design(id: String, strand: String, sub: String, outcomes: List<String>, experiences: List<String>) =
            SchemeCurriculumDesign(id, "Grade 1", "math_p", strand, sub, 1, outcomes, experiences, emptyList(), emptyList(), emptyList(), "active")
        val merged = mergeSchemeDesigns(
            worker = listOf(
                design("skeleton", "Measurements", "Mass", emptyList(), emptyList()),
                design("animals", "10.0 Animals", "10.1 Habitats", listOf("o"), listOf("e")),
                design("plants", "2.0 Plants", "2.1 Seeds", listOf("o"), listOf("e"))
            ),
            bundled = listOf(design("complete", "Measurement", "Mass", listOf("outcome"), listOf("experience"))),
            subjectId = "math_p"
        )
        assertEquals(3, merged.size)
        assertEquals("complete", merged.first { it.subStrand == "Mass" }.id)
        assertEquals("2.0 Plants", merged[0].strand)
        assertEquals("10.0 Animals", merged[1].strand)
        assertEquals("Measurement", merged[2].strand)
    }

    @Test
    fun printDocumentContainsWebsiteColumnsAndEscapesSchoolMetadata() {
        val html = schemePrintHtml("School <One>", "Teacher & Co", "Grade 1", "English", "TERM 2", emptyList())
        assertTrue(html.contains("@page{size:landscape"))
        assertTrue(html.contains("SPECIFIC LEARNING OUTCOME"))
        assertTrue(html.contains("School &lt;One&gt;"))
        assertTrue(html.contains("Teacher &amp; Co"))
    }
}
