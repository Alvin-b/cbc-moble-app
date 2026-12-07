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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurriculumData
import com.example.data.ElimuPrintUtils
import com.example.data.ElimuUtils
import com.example.data.RecordFormState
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

@Composable
fun RecordsScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onOpenSchemes: () -> Unit,
    onRefreshSchemes: (String) -> Unit,
    onSelectSubject: (String) -> Unit,
    onUpdateForm: ((RecordFormState) -> RecordFormState) -> Unit,
    onPickPlan: (String) -> Unit,
    onPickScheme: (String) -> Unit,
    onAddRecord: () -> Unit,
    onSignRecord: (String) -> Unit,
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
        DropdownOption("Taught", "Taught"),
        DropdownOption("Not taught", "Not taught")
    )

    val list = state.records
        .filter { it.className == state.selectedClass && it.subject == subj }
        .sortedWith(compareBy({ it.weekNum }, { it.date }))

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
                    ElimuCard(modifier = Modifier.padding(bottom = 8.dp)) {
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
                                    color = c.surf2
                                ) {
                                    Text(
                                        text = e.status,
                                        fontSize = 12.sp,
                                        color = c.ink,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${e.date}$strandBit",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.mute
                        )

                        ElimuDetailLine("Work done", e.work)
                        ElimuDetailLine("Reflection", e.reflect)

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (e.signed.isNotBlank()) {
                                Text(
                                    text = "Signed by ${e.signed}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.mute,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                ElimuGhostButton(
                                    text = "Sign",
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

            ElimuSectionTitle(title = "Add a record")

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

            ElimuDropdownField(
                label = "Status",
                selectedValue = form.status.ifBlank { "Taught" },
                options = statusOptions,
                onSelect = { st -> onUpdateForm { f -> f.copy(status = st) } }
            )

            ElimuTextField(
                value = form.strand,
                onValueChange = { v -> onUpdateForm { f -> f.copy(strand = v) } },
                label = "Strand and sub-strand"
            )

            ElimuTextField(
                value = form.work,
                onValueChange = { v -> onUpdateForm { f -> f.copy(work = v) } },
                label = "Work done",
                placeholder = "What you and the learners covered",
                singleLine = false,
                minLines = 3
            )

            ElimuTextField(
                value = form.reflect,
                onValueChange = { v -> onUpdateForm { f -> f.copy(reflect = v) } },
                label = "Reflection",
                placeholder = "What went well, what to revisit, or why it was not taught",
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
                text = "Save record",
                onClick = onAddRecord,
                modifier = Modifier.fillMaxWidth(),
                testTag = "save_record_button"
            )

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
