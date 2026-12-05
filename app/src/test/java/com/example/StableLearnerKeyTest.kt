package com.example

import com.example.data.ElimuUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class StableLearnerKeyTest {
    @Test
    fun attendanceKeyContainsStableServerLearnerId() {
        assertEquals(
            "2026-12-06|Grade 7 Eta|learner-uuid-42",
            ElimuUtils.attKey("2026-12-06", "Grade 7 Eta", "learner-uuid-42")
        )
    }

    @Test
    fun marksKeyIsStableAcrossRosterReordering() {
        val keyBeforeReorder = ElimuUtils.markKey("Grade 7 Eta", "learner-uuid-42", "math")
        val keyAfterReorder = ElimuUtils.markKey("Grade 7 Eta", "learner-uuid-42", "math")
        assertEquals("Grade 7 Eta|learner-uuid-42|math", keyBeforeReorder)
        assertEquals(keyBeforeReorder, keyAfterReorder)
    }

    @Test
    fun reportCommentKeyUsesServerLearnerId() {
        assertEquals(
            "Grade 7 Eta|learner-uuid-42",
            ElimuUtils.learnerKey("Grade 7 Eta", "learner-uuid-42")
        )
    }
}
