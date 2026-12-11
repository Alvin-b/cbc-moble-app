package com.example.data

import com.example.ui.mergeServerLessonPlans
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewContractTest {
    @Test
    fun reviewPayloadUsesTheBackendIdsAndStatusContract() {
        val payload = reviewRecordPayload("record-123", "approved", "Looks good")

        assertEquals("record-123", payload.getJSONArray("ids").getString(0))
        assertEquals("approved", payload.getString("status"))
        assertEquals("Looks good", payload.getString("comment"))
        assertFalse(payload.has("recordId"))
        assertFalse(payload.has("decision"))
    }

    @Test
    fun reviewResponseMustConfirmAtLeastOneUpdate() {
        assertTrue(reviewRecordResult("record-123", JSONObject("{\"updated\":1}")).created)
        val unchanged = reviewRecordResult("record-123", JSONObject("{\"updated\":0}"))
        assertFalse(unchanged.created)
        assertEquals("No records were updated", unchanged.message)
    }

    @Test
    fun queuedWorkIsRestoredOnlyForTheSameStaffAccountAndBackend() {
        assertTrue(isSameTeacherAccount("staff-1", "https://school.example", "staff-1", "https://school.example/"))
        assertFalse(isSameTeacherAccount("staff-1", "https://school.example", "staff-2", "https://school.example"))
        assertFalse(isSameTeacherAccount("staff-1", "https://school.example", "staff-1", "https://other.example"))
        assertFalse(isSameTeacherAccount(null, "https://school.example", "staff-1", "https://school.example"))
    }

    @Test
    fun nestedServerLessonPlanSectionsAreMappedAndSyncedIdIsNormalized() {
        val plan = JSONObject("""
            {
              "id":"lp_sync_mobile-plan-001","stream":"Grade 1 A","subjectId":"math_p",
              "lessonDate":"2026-12-12","topic":"Counting","term":"Term 1","week":3,"lesson":2,
              "strand":"Numbers","content":{
                "sec1":"Count objects","sec2":"How many?","sec3":"Communication",
                "sec4":"Responsibility","sec5":"Citizenship","sec6":"Counters",
                "sec7":"Warm-up","sec8":"Pair activity","sec9":"Share back",
                "sec10":"Extra practice","sec11":"Counting recap","sec12":"Learners understood",
                "sec13":"Pairs","sec14":"Teacher observation","metaTime":"08:00",
                "metaBoys":"12","metaGirls":"13"
              }
            }
        """.trimIndent())

        val entry = requireNotNull(parseLessonPlanEntry(plan, "Grade 1 A", "Mathematics"))
        assertEquals("mobile-plan-001", entry.id)
        assertEquals("Count objects", entry.outcomes)
        assertEquals("How many?", entry.kiq)
        assertEquals("Communication", entry.competencies)
        assertEquals("Pair activity", entry.development)
        assertEquals("Teacher observation", entry.assessment)
        assertEquals("08:00", entry.time)
        assertEquals("12", entry.boys)
        assertEquals("13", entry.girls)
        assertEquals("synced", entry.syncStatus)

        val merged = mergeServerLessonPlans(
            "Grade 1 A", "Mathematics", listOf(entry), listOf(entry.copy(syncStatus = "synced"))
        )
        assertEquals(listOf("mobile-plan-001"), merged.map { it.id })
    }

    @Test
    fun syncRequestsAreSplitAtTheBackendTwoHundredItemLimit() {
        val items = List(201) { index -> JSONObject().put("id", "item-$index") }

        val chunks = syncItemChunks(items)

        assertEquals(listOf(200, 1), chunks.map { it.size })
        assertEquals("item-200", chunks.last().single().getString("id"))
    }
}
