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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AttendanceStatus
import com.example.data.CurriculumData
import com.example.data.ElimuPrintUtils
import com.example.data.ElimuUtils
import com.example.data.LessonPlanEntry
import com.example.data.PlanFormState
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuAccordionCard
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

@Composable
fun LessonPlansScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onOpenPipeline: () -> Unit,
    onOpenSchemes: () -> Unit,
    onRefreshSchemes: (String) -> Unit,
    onSelectSubject: (String) -> Unit,
    onUpdateForm: ((PlanFormState) -> PlanFormState) -> Unit,
    onPickScheme: (String) -> Unit,
    onPickCurriculum: (String) -> Unit,
    onAddPlan: () -> Unit,
    onEditPlan: (LessonPlanEntry) -> Unit,
    onCancelEdit: () -> Unit,
    onConfirmPlan: (String) -> Unit,
    onMarkPlanTaught: (LessonPlanEntry) -> Unit,
    onRecordFromPlan: (LessonPlanEntry) -> Unit,
    onDeletePlan: (String) -> Unit
) {
    val c = ElimuTheme.colors
    val context = LocalContext.current
    val form = state.planForm
    val grade = ElimuUtils.gradeOf(state.selectedClass)
    val subjects = CurriculumData.subjectsForClass(state.selectedClass)
    val subj = form.subj.ifBlank { subjects.firstOrNull()?.name ?: "Mathematics" }

    LaunchedEffect(state.selectedClass, subj, state.backendConnected) {
        if (state.backendConnected) {
            onRefreshSchemes(subj)
        }
    }
    val currRows = CurriculumData.curriculumFor(grade, subj)
    val learners = state.learnersForClass(state.selectedClass)
    val today = ElimuUtils.todayIso()
    val todayPresent = learners.count { state.attendance[ElimuUtils.attKey(today, state.selectedClass, it.id)] == AttendanceStatus.PRESENT }
    val todayAbsent = learners.count { state.attendance[ElimuUtils.attKey(today, state.selectedClass, it.id)] == AttendanceStatus.ABSENT }

    val subjectOptions = subjects.map { sj ->
        val hasCurr = CurriculumData.curriculumFor(grade, sj.name).isNotEmpty()
        DropdownOption(sj.name, sj.name + if (hasCurr) " \u2022 curriculum" else "")
    }

    val matchingSchemes = state.schemes
        .filter { it.className == state.selectedClass && it.subject == subj }
        .sortedWith(compareBy({ it.weekNum }, { it.lesson.toIntOrNull() ?: 1 }))
    val schemeOptions = listOf(DropdownOption("", "\u2014 none, start blank \u2014")) +
        matchingSchemes.map { s ->
            val lessonBit = if (s.lesson.isNotBlank()) " \u00B7 L${s.lesson}" else ""
            DropdownOption(s.id, "Week ${s.weekNum}$lessonBit \u00B7 ${s.subStrand.ifBlank { "Untitled" }}")
        }

    val currOptions = listOf(DropdownOption("", "\u2014 choose from curriculum \u2014")) +
        currRows.map { r ->
            val lessonsLabel = r.lessons?.let { " ($it lessons)" }.orEmpty()
            DropdownOption(r.id.toString(), "${r.subStrandNo} ${r.subStrand} \u00B7 ${r.strand}$lessonsLabel")
        }

    val savedPlans = state.lessonPlans.filter { it.className == state.selectedClass && it.subject == subj }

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
                title = "Lesson plans",
                subtitle = "${state.selectedClass} \u00B7 ${form.term.ifBlank { state.activeTerm }}",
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
                    testTag = "plans_open_pipeline_btn"
                )
                ElimuGhostButton(
                    text = "Schemes of work",
                    onClick = onOpenSchemes,
                    modifier = Modifier.weight(1f),
                    testTag = "plans_open_schemes_btn"
                )
            }

            if (form.editingId.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                ElimuCard(borderColor = c.teal.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Editing saved lesson plan",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.teal,
                            modifier = Modifier.weight(1f)
                        )
                        ElimuGhostButton(
                            text = "Cancel edit",
                            onClick = onCancelEdit,
                            testTag = "plan_cancel_edit_btn"
                        )
                    }
                }
            }

            ElimuDropdownField(
                label = "Learning area",
                selectedValue = subj,
                options = subjectOptions,
                onSelect = onSelectSubject,
                testTag = "plan_subject_dropdown"
            )

            if (schemeOptions.size > 1) {
                ElimuDropdownField(
                    label = "Start from backend scheme of work",
                    selectedValue = form.from,
                    options = schemeOptions,
                    onSelect = onPickScheme,
                    testTag = "plan_scheme_dropdown"
                )
                if (form.from.isNotBlank()) {
                    Text(
                        text = "Linked to Scheme of Work \u00B7 Week ${form.weekNum.coerceAtLeast(1)}, Lesson ${form.lessonNum.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.teal,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.backendConnected) {
                        "No backend Scheme of Work loaded for $subj yet. Generate one in Schemes of work first."
                    } else {
                        "Connect to the backend in Schemes of work to load your generated schemes here."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute
                )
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

            if (currRows.isNotEmpty()) {
                ElimuDropdownField(
                    label = "Or pick from curriculum",
                    selectedValue = form.cid,
                    options = currOptions,
                    onSelect = onPickCurriculum,
                    testTag = "plan_curriculum_dropdown"
                )
            }

            ElimuSectionTitle(title = "Administrative details")

            ElimuSchoolHeaderCard(
                title = "Lesson plan",
                className = state.selectedClass,
                subject = subj,
                teacherName = state.user.orEmpty(),
                term = form.term.ifBlank { state.activeTerm }
            )

            ElimuDateField(
                label = "Date",
                isoDate = form.date.ifBlank { today },
                onDateSelected = { d -> onUpdateForm { f -> f.copy(date = d) } }
            )

            ElimuTextField(
                value = form.time,
                onValueChange = { v -> onUpdateForm { f -> f.copy(time = v) } },
                label = "Time (auto-filled from timetable when scheduled)",
                placeholder = "e.g. 8:20 \u2013 9:00"
            )

            if (learners.isNotEmpty()) {
                val rollNote = if (todayPresent + todayAbsent > 0) {
                    "Today's register: $todayPresent present, $todayAbsent absent (total ${learners.size})"
                } else {
                    "Class roster size: ${learners.size} learners"
                }
                Text(
                    text = rollNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.teal,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ElimuTextField(
                    value = form.boys,
                    onValueChange = { v -> onUpdateForm { f -> f.copy(boys = v.filter { ch -> ch.isDigit() }) } },
                    label = "Boys",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                ElimuTextField(
                    value = form.girls,
                    onValueChange = { v -> onUpdateForm { f -> f.copy(girls = v.filter { ch -> ch.isDigit() }) } },
                    label = "Girls",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            ElimuSectionTitle(title = "Curriculum")

            ElimuTextField(
                value = form.strand,
                onValueChange = { v -> onUpdateForm { f -> f.copy(strand = v) } },
                label = "Strand"
            )
            ElimuTextField(
                value = form.sub,
                onValueChange = { v -> onUpdateForm { f -> f.copy(sub = v) } },
                label = "Sub-strand"
            )
            ElimuTextField(
                value = form.previousKnowledge,
                onValueChange = { v -> onUpdateForm { f -> f.copy(previousKnowledge = v) } },
                label = "Previous knowledge / background",
                placeholder = "What learners already know before this lesson",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.outcomes,
                onValueChange = { v -> onUpdateForm { f -> f.copy(outcomes = v) } },
                label = "Specific learning outcomes (by the end of the lesson the learner should be able to)",
                singleLine = false,
                minLines = 3
            )
            ElimuTextField(
                value = form.kiq,
                onValueChange = { v -> onUpdateForm { f -> f.copy(kiq = v) } },
                label = "Key inquiry question",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.comps,
                onValueChange = { v -> onUpdateForm { f -> f.copy(comps = v) } },
                label = "Core competencies",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.values,
                onValueChange = { v -> onUpdateForm { f -> f.copy(values = v) } },
                label = "Values",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.pcis,
                onValueChange = { v -> onUpdateForm { f -> f.copy(pcis = v) } },
                label = "Pertinent and contemporary issues (PCIs)",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.resources,
                onValueChange = { v -> onUpdateForm { f -> f.copy(resources = v) } },
                label = "Learning resources",
                singleLine = false,
                minLines = 2
            )

            ElimuSectionTitle(title = "Lesson delivery")

            ElimuTextField(
                value = form.org,
                onValueChange = { v -> onUpdateForm { f -> f.copy(org = v) } },
                label = "Organisation of learning",
                placeholder = "Groups, pairs, outdoors, seating",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.intro,
                onValueChange = { v -> onUpdateForm { f -> f.copy(intro = v) } },
                label = "Introduction",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.dev,
                onValueChange = { v -> onUpdateForm { f -> f.copy(dev = v) } },
                label = "Lesson development (one step per line)",
                placeholder = "Step 1: ...\nStep 2: ...",
                singleLine = false,
                minLines = 3
            )
            ElimuTextField(
                value = form.concl,
                onValueChange = { v -> onUpdateForm { f -> f.copy(concl = v) } },
                label = "Conclusion",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.summary,
                onValueChange = { v -> onUpdateForm { f -> f.copy(summary = v) } },
                label = "Summary statement",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.ext,
                onValueChange = { v -> onUpdateForm { f -> f.copy(ext = v) } },
                label = "Extended activities",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.assess,
                onValueChange = { v -> onUpdateForm { f -> f.copy(assess = v) } },
                label = "Assessment",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.differentiation,
                onValueChange = { v -> onUpdateForm { f -> f.copy(differentiation = v) } },
                label = "Differentiation & learner accommodations",
                placeholder = "How different abilities & SNE learners will be supported",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.reflect,
                onValueChange = { v -> onUpdateForm { f -> f.copy(reflect = v) } },
                label = "Reflection (fill after the lesson)",
                singleLine = false,
                minLines = 2
            )

            Spacer(modifier = Modifier.height(12.dp))

            ElimuPrimaryButton(
                text = if (form.editingId.isNotBlank()) "Update lesson plan" else "Save lesson plan",
                onClick = onAddPlan,
                modifier = Modifier.fillMaxWidth(),
                testTag = "save_plan_button"
            )

            ElimuSectionTitle(title = "Saved plans (${savedPlans.size})")

            if (savedPlans.isEmpty()) {
                Text(
                    text = "No lesson plans yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute
                )
            } else {
                val subjectRecords = state.records.filter { it.className == state.selectedClass && it.subject == subj }
                savedPlans.forEach { p ->
                    val roll = if (p.boys.isNotBlank() || p.girls.isNotBlank()) {
                        " \u00B7 Roll: ${p.boys.toIntOrNull() ?: 0} boys, ${p.girls.toIntOrNull() ?: 0} girls"
                    } else ""
                    val timeBit = if (p.time.isNotBlank()) " \u00B7 ${p.time}" else ""
                    val syncBit = if (p.syncStatus == "synced") " \u00B7 Synced" else " \u00B7 Device-only"
                    val linkedScheme = matchingSchemes.firstOrNull { s ->
                        (p.schemeId.isNotBlank() && s.id == p.schemeId) ||
                            (p.weekNum > 0 && s.weekNum == p.weekNum && s.lesson.trim() == p.lessonNum.toString())
                    }
                    val linkedRecord = subjectRecords.lastOrNull { r ->
                        (r.lessonPlanId.isNotBlank() && r.lessonPlanId == p.id) ||
                            (p.schemeId.isNotBlank() && r.schemeId == p.schemeId) ||
                            (p.weekNum > 0 && r.weekNum == p.weekNum && r.lesson.trim() == p.lessonNum.toString())
                    }
                    val pipelineSummary = buildString {
                        if (linkedScheme != null) {
                            append("Scheme W${linkedScheme.weekNum}/L${linkedScheme.lesson.ifBlank { "1" }}")
                        } else if (p.weekNum > 0) {
                            append("Week ${p.weekNum} L${p.lessonNum.coerceAtLeast(1)}")
                        } else {
                            append("Standalone plan")
                        }
                        append(" \u00B7 Record: ")
                        append(linkedRecord?.status ?: "Pending")
                    }

                    ElimuAccordionCard(
                        title = "${p.subStrand.ifBlank { "Untitled lesson" }} \u00B7 ${p.subject}",
                        subtitle = "${p.date}$timeBit$roll \u00B7 ${p.documentStatus}$syncBit\n$pipelineSummary",
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        ElimuDetailLine("Pipeline status", pipelineSummary)
                        ElimuDetailLine("Document status", p.documentStatus)
                        ElimuDetailLine("Strand", p.strand)
                        ElimuDetailLine("Previous knowledge", p.previousKnowledge)
                        ElimuDetailLine("Specific learning outcomes", p.outcomes)
                        ElimuDetailLine("Key inquiry question", p.kiq)
                        ElimuDetailLine("Core competencies", p.competencies)
                        ElimuDetailLine("Values", p.values)
                        ElimuDetailLine("PCIs", p.pcis)
                        ElimuDetailLine("Learning resources", p.resources)
                        ElimuDetailLine("Organisation of learning", p.organisation)
                        ElimuDetailLine("Introduction", p.introduction)
                        ElimuDetailLine("Lesson development", p.development)
                        ElimuDetailLine("Conclusion", p.conclusion)
                        ElimuDetailLine("Summary statement", p.summary)
                        ElimuDetailLine("Extended activities", p.extendedActivities)
                        ElimuDetailLine("Assessment", p.assessment)
                        ElimuDetailLine("Differentiation & support", p.differentiation)
                        ElimuDetailLine("Reflection", p.reflection)

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ElimuPrimaryButton(
                                text = if (linkedRecord == null) "Log record of work" else "Add another record",
                                onClick = { onRecordFromPlan(p) },
                                modifier = Modifier.weight(1f)
                            )
                            if (linkedRecord == null && state.backendConnected && p.schemeId.isNotBlank() && !p.schemeId.startsWith("local_") && !p.schemeId.startsWith("seed_")) {
                                val busy = state.pipelineBusySchemeId == p.schemeId
                                ElimuGhostButton(
                                    text = if (busy) "Working\u2026" else "Mark taught",
                                    onClick = { if (!busy) onMarkPlanTaught(p) },
                                    isActive = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ElimuGhostButton(
                                text = "Edit plan",
                                onClick = { onEditPlan(p) },
                                modifier = Modifier.weight(1f)
                            )
                            ElimuGhostButton(
                                text = "Print / PDF",
                                onClick = {
                                    ElimuPrintUtils.printHtmlDocument(
                                        context = context,
                                        html = ElimuPrintUtils.lessonPlanPrintHtml(state.schoolName, state.user.orEmpty(), p),
                                        documentName = "${p.className}-${p.subject}-lesson-plan",
                                        landscape = false
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (p.documentStatus != "Endorsed") {
                                ElimuGhostButton(
                                    text = if (p.documentStatus == "Draft") "Confirm plan" else "Mark endorsed",
                                    onClick = { onConfirmPlan(p.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ElimuGhostButton(
                                text = "Remove",
                                onClick = { onDeletePlan(p.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
