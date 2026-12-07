package com.example

import com.example.data.AttendanceStatus
import com.example.data.SyncOutboxItem
import com.example.ui.mergeServerAttendance
import com.example.ui.mergeServerMarks
import com.example.ui.reconcileAttendanceOutbox
import com.example.ui.reconcileMarksOutbox
import com.example.ui.transitionOutboxSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncMergeTest {
    @Test
    fun staleInFlightCompletionDoesNotTransitionNewerSameKeyEdit() {
        val sending = SyncOutboxItem("marks", "class|learner|math", "learner", subjectId = "math", value = 40, status = "sending")
        val newerEdit = sending.copy(value = 85, status = "pending")

        assertEquals(listOf(newerEdit), transitionOutboxSnapshot(listOf(newerEdit), sending, sending.copy(status = "submitted")))
    }

    @Test
    fun matchingInFlightSnapshotCanTransitionToSubmitted() {
        val sending = SyncOutboxItem("attendance", "day|class|learner", "learner", value = 1, status = "sending")

        assertEquals(
            listOf(sending.copy(status = "submitted")),
            transitionOutboxSnapshot(listOf(sending), sending, sending.copy(status = "submitted")),
        )
    }

    @Test
    fun serverAttendanceWinsForCleanRecordsAndPendingLocalEditsRemainVisible() {
        val server = mapOf(
            "day|class|clean" to AttendanceStatus.PRESENT,
            "day|class|edited" to AttendanceStatus.PRESENT,
        )
        val local = mapOf(
            "day|class|clean" to AttendanceStatus.ABSENT,
            "day|class|edited" to AttendanceStatus.ABSENT,
            "day|class|device-only" to AttendanceStatus.ABSENT,
        )
        val outbox = listOf(
            SyncOutboxItem("attendance", "day|class|edited", "edited", status = "failed"),
            SyncOutboxItem("attendance", "day|class|device-only", "device-only", status = "device-only"),
        )

        assertEquals(
            mapOf(
                "day|class|clean" to AttendanceStatus.PRESENT,
                "day|class|edited" to AttendanceStatus.ABSENT,
                "day|class|device-only" to AttendanceStatus.ABSENT,
            ),
            mergeServerAttendance(server, local, outbox),
        )
    }

    @Test
    fun serverMarksWinUnlessRecordIsQueuedForSync() {
        val server = mapOf("class|learner|math" to 72, "class|learner|science" to 88)
        val local = mapOf("class|learner|math" to 35, "class|learner|science" to 60)
        val outbox = listOf(SyncOutboxItem("marks", "class|learner|math", "learner", subjectId = "math", value = 35, status = "pending"))

        assertEquals(
            mapOf("class|learner|math" to 35, "class|learner|science" to 88),
            mergeServerMarks(server, local, outbox),
        )
    }

    @Test
    fun attendanceReadBackClearsMatchingSubmissionAndKeepsMismatchRetryable() {
        val outbox = listOf(
            SyncOutboxItem("attendance", "day|class|confirmed", "confirmed", value = 0, status = "submitted"),
            SyncOutboxItem("attendance", "day|class|mismatch", "mismatch", value = 1, status = "submitted"),
        )

        assertEquals(
            listOf(outbox[1].copy(status = "failed", error = "The latest school-server read-back did not confirm this value. Review and retry if appropriate.")),
            reconcileAttendanceOutbox(
                mapOf("day|class|confirmed" to AttendanceStatus.PRESENT, "day|class|mismatch" to AttendanceStatus.PRESENT),
                outbox,
            ),
        )
    }

    @Test
    fun marksReadBackClearsOnlyMatchingSubmission() {
        val outbox = listOf(
            SyncOutboxItem("marks", "class|confirmed|math", "confirmed", subjectId = "math", value = 75, status = "submitted"),
            SyncOutboxItem("marks", "class|mismatch|math", "mismatch", subjectId = "math", value = 35, status = "submitted"),
        )

        assertEquals(
            listOf(outbox[1].copy(status = "failed", error = "The latest school-server read-back did not confirm this value. Review and retry if appropriate.")),
            reconcileMarksOutbox(mapOf("class|confirmed|math" to 75, "class|mismatch|math" to 72), outbox),
        )
    }
}
