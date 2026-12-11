package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.platform.testTag
import com.example.data.CurriculumData
import com.example.data.ElimuPrintUtils
import com.example.data.ElimuUtils
import com.example.data.RecordFormState
import com.example.data.RecordOfWorkEntry
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuDateField
import com.example.ui.components.ElimuDetailLine
import com.example.ui.components.ElimuDropdownField
import com.example.ui.components.ElimuGhostButton
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuPrimaryButton
import com.example.ui.components.ElimuSchoolHeaderCard
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.components.ElimuTextField
import com.example.ui.theme.ElimuTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordsScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onOpenPipeline: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenSchemes: () -> Unit,
    onRefreshSchemes: (String) -> Unit,
    onSelectSubject: (String) -> Unit,
    onUpdateForm: ((RecordFormState) -> RecordFormState) -> Unit,
    onPickPlan: (String) -> Unit,
    onPickScheme: (String) -> Unit,
    onAddRecord: () -> Unit,
    onEditRecord: (RecordOfWorkEntry) -> Unit,
    onCancelEdit: () -> Unit,
    onSignRecord: (String) -> Unit,
    onReviewRecord: (RecordOfWorkEntry, String, String) -> Unit,
    onCarryOverToPlan: (RecordOfWorkEntry) -> Unit,
    onOpenEvidence: () -> Unit,
    onOpenSupport: () -> Unit,
    onDeleteRecord: (String) -> Unit
) {
    val c = ElimuTheme.colors
    val context = LocalContext.current
    val form = state.recordForm
    val grade = ElimuUtils.gradeOf(state.selectedClass)
    val subjects = CurriculumData.subjectsForClass(state.selectedClass)
    val subj = form.subj.ifBlank { subjects.firstOrNull()?.name ?: "Mathematics" }

    LaunchedEffect(state.selectedClass, subj, state.backendConnected) {
        if (state.backendConnected) {
            onRefreshSchemes(subj)
        }
    }

    val subjectOptions = subjects.map { sj ->
        val hasCurr = CurriculumData.curriculumFor(grade, sj.name).isNotEmpty()
        DropdownOption(sj.name, sj.name + if (hasCurr) " \u2022 curriculum" else "")
    }

    val matchingPlans = state.lessonPlans.filter { it.className == state.selectedClass && it.subject == subj }
    val planOptions = listOf(DropdownOption("", "\u2014 none, type it in \u2014")) +
        matchingPlans.map { p -> DropdownOption(p.id, "${p.date} \u00B7 ${p.subStrand.ifBlank { "Untitled" }}") }

    val matchingSchemes = state.schemes
        .filter { it.className == state.selectedClass && it.subject == subj }
        .sortedWith(compareBy({ it.weekNum }, { it.lesson.toIntOrNull() ?: 1 }))
    val schemeOptions = listOf(DropdownOption("", "\u2014 choose from scheme of work \u2014")) +
        matchingSchemes.map { s ->
            val lessonBit = if (s.lesson.isNotBlank()) " \u00B7 L${s.lesson}" else ""
            DropdownOption(s.id, "Week ${s.weekNum}$lessonBit \u00B7 ${s.subStrand.ifBlank { "Untitled" }}")
        }

    val weekOptions = (1..40).map { DropdownOption("Week $it", "Week $it") }
    val statusOptions = listOf(
        DropdownOption("Fully covered", "Fully covered"),
        DropdownOption("Partially covered", "Partially covered"),
        DropdownOption("Not taught", "Not taught"),
        DropdownOption("Rescheduled", "Rescheduled")
    )

    val list = state.records
        .filter { it.className == state.selectedClass && it.subject == subj }
        .sortedWith(compareBy({ it.weekNum }, { it.date }))
    val carryOverItems = list.filter { ElimuUtils.needsCarryOverStatus(it.status) }
    val isHodReviewer = state.teacherServices.any {
        it.equals("hod_review", ignoreCase = true) || it.equals("hod-review", ignoreCase = true)
    }
    var reviewTarget by remember { mutableStateOf<Pair<RecordOfWorkEntry, String>?>(null) }
    var reviewComment by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            ElimuPageHeader(
                title = "Records of work",
                subtitle = "${state.selectedClass} \u00B7 ${state.activeTerm}",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                backLabel = "Services",
                onBackClick = onBack,
                classOptions = state.availableClasses()
            )

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElimuGhostButton(
                    text = "Open teaching pipeline",
                    onClick = onOpenPipeline,
                    modifier = Modifier.weight(1f),
                    testTag = "records_open_pipeline_btn"
                )
                ElimuGhostButton(
                    text = "Lesson plans",
                    onClick = onOpenPlans,
                    modifier = Modifier.weight(1f),
                    testTag = "records_open_plans_btn"
                )
            }

            ElimuDropdownField(
                label = "Learning area",
                selectedValue = subj,
                options = subjectOptions,
                onSelect = onSelectSubject,
                testTag = "record_subject_dropdown"
            )

            Spacer(modifier = Modifier.height(10.dp))

            ElimuSchoolHeaderCard(
                title = "Record of work covered",
                className = state.selectedClass,
                subject = subj,
                teacherName = state.user.orEmpty()
            )

            ElimuSectionTitle(title = "Records (${list.size})")

            if (list.isNotEmpty()) {
                ElimuGhostButton(
                    text = "Print records (landscape PDF)",
                    onClick = {
                        ElimuPrintUtils.printHtmlDocument(
                            context = context,
                            html = ElimuPrintUtils.recordsOfWorkPrintHtml(
                                school = state.schoolName,
                                teacher = state.user.orEmpty(),
                                className = state.selectedClass,
                                subject = subj,
                                term = state.activeTerm,
                                records = list
                            ),
                            documentName = "${state.selectedClass}-${subj}-records-of-work",
                            landscape = true
                        )
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
            }

            if (carryOverItems.isNotEmpty()) {
                ElimuCard(
                    modifier = Modifier.padding(bottom = 10.dp),
                    borderColor = c.warn.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "${carryOverItems.size} lesson${if (carryOverItems.size > 1) "s" else ""} marked partial, missed, or rescheduled",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.warn
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Use \"Carry over to lesson plan\" below to schedule remaining outcomes into the next lesson.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mute
                    )
                }
            }

            if (list.isEmpty()) {
                Text(
                    text = "No records yet for this subject.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute
                )
            } else {
                list.forEach { e ->
                    val lessonBit = if (e.lesson.isNotBlank()) " \u00B7 Lesson ${e.lesson}" else ""
                    val strandBit = if (e.strand.isNotBlank()) " \u00B7 ${e.strand}" else ""
                    val needsCarryOver = ElimuUtils.needsCarryOverStatus(e.status)
                    ElimuCard(
                        modifier = Modifier.padding(bottom = 8.dp),
                        borderColor = if (needsCarryOver) c.warn.copy(alpha = 0.4f) else null
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${e.week}$lessonBit",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.ink
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(shape = RoundedCornerShape(8.dp), color = c.surf2) {
                                    Text(
                                        text = if (e.syncStatus == "synced") "Synced" else "Device-only",
                                        fontSize = 11.sp,
                                        color = if (e.syncStatus == "synced") c.ok else c.mute,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (needsCarryOver) c.warn.copy(alpha = 0.16f) else c.ok.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = e.status,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (needsCarryOver) c.warn else c.ok,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        val reviewTag = e.reviewStatus.takeIf { it.isNotBlank() }?.let { " \u00B7 HOD: ${it.replaceFirstChar { ch -> ch.uppercase() }}" }.orEmpty()
                        Text(
                            text = "${e.date} \u00B7 ${e.documentStatus}$reviewTag$strandBit",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (e.reviewStatus.equals("returned", ignoreCase = true)) c.bad else c.mute
                        )

                        val linkedPlan = matchingPlans.firstOrNull { p ->
                            (e.lessonPlanId.isNotBlank() && p.id == e.lessonPlanId) ||
                                (e.schemeId.isNotBlank() && p.schemeId == e.schemeId) ||
                                (p.weekNum > 0 && p.weekNum == e.weekNum && p.lessonNum.toString() == e.lesson.trim())
                        }
                        val linkInfo = buildList {
                            if (e.schemeId.isNotBlank()) add("Scheme linked")
                            if (linkedPlan != null) add("Plan linked")
                        }.joinToString(" \u00B7 ")
                        if (linkInfo.isNotBlank()) {
                            Text(
                                text = linkInfo,
                                style = MaterialTheme.typography.labelSmall,
                                color = c.teal
                            )
                        }

                        ElimuDetailLine("Work covered", e.work)
                        ElimuDetailLine("Reason", e.reason)
                        ElimuDetailLine("Next action", e.nextAction)
                        ElimuDetailLine("Reflection", e.reflect)
                        if (e.reviewComment.isNotBlank()) {
                            ElimuDetailLine("HOD comment", e.reviewComment)
                        }

                        if (needsCarryOver) {
                            Spacer(modifier = Modifier.height(8.dp))
                            ElimuGhostButton(
                                text = "Carry over to lesson plan",
                                onClick = { onCarryOverToPlan(e) },
                                isActive = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        val isReturned = e.reviewStatus.equals("returned", ignoreCase = true)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ElimuGhostButton(
                                text = if (isReturned) "Edit & resubmit" else "Edit record",
                                onClick = { onEditRecord(e) },
                                isActive = isReturned,
                                modifier = Modifier.weight(1f)
                            )
                            if (linkedPlan != null) {
                                ElimuGhostButton(
                                    text = "View plan",
                                    onClick = onOpenPlans,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (isHodReviewer && state.backendConnected) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ElimuGhostButton(
                                    text = "HOD Approve",
                                    onClick = {
                                        reviewTarget = e to "approved"
                                        reviewComment = "Verified and approved"
                                    },
                                    isActive = !e.reviewStatus.equals("approved", true),
                                    modifier = Modifier.weight(1f)
                                )
                                ElimuGhostButton(
                                    text = "Return",
                                    onClick = {
                                        reviewTarget = e to "returned"
                                        reviewComment = ""
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (e.signed.isNotBlank()) {
                                Text(
                                    text = "Confirmed by ${e.signed}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.ok,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                ElimuGhostButton(
                                    text = "Confirm & sign",
                                    onClick = { onSignRecord(e.id) }
                                )
                            }
                            ElimuGhostButton(
                                text = "Remove",
                                onClick = { onDeleteRecord(e.id) }
                            )
                        }
                    }
                }
            }

            ElimuSectionTitle(title = if (form.editingId.isNotBlank()) "Edit record of work" else "Add a record")

            if (form.editingId.isNotBlank()) {
                ElimuCard(borderColor = c.teal.copy(alpha = 0.5f), modifier = Modifier.padding(bottom = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Editing saved record (resubmitting resets HOD review to pending)",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.teal,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        ElimuGhostButton(
                            text = "Cancel edit",
                            onClick = onCancelEdit,
                            testTag = "record_cancel_edit_btn"
                        )
                    }
                }
            }

            Text(
                text = "Fill this in every school day, including days when the lesson was not taught.",
                style = MaterialTheme.typography.bodySmall,
                color = c.mute
            )

            if (planOptions.size > 1) {
                ElimuDropdownField(
                    label = "Fill from lesson plan",
                    selectedValue = form.from,
                    options = planOptions,
                    onSelect = onPickPlan,
                    testTag = "record_plan_dropdown"
                )
            }

            if (schemeOptions.size > 1) {
                ElimuDropdownField(
                    label = if (planOptions.size > 1) "Or fill from backend scheme of work" else "Fill from backend scheme of work",
                    selectedValue = form.schemeId,
                    options = schemeOptions,
                    onSelect = onPickScheme,
                    testTag = "record_scheme_dropdown"
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ElimuGhostButton(
                        text = "Open Schemes of work",
                        onClick = onOpenSchemes,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.backendConnected) {
                        ElimuGhostButton(
                            text = "Refresh schemes",
                            onClick = { onRefreshSchemes(subj) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            ElimuDropdownField(
                label = "Week",
                selectedValue = form.week.ifBlank { "Week 1" },
                options = weekOptions,
                onSelect = { wk -> onUpdateForm { f -> f.copy(week = wk) } }
            )

            ElimuDateField(
                label = "Date",
                isoDate = form.date.ifBlank { ElimuUtils.todayIso() },
                onDateSelected = { d -> onUpdateForm { f -> f.copy(date = d) } },
                maxToday = true
            )

            ElimuTextField(
                value = form.lesson,
                onValueChange = { v -> onUpdateForm { f -> f.copy(lesson = v) } },
                label = "Lesson",
                placeholder = "e.g. 2"
            )

            ElimuTextField(
                value = form.topic,
                onValueChange = { v -> onUpdateForm { f -> f.copy(topic = v) } },
                label = "Topic"
            )

            val selectedStatus = form.status.ifBlank { "Fully covered" }
            ElimuDropdownField(
                label = "Coverage status",
                selectedValue = selectedStatus,
                options = statusOptions,
                onSelect = { st -> onUpdateForm { f -> f.copy(status = st) } },
                testTag = "record_status_dropdown"
            )

            if (ElimuUtils.needsCarryOverStatus(selectedStatus)) {
                Spacer(modifier = Modifier.height(6.dp))
                ElimuTextField(
                    value = form.reason,
                    onValueChange = { v -> onUpdateForm { f -> f.copy(reason = v) } },
                    label = "Reason for coverage status",
                    placeholder = "e.g. Time was insufficient, learners needed reinforcement"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    listOf(
                        "Time was insufficient",
                        "Learners needed reinforcement",
                        "School event / holiday"
                    ).forEach { preset ->
                        ElimuGhostButton(
                            text = preset,
                            isActive = form.reason == preset,
                            onClick = { onUpdateForm { f -> f.copy(reason = preset) } }
                        )
                    }
                }
                ElimuTextField(
                    value = form.nextAction,
                    onValueChange = { v -> onUpdateForm { f -> f.copy(nextAction = v) } },
                    label = "Next / follow-up action",
                    placeholder = "e.g. Continue remaining activity in next lesson"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    listOf(
                        "Continue remaining activity in next lesson",
                        "Schedule remedial practice",
                        "Teach in next available period"
                    ).forEach { action ->
                        ElimuGhostButton(
                            text = action,
                            isActive = form.nextAction == action,
                            onClick = { onUpdateForm { f -> f.copy(nextAction = action) } }
                        )
                    }
                }
            }

            ElimuTextField(
                value = form.strand,
                onValueChange = { v -> onUpdateForm { f -> f.copy(strand = v) } },
                label = "Strand and sub-strand"
            )

            ElimuTextField(
                value = form.work,
                onValueChange = { v -> onUpdateForm { f -> f.copy(work = v) } },
                label = "Content actually covered",
                placeholder = "What you and the learners covered",
                singleLine = false,
                minLines = 3
            )

            ElimuTextField(
                value = form.reflect,
                onValueChange = { v -> onUpdateForm { f -> f.copy(reflect = v) } },
                label = "Reflection",
                placeholder = "What went well, learners needing support, or observations",
                singleLine = false,
                minLines = 3
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ElimuTextField(
                    value = form.classSize,
                    onValueChange = { v -> onUpdateForm { f -> f.copy(classSize = v.filter { it.isDigit() }) } },
                    label = "Class size",
                    modifier = Modifier.weight(1f)
                )
                ElimuTextField(
                    value = form.absences,
                    onValueChange = { v -> onUpdateForm { f -> f.copy(absences = v) } },
                    label = "Absences",
                    modifier = Modifier.weight(1f)
                )
            }

            ElimuTextField(
                value = form.homework,
                onValueChange = { v -> onUpdateForm { f -> f.copy(homework = v) } },
                label = "Homework / follow-up",
                singleLine = false,
                minLines = 2
            )

            Spacer(modifier = Modifier.height(12.dp))

            ElimuPrimaryButton(
                text = if (form.editingId.isNotBlank()) "Update record of work" else "Save record of work",
                onClick = onAddRecord,
                modifier = Modifier.fillMaxWidth(),
                testTag = "save_record_button"
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElimuGhostButton(
                    text = "Log learner evidence",
                    onClick = onOpenEvidence,
                    modifier = Modifier.weight(1f),
                    testTag = "records_open_evidence_btn"
                )
                ElimuGhostButton(
                    text = "Learner support (AE/BE)",
                    onClick = onOpenSupport,
                    modifier = Modifier.weight(1f),
                    testTag = "records_open_support_btn"
                )
            }

            Spacer(modifier = Modifier.height(18.dp))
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
                        placeholder = if (isReturning) "Explain what needs correction" else "Optional note",
                        singleLine = false,
                        minLines = 2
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
