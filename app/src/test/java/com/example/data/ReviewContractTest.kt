package com.example.data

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
}
