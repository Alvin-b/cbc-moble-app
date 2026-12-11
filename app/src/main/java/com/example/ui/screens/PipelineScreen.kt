package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurriculumData
import com.example.data.ElimuUtils
import com.example.data.LessonPlanEntry
import com.example.data.PipelineLessonItem
import com.example.data.PipelineStage
import com.example.data.RecordOfWorkEntry
import com.example.data.SchemeEntry
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuDetailLine
import com.example.ui.components.ElimuDropdownField
import com.example.ui.components.ElimuGhostButton
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuPrimaryButton
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.components.ElimuSummaryRow
import com.example.ui.components.ElimuTextField
import com.example.ui.theme.ElimuTheme
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PipelineScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onSelectSubject: (String) -> Unit,
    onTermChange: (String) -> Unit,
    onRefreshPipeline: (String) -> Unit,
    onAutoPlanScheme: (SchemeEntry) -> Unit,
    onAutoPlanAll: (List<SchemeEntry>, List<LessonPlanEntry>) -> Unit,
    onMarkSchemeTaught: (SchemeEntry) -> Unit,
    onEditOrViewPlan: (LessonPlanEntry) -> Unit,
    onPlanFromScheme: (SchemeEntry) -> Unit,
    onRecordFromPlan: (LessonPlanEntry) -> Unit,
    onRecordFromScheme: (SchemeEntry) -> Unit,
    onEditRecord: (RecordOfWorkEntry) -> Unit,
    onCarryOverToPlan: (RecordOfWorkEntry) -> Unit,
    onReviewRecord: (RecordOfWorkEntry, String, String) -> Unit,
    onOpenSchemes: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenRecords: () -> Unit
) {
    val c = ElimuTheme.colors
    val subjects = CurriculumData.subjectsForClass(state.selectedClass)
    val subjectName = state.schemeForm.subj.ifBlank { subjects.firstOrNull()?.name ?: "Mathematics" }
    val year = Calendar.getInstance().get(Calendar.YEAR)
    var term by remember(state.activeTerm) { mutableStateOf(state.activeTerm) }
    var stageFilter by remember { mutableStateOf("all") }
    var reviewTarget by remember { mutableStateOf<Pair<RecordOfWorkEntry, String>?>(null) }
    var reviewComment by remember { mutableStateOf("") }

    LaunchedEffect(state.selectedClass, subjectName, state.backendConnected) {
        if (state.backendConnected) {
            onRefreshPipeline(subjectName)
        }
    }

    val termOptions = (listOf(term) + (year..year + 1).flatMap { y -> (1..3).map { "Term $it $y" } } + state.schemes.map { it.term })
        .distinct()
        .sorted()

    val subjectSchemes = state.schemes.filter {
        it.className == state.selectedClass &&
            it.subject == subjectName &&
            ElimuUtils.sameTerm(it.term, term)
    }
    val subjectPlans = state.lessonPlans.filter { it.className == state.selectedClass && it.subject == subjectName }
    val subjectRecords = state.records.filter { it.className == state.selectedClass && it.subject == subjectName }
    val allItems = remember(subjectSchemes, subjectPlans, subjectRecords) {
        ElimuUtils.buildPipelineItems(subjectSchemes, subjectPlans, subjectRecords)
    }

    val needsPlanCount = allItems.count { it.stage == PipelineStage.NOT_PLANNED }
    val plannedCount = allItems.count { it.stage != PipelineStage.NOT_PLANNED }
    val taughtCount = allItems.count {
        it.stage == PipelineStage.TAUGHT || it.stage == PipelineStage.APPROVED
    }
    val followUpCount = allItems.count {
        it.stage == PipelineStage.NEEDS_FOLLOW_UP || it.stage == PipelineStage.RETURNED
    }

    val filteredItems = when (stageFilter) {
        "needs_plan" -> allItems.filter { it.stage == PipelineStage.NOT_PLANNED }
        "planned" -> allItems.filter { it.stage == PipelineStage.PLANNED }
        "follow_up" -> allItems.filter {
            it.stage == PipelineStage.NEEDS_FOLLOW_UP || it.stage == PipelineStage.RETURNED
        }
        "completed" -> allItems.filter {
            it.stage == PipelineStage.TAUGHT || it.stage == PipelineStage.APPROVED
        }
        else -> allItems
    }

    val isHodReviewer = state.teacherServices.any {
        it.equals("hod_review", ignoreCase = true) || it.equals("hod-review", ignoreCase = true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ElimuPageHeader(
                title = "Teaching pipeline",
                subtitle = "Scheme of Work \u2192 Lesson Plan \u2192 Record of Work",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                backLabel = "Services",
                onBackClick = onBack,
                classOptions = state.availableClasses()
            )

            ElimuCard {
                ElimuDropdownField(
                    label = "Learning area",
                    selectedValue = subjectName,
                    options = subjects.map { DropdownOption(it.name, it.name) },
                    onSelect = onSelectSubject,
                    testTag = "pipeline_subject_dropdown"
                )
                ElimuDropdownField(
                    label = "Term",
                    selectedValue = term,
                    options = termOptions.map { DropdownOption(it, it) },
                    onSelect = {
                        term = it
                        onTermChange(it)
                    },
                    testTag = "pipeline_term_dropdown"
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val pendingCount = state.pendingSyncCount()
                    ElimuGhostButton(
                        text = when {
                            state.schemeLoading || state.isSyncingWork -> "Syncing\u2026"
                            pendingCount > 0 -> "Sync ($pendingCount pending)"
                            else -> "Sync pipeline"
                        },
                        onClick = { onRefreshPipeline(subjectName) },
                        modifier = Modifier.weight(1f),
                        testTag = "pipeline_sync_button"
                    )
                    if (needsPlanCount > 0) {
                        ElimuPrimaryButton(
                            text = "Auto-plan all ($needsPlanCount)",
                            onClick = { onAutoPlanAll(subjectSchemes, subjectPlans) },
                            modifier = Modifier.weight(1f),
                            testTag = "pipeline_auto_plan_all_btn"
                        )
                    }
                }
            }

            ElimuSummaryRow(
                items = listOf(
                    allItems.size.toString() to "Scheme rows",
                    plannedCount.toString() to "Planned",
                    taughtCount.toString() to "Taught",
                    followUpCount.toString() to "Follow-up"
                )
            )

            if (allItems.isNotEmpty()) {
                val progress = (taughtCount.toFloat() / allItems.size.toFloat()).coerceIn(0f, 1f)
                ElimuCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Term delivery progress",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink
                        )
                        Text(
                            text = "${(progress * 100).toInt()}% covered",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = c.teal
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = c.teal,
                        trackColor = c.surf2
                    )
                    state.pipelineStatus?.takeIf { it.total > 0 }?.let { ps ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Server status: ${ps.planned}/${ps.total} planned \u00B7 ${ps.taught} taught \u00B7 ${ps.approved} HOD approved" +
                                (if (ps.returned > 0) " \u00B7 ${ps.returned} returned" else ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ps.returned > 0) c.warn else c.mute
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElimuGhostButton(
                    text = "Schemes",
                    onClick = onOpenSchemes,
                    modifier = Modifier.weight(1f),
                    testTag = "pipeline_open_schemes_btn"
                )
                ElimuGhostButton(
                    text = "Plans (${subjectPlans.size})",
                    onClick = onOpenPlans,
                    modifier = Modifier.weight(1f),
                    testTag = "pipeline_open_plans_btn"
                )
                ElimuGhostButton(
                    text = "Records (${subjectRecords.size})",
                    onClick = onOpenRecords,
                    modifier = Modifier.weight(1f),
                    testTag = "pipeline_open_records_btn"
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val filters = listOf(
                    "all" to "All (${allItems.size})",
                    "needs_plan" to "Needs plan ($needsPlanCount)",
                    "planned" to "Planned (${allItems.count { it.stage == PipelineStage.PLANNED }})",
                    "follow_up" to "Follow-up ($followUpCount)",
                    "completed" to "Completed ($taughtCount)"
                )
                filters.forEach { (key, label) ->
                    ElimuGhostButton(
                        text = label,
                        isActive = stageFilter == key,
                        onClick = { stageFilter = key },
                        testTag = "pipeline_stage_$key"
                    )
                }
            }

            ElimuSectionTitle("Lessons pipeline (${filteredItems.size})")

            if (allItems.isEmpty()) {
                ElimuCard {
                    Text(
                        text = "No Scheme of Work rows yet for ${state.selectedClass} \u00B7 $subjectName \u00B7 $term.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ink
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Start by generating your Scheme of Work. Each scheme row will then appear here so you can plan lessons and log Records of Work in one connected flow.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mute
                    )
                    Spacer(Modifier.height(10.dp))
                    ElimuPrimaryButton(
                        text = "Generate Scheme of Work",
                        onClick = onOpenSchemes,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "pipeline_empty_open_schemes_btn"
                    )
                }
            } else if (filteredItems.isEmpty()) {
                Text(
                    text = "No lessons match this stage filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute
                )
            } else {
                filteredItems.forEach { item ->
                    PipelineLessonCard(
                        item = item,
                        backendConnected = state.backendConnected,
                        isBusy = state.pipelineBusySchemeId == item.scheme.id,
                        isHodReviewer = isHodReviewer,
                        onAutoPlanScheme = onAutoPlanScheme,
                        onMarkSchemeTaught = onMarkSchemeTaught,
                        onEditOrViewPlan = onEditOrViewPlan,
                        onPlanFromScheme = onPlanFromScheme,
                        onRecordFromPlan = onRecordFromPlan,
                        onRecordFromScheme = onRecordFromScheme,
                        onEditRecord = onEditRecord,
                        onCarryOverToPlan = onCarryOverToPlan,
                        onStartReview = { rec, decision ->
                            reviewTarget = rec to decision
                            reviewComment = if (decision == "approved") "Verified and approved" else ""
                        }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }

    reviewTarget?.let { (rec, decision) ->
        val isReturning = decision == "returned"
        AlertDialog(
            onDismissRequest = { reviewTarget = null },
            containerColor = c.surf,
            title = {
                Text(
                    text = if (isReturning) "Return record for revision" else "Approve record of work",
                    color = c.ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${rec.week}${if (rec.lesson.isNotBlank()) " \u00B7 L${rec.lesson}" else ""} \u00B7 ${rec.subStrand.ifBlank { rec.topic }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mute
                    )
                    ElimuTextField(
                        value = reviewComment,
                        onValueChange = { reviewComment = it },
                        label = if (isReturning) "Reason / correction needed (required)" else "HOD comment (optional)",
                        placeholder = if (isReturning) "Explain what the teacher should update" else "Optional endorsement note",
                        singleLine = false,
                        minLines = 2,
                        testTag = "pipeline_hod_comment_input"
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isReturning && reviewComment.isBlank()) return@TextButton
                        onReviewRecord(rec, decision, reviewComment)
                        reviewTarget = null
                    }
                ) {
                    Text(
                        text = if (isReturning) "Return record" else "Approve",
                        color = if (isReturning) c.warn else c.ok,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { reviewTarget = null }) {
                    Text("Cancel", color = c.mute)
                }
            }
        )
    }
}

@Composable
private fun PipelineLessonCard(
    item: PipelineLessonItem,
    backendConnected: Boolean,
    isBusy: Boolean,
    isHodReviewer: Boolean,
    onAutoPlanScheme: (SchemeEntry) -> Unit,
    onMarkSchemeTaught: (SchemeEntry) -> Unit,
    onEditOrViewPlan: (LessonPlanEntry) -> Unit,
    onPlanFromScheme: (SchemeEntry) -> Unit,
    onRecordFromPlan: (LessonPlanEntry) -> Unit,
    onRecordFromScheme: (SchemeEntry) -> Unit,
    onEditRecord: (RecordOfWorkEntry) -> Unit,
    onCarryOverToPlan: (RecordOfWorkEntry) -> Unit,
    onStartReview: (RecordOfWorkEntry, String) -> Unit
) {
    val c = ElimuTheme.colors
    val scheme = item.scheme
    val plan = item.lessonPlan
    val record = item.record

    val (stageLabel, stageColor) = when (item.stage) {
        PipelineStage.NOT_PLANNED -> "Needs plan" to c.mute
        PipelineStage.PLANNED -> "Planned" to c.teal
        PipelineStage.NEEDS_FOLLOW_UP -> (record?.status ?: "Follow-up") to c.warn
        PipelineStage.RETURNED -> "Returned by HOD" to c.bad
        PipelineStage.TAUGHT -> "Taught" to c.ok
        PipelineStage.APPROVED -> "HOD approved" to c.ok
    }

    ElimuCard(
        borderColor = when (item.stage) {
            PipelineStage.RETURNED -> c.bad.copy(alpha = 0.5f)
            PipelineStage.NEEDS_FOLLOW_UP -> c.warn.copy(alpha = 0.5f)
            else -> null
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = "Week ${scheme.weekNum} \u00B7 Lesson ${scheme.lesson.ifBlank { "1" }}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = c.teal
                )
                Text(
                    text = scheme.subStrand.ifBlank { scheme.strand.ifBlank { "Untitled lesson" } },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = stageColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = stageLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = stageColor,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        if (scheme.strand.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Strand: ${scheme.strand}",
                style = MaterialTheme.typography.bodySmall,
                color = c.mute
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StageStepChip(
                label = "1. Scheme",
                detail = "Ready",
                color = c.ok,
                done = true,
                modifier = Modifier.weight(1f)
            )
            StageStepChip(
                label = "2. Lesson Plan",
                detail = plan?.documentStatus ?: "Not planned",
                color = if (plan != null) c.teal else c.mute,
                done = plan != null,
                modifier = Modifier.weight(1f)
            )
            StageStepChip(
                label = "3. Record",
                detail = when {
                    record?.reviewStatus.equals("approved", true) -> "Approved"
                    record?.reviewStatus.equals("returned", true) -> "Returned"
                    record != null -> record.status
                    else -> "Pending"
                },
                color = when {
                    record == null -> c.mute
                    item.stage == PipelineStage.RETURNED -> c.bad
                    item.stage == PipelineStage.NEEDS_FOLLOW_UP -> c.warn
                    else -> c.ok
                },
                done = record != null && item.stage != PipelineStage.RETURNED,
                warning = item.stage == PipelineStage.RETURNED || item.stage == PipelineStage.NEEDS_FOLLOW_UP,
                modifier = Modifier.weight(1f)
            )
        }

        if (record != null) {
            if (record.work.isNotBlank()) {
                ElimuDetailLine("Work covered", record.work)
            }
            if (record.reason.isNotBlank()) {
                ElimuDetailLine("Reason", record.reason)
            }
            if (record.nextAction.isNotBlank()) {
                ElimuDetailLine("Next action", record.nextAction)
            }
            if (record.reviewComment.isNotBlank()) {
                ElimuDetailLine("HOD comment", record.reviewComment)
            }
        }

        Spacer(Modifier.height(10.dp))

        if (record != null && ElimuUtils.needsCarryOverStatus(record.status)) {
            ElimuPrimaryButton(
                text = "Carry over to next lesson plan",
                onClick = { onCarryOverToPlan(record) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (plan == null) {
                ElimuPrimaryButton(
                    text = if (isBusy) "Working\u2026" else "Auto plan",
                    onClick = { onAutoPlanScheme(scheme) },
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f),
                    testTag = "pipeline_item_auto_plan_${scheme.id}"
                )
                ElimuGhostButton(
                    text = "Plan manually",
                    onClick = { onPlanFromScheme(scheme) },
                    modifier = Modifier.weight(1f)
                )
            } else {
                ElimuGhostButton(
                    text = "Edit plan",
                    onClick = { onEditOrViewPlan(plan) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (record == null) {
                ElimuGhostButton(
                    text = if (isBusy) "Working\u2026" else "Mark taught",
                    onClick = { onMarkSchemeTaught(scheme) },
                    isActive = plan != null,
                    modifier = Modifier.weight(1f),
                    testTag = "pipeline_item_mark_taught_${scheme.id}"
                )
                ElimuGhostButton(
                    text = "Log record",
                    onClick = {
                        if (plan != null) onRecordFromPlan(plan) else onRecordFromScheme(scheme)
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                ElimuGhostButton(
                    text = if (item.stage == PipelineStage.RETURNED) "Edit & resubmit" else "Edit record",
                    onClick = { onEditRecord(record) },
                    isActive = item.stage == PipelineStage.RETURNED,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (isHodReviewer && record != null && backendConnected) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElimuGhostButton(
                    text = "HOD Approve",
                    onClick = { onStartReview(record, "approved") },
                    isActive = !record.reviewStatus.equals("approved", true),
                    modifier = Modifier.weight(1f)
                )
                ElimuGhostButton(
                    text = "Return with comment",
                    onClick = { onStartReview(record, "returned") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StageStepChip(
    label: String,
    detail: String,
    color: Color,
    done: Boolean,
    warning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = when {
                        warning -> Icons.Rounded.Warning
                        done -> Icons.Rounded.CheckCircle
                        else -> Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = "$label: $detail",
                    tint = color,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = detail,
                fontSize = 10.sp,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
