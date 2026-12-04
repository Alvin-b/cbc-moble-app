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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.CurriculumData
import com.example.data.ElimuUtils
import com.example.data.SchemeEntry
import com.example.data.SchemeFormState
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuAccordionCard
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
fun SchemesScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onSelectSubject: (String) -> Unit,
    onUpdateForm: ((SchemeFormState) -> SchemeFormState) -> Unit,
    onPickCurriculum: (String) -> Unit,
    onAddScheme: () -> Unit,
    onPlanFromScheme: (SchemeEntry) -> Unit,
    onDeleteScheme: (String) -> Unit
) {
    val c = ElimuTheme.colors
    val form = state.schemeForm
    val grade = ElimuUtils.gradeOf(state.selectedClass)
    val subj = form.subj.ifBlank { "Mathematics" }
    val currRows = CurriculumData.curriculumFor(grade, subj)
    val subjectOptions = CurriculumData.subjects.map { sj ->
        val hasCurr = CurriculumData.curriculumFor(grade, sj.name).isNotEmpty()
        DropdownOption(sj.name, sj.name + if (hasCurr) " \u2022 curriculum" else "")
    }
    val weekOptions = (1..13).map { DropdownOption("Week $it", "Week $it") }
    val currOptions = listOf(DropdownOption("", "\u2014 choose from curriculum \u2014")) +
        currRows.map { r ->
            val lessonsLabel = r.lessons?.let { " ($it lessons)" }.orEmpty()
            DropdownOption(r.id.toString(), "${r.subStrandNo} ${r.subStrand} \u00B7 ${r.strand}$lessonsLabel")
        }

    val list = state.schemes
        .filter { it.className == state.selectedClass && it.subject == subj }
        .sortedBy { it.weekNum }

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
                title = "Schemes of work",
                subtitle = "${state.selectedClass} \u00B7 Term 3",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                backLabel = "Services",
                onBackClick = onBack
            )

            ElimuDropdownField(
                label = "Learning area",
                selectedValue = subj,
                options = subjectOptions,
                onSelect = onSelectSubject,
                testTag = "scheme_subject_dropdown"
            )

            Spacer(modifier = Modifier.height(10.dp))

            ElimuSchoolHeaderCard(
                title = "Scheme of work",
                className = state.selectedClass,
                subject = subj,
                teacherName = state.user.orEmpty()
            )

            Text(
                text = if (state.backendConnected) "Synced with school workspace" else "Offline draft — connect to sync with the main site",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.backendConnected) c.teal else c.mute,
                modifier = Modifier.padding(top = 8.dp)
            )

            ElimuSectionTitle(title = "Weekly plan (${list.size})")

            if (list.isEmpty()) {
                Text(
                    text = "No weeks added yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute
                )
            } else {
                list.forEach { entry ->
                    val lessonBit = if (entry.lesson.isNotBlank()) " \u00B7 Lesson ${entry.lesson}" else ""
                    ElimuAccordionCard(
                        title = "${entry.week}$lessonBit \u00B7 ${entry.subStrand.ifBlank { "Untitled" }}",
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        ElimuDetailLine("Strand", entry.strand)
                        ElimuDetailLine("Sub-strand", entry.subStrand)
                        ElimuDetailLine("Specific learning outcomes", entry.outcomes)
                        ElimuDetailLine("Learning experiences", entry.experiences)
                        ElimuDetailLine("Key inquiry question", entry.kiq)
                        ElimuDetailLine("Learning resources", entry.resources)
                        ElimuDetailLine("Assessment", entry.assessment)

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ElimuGhostButton(
                                text = "Plan this lesson",
                                onClick = { onPlanFromScheme(entry) }
                            )
                            ElimuGhostButton(
                                text = "Remove",
                                onClick = { onDeleteScheme(entry.id) }
                            )
                        }
                    }
                }
            }

            ElimuSectionTitle(title = "Add to scheme")

            Text(
                text = if (currRows.isNotEmpty()) {
                    "${currRows.size} curriculum sub-strands available for $grade $subj."
                } else {
                    "No KICD curriculum data loaded yet for $grade $subj. Type the details yourself."
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.mute
            )

            ElimuDropdownField(
                label = "Week",
                selectedValue = form.week.ifBlank { "Week 1" },
                options = weekOptions,
                onSelect = { wk -> onUpdateForm { f -> f.copy(week = wk) } }
            )

            ElimuTextField(
                value = form.lesson,
                onValueChange = { v -> onUpdateForm { f -> f.copy(lesson = v) } },
                label = "Lesson number(s)",
                placeholder = "e.g. 1\u20133"
            )

            if (currRows.isNotEmpty()) {
                ElimuDropdownField(
                    label = "Pick from curriculum",
                    selectedValue = form.cid,
                    options = currOptions,
                    onSelect = onPickCurriculum,
                    testTag = "scheme_curriculum_dropdown"
                )
            }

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
                value = form.outcomes,
                onValueChange = { v -> onUpdateForm { f -> f.copy(outcomes = v) } },
                label = "Specific learning outcomes",
                singleLine = false,
                minLines = 3
            )
            ElimuTextField(
                value = form.experiences,
                onValueChange = { v -> onUpdateForm { f -> f.copy(experiences = v) } },
                label = "Learning experiences",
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
                value = form.resources,
                onValueChange = { v -> onUpdateForm { f -> f.copy(resources = v) } },
                label = "Learning resources",
                placeholder = "e.g. charts, real objects, digital devices",
                singleLine = false,
                minLines = 2
            )
            ElimuTextField(
                value = form.assessment,
                onValueChange = { v -> onUpdateForm { f -> f.copy(assessment = v) } },
                label = "Assessment",
                placeholder = "e.g. oral questions, observation"
            )

            Spacer(modifier = Modifier.height(12.dp))

            ElimuPrimaryButton(
                text = "Add to scheme",
                onClick = onAddScheme,
                modifier = Modifier.fillMaxWidth(),
                testTag = "add_scheme_button"
            )

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
