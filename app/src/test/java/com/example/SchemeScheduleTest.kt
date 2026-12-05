package com.example

import com.example.data.SchemeCalendar
import com.example.data.SchemeLessonSlot
import com.example.data.fitSchemeLessonCounts
import com.example.data.parseSchemeBreakWeeks
import com.example.data.teachingSchemeSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
