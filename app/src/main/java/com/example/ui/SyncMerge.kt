package com.example.ui

import com.example.data.AttendanceStatus
import com.example.data.LessonPlanEntry
import com.example.data.RecordOfWorkEntry
import com.example.data.SyncBatchOutcome
import com.example.data.SyncOutboxItem
import kotlinx.coroutines.CancellationException

private val awaitingReadBackStatuses = setOf("sent", "submitted")

/** Replace an outbox row only if it is still the exact snapshot that was dispatched. */
internal fun transitionOutboxSnapshot(
    outbox: List<SyncOutboxItem>,
    expected: SyncOutboxItem,
    replacement: SyncOutboxItem,
): List<SyncOutboxItem> {
    val index = outbox.indexOf(expected)
    if (index < 0) return outbox
    return outbox.toMutableList().also { it[index] = replacement }
}

internal fun mergeServerAttendance(
    server: Map<String, AttendanceStatus>,
    local: Map<String, AttendanceStatus>,
    outbox: List<SyncOutboxItem>,
): Map<String, AttendanceStatus> {
    val pendingKeys = outbox
        .filter { it.kind == "attendance" && it.status !in awaitingReadBackStatuses }
        .map { it.key }
        .toSet()
    return server + local.filterKeys { it in pendingKeys }
}

internal fun mergeServerMarks(
    server: Map<String, Int?>,
    local: Map<String, Int?>,
    outbox: List<SyncOutboxItem>,
): Map<String, Int?> {
    val pendingKeys = outbox
        .filter { it.kind == "marks" && it.status !in awaitingReadBackStatuses }
        .map { it.key }
        .toSet()
    return server + local.filterKeys { it in pendingKeys }
}

internal fun reconcileAttendanceOutbox(
    server: Map<String, AttendanceStatus>,
    outbox: List<SyncOutboxItem>,
): List<SyncOutboxItem> = outbox.mapNotNull { item ->
    if (item.kind != "attendance" || item.status !in awaitingReadBackStatuses) return@mapNotNull item
    val expected = if (item.value == 1) AttendanceStatus.ABSENT else AttendanceStatus.PRESENT
    if (server[item.key] == expected) null
    else item.copy(status = "failed", error = "The latest school-server read-back did not confirm this value. Review and retry if appropriate.")
}

internal fun reconcileMarksOutbox(
    server: Map<String, Int?>,
    outbox: List<SyncOutboxItem>,
): List<SyncOutboxItem> = outbox.mapNotNull { item ->
    if (item.kind != "marks" || item.status !in awaitingReadBackStatuses) return@mapNotNull item
    if (server[item.key] == item.value) null
    else item.copy(status = "failed", error = "The latest school-server read-back did not confirm this value. Review and retry if appropriate.")
}

internal fun mergeServerLessonPlans(
    className: String,
    subjectName: String,
    server: List<LessonPlanEntry>,
    local: List<LessonPlanEntry>,
): List<LessonPlanEntry> {
    val otherScopes = local.filter { it.className != className || it.subject != subjectName }
    val localUnsynced = local.filter {
        it.className == className && it.subject == subjectName && it.syncStatus != "synced"
    }
    val unsyncedIds = localUnsynced.mapTo(HashSet()) { it.id }
    val mergedRemote = server.filterNot { it.id in unsyncedIds }
    return otherScopes + localUnsynced + mergedRemote
}

internal fun mergeServerRecords(
    className: String,
    subjectName: String,
    server: List<RecordOfWorkEntry>,
    local: List<RecordOfWorkEntry>,
): List<RecordOfWorkEntry> {
    val otherScopes = local.filter { it.className != className || it.subject != subjectName }
    val localUnsynced = local.filter {
        it.className == className && it.subject == subjectName && it.syncStatus != "synced"
    }
    val unsyncedIds = localUnsynced.mapTo(HashSet()) { it.id }
    val mergedRemote = server.filterNot { it.id in unsyncedIds }
    return otherScopes + localUnsynced + mergedRemote
}

/** Attempt every category, preserving cancellation while turning individual failures into outcomes. */
internal suspend fun syncCategoriesIndependently(
    actions: List<suspend () -> SyncBatchOutcome>,
): List<SyncBatchOutcome> {
    val outcomes = mutableListOf<SyncBatchOutcome>()
    for (action in actions) {
        val outcome = try {
            action()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            SyncBatchOutcome(syncedCount = 0, unsupported = false, error = error.message ?: "Sync request failed")
        }
        outcomes += outcome
    }
    return outcomes
}
