package com.example

import com.example.data.AttendanceStatus
import com.example.data.LessonPlanEntry
import com.example.data.RecordOfWorkEntry
import com.example.data.SyncBatchOutcome
import com.example.data.SyncOutboxItem
import com.example.ui.mergeServerAttendance
import com.example.ui.mergeServerLessonPlans
import com.example.ui.mergeServerMarks
import com.example.ui.mergeServerRecords
import com.example.ui.reconcileAttendanceOutbox
import com.example.ui.reconcileMarksOutbox
import com.example.ui.transitionOutboxSnapshot
import com.example.ui.syncCategoriesIndependently
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.test.runTest

class SyncMergeTest {
    @Test
    fun failedCategoryDoesNotBlockSubsequentSyncCategories() = runTest {
        var laterCategoryRan = false
        val outcomes = syncCategoriesIndependently(listOf(
            { throw IOException("temporary network failure") },
            {
                laterCategoryRan = true
                SyncBatchOutcome(syncedCount = 1, unsupported = false, syncedIds = setOf("observation-1"))
            }
        ))

        assertTrue(laterCategoryRan)
        assertEquals("temporary network failure", outcomes.first().error)
        assertEquals(setOf("observation-1"), outcomes.last().syncedIds)
    }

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

    @Test
    fun lessonPlanMergePreservesLocalUnsyncedAndOtherSubjects() {
        val otherSubjectPlan = LessonPlanEntry(
            id = "lp-sci", className = "Grade 7 Eta", subject = "Integrated Science",
            date = "2026-10-12", time = "", boys = "", girls = "", strand = "Matter",
            subStrand = "States", outcomes = "", kiq = "", competencies = "", values = "",
            pcis = "", resources = "", organisation = "", introduction = "", development = "",
            conclusion = "", summary = "", extendedActivities = "", assessment = "", reflection = "",
            syncStatus = "synced"
        )
        val localDraft = otherSubjectPlan.copy(id = "lp-local", subject = "Mathematics", syncStatus = "local")
        val oldSynced = otherSubjectPlan.copy(id = "lp-srv", subject = "Mathematics", subStrand = "Old", syncStatus = "synced")
        val remote = listOf(
            otherSubjectPlan.copy(id = "lp-local", subject = "Mathematics", subStrand = "Server overwrite", syncStatus = "synced"),
            otherSubjectPlan.copy(id = "lp-srv", subject = "Mathematics", subStrand = "New", syncStatus = "synced"),
            otherSubjectPlan.copy(id = "lp-new", subject = "Mathematics", subStrand = "Backend Auto", syncStatus = "synced")
        )

        val merged = mergeServerLessonPlans("Grade 7 Eta", "Mathematics", remote, listOf(otherSubjectPlan, localDraft, oldSynced))
        assertEquals(listOf("lp-sci", "lp-local", "lp-srv", "lp-new"), merged.map { it.id })
        assertEquals("local", merged.first { it.id == "lp-local" }.syncStatus)
        assertEquals("New", merged.first { it.id == "lp-srv" }.subStrand)
    }

    @Test
    fun recordsMergePreservesLocalUnsyncedAndUpdatesRemoteReviewStatus() {
        val base = RecordOfWorkEntry(
            id = "r1", className = "Grade 7 Eta", subject = "Mathematics",
            week = "Week 1", weekNum = 1, date = "2026-10-12", lesson = "1",
            status = "Fully covered", strand = "Numbers", work = "Whole numbers",
            reflect = "", signed = "", syncStatus = "synced"
        )
        val localUnsynced = base.copy(id = "r-local", syncStatus = "local")
        val remote = listOf(base.copy(reviewStatus = "returned", reviewComment = "Add reflection"))

        val merged = mergeServerRecords("Grade 7 Eta", "Mathematics", remote, listOf(base, localUnsynced))
        assertEquals(listOf("r-local", "r1"), merged.map { it.id })
        assertEquals("returned", merged.first { it.id == "r1" }.reviewStatus)
        assertEquals("Add reflection", merged.first { it.id == "r1" }.reviewComment)
    }
}
