package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CurriculumData
import com.example.data.ElimuUtils
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuDropdownField
import com.example.ui.components.ElimuLevelBadge
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuPrimaryButton
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.components.ElimuTextField
import com.example.ui.theme.ElimuTheme

private val tools = listOf("Observation schedule", "Checklist", "Rating scale", "Rubric", "Project", "Journal", "Oral / aural task", "Anecdotal record", "Portfolio")
private val competencies = listOf("Communication & Collaboration", "Critical Thinking & Problem Solving", "Creativity & Imagination", "Citizenship", "Digital Literacy", "Learning to Learn", "Self-Efficacy")
private val values = listOf("Love", "Responsibility", "Respect", "Unity", "Peace", "Patriotism", "Integrity", "Social Justice")
private val levels = listOf("EE", "ME", "AE", "BE")

@Composable
fun EvidenceScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onAddEvidence: (Int, String, String, String, String, String, String, String, String, String, String) -> Boolean,
    onClearPrefill: () -> Unit
) {
    val c = ElimuTheme.colors
    val grade = ElimuUtils.gradeOf(state.selectedClass)
    val learners = state.learnersForClass(state.selectedClass)
    val subjects = CurriculumData.subjectsForClass(state.selectedClass)
    val defaultArea = subjects.firstOrNull()?.name ?: "Mathematics"

    var selectedLearnerIdx by remember(state.selectedClass) { mutableIntStateOf(0) }
    var learningArea by remember(state.selectedClass) { mutableStateOf(defaultArea) }
    var selectedStrandKey by remember(state.selectedClass, learningArea) { mutableStateOf("") }
    var activity by remember { mutableStateOf("") }
    var tool by remember { mutableStateOf(tools.first()) }
    var competency by remember { mutableStateOf(competencies.first()) }
    var value by remember { mutableStateOf(values.first()) }
    var level by remember { mutableStateOf(levels[1]) }
    var evidence by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var reflection by remember { mutableStateOf("") }
    var nextStep by remember { mutableStateOf("") }

    LaunchedEffect(state.evidencePrefill) {
        val prefill = state.evidencePrefill ?: return@LaunchedEffect
        val matchedIdx = learners.indexOfFirst {
            (prefill.learnerId.isNotBlank() && it.id == prefill.learnerId) ||
                it.name == prefill.learnerName
        }
        if (matchedIdx >= 0) {
            selectedLearnerIdx = matchedIdx
        }
        evidence = prefill.note
        if (tool == tools.first()) {
            tool = "Anecdotal record"
        }
        onClearPrefill()
    }

    val strandRows = CurriculumData.curriculumFor(grade, learningArea)
    val strandOptions = listOf(DropdownOption("", "\u2014 optional strand / sub-strand \u2014")) +
        strandRows.map { row ->
            val label = "${row.strand} \u203A ${row.subStrand}"
            DropdownOption(row.id.toString(), label)
        }
    val classEvidence = state.evidence.filter { it.className == state.selectedClass }

    Box(modifier = Modifier.fillMaxSize().background(c.bg).imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            ElimuPageHeader(
                title = "Learning evidence",
                subtitle = "Capture what a learner demonstrated, not only a score",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                backLabel = "Services",
                onBackClick = onBack,
                classOptions = state.availableClasses()
            )
            ElimuDropdownField(
                label = "Learner",
                selectedValue = selectedLearnerIdx.toString(),
                options = learners.mapIndexed { idx, learner -> DropdownOption(idx.toString(), learner.name) },
                onSelect = { selectedLearnerIdx = it.toIntOrNull() ?: 0 },
                testTag = "evidence_learner"
            )
            ElimuDropdownField(
                label = "Learning area",
                selectedValue = learningArea,
                options = subjects.map { DropdownOption(it.name, it.name) },
                onSelect = {
                    learningArea = it
                    selectedStrandKey = ""
                },
                testTag = "evidence_learning_area_dropdown"
            )
            if (strandRows.isNotEmpty()) {
                ElimuDropdownField(
                    label = "Strand / sub-strand (optional)",
                    selectedValue = selectedStrandKey,
                    options = strandOptions,
                    onSelect = { key ->
                        selectedStrandKey = key
                        val row = strandRows.firstOrNull { it.id.toString() == key }
                        if (row != null && activity.isBlank()) {
                            activity = "${row.strand} \u203A ${row.subStrand}"
                        }
                    },
                    testTag = "evidence_strand_dropdown"
                )
            }
            ElimuTextField(activity, { activity = it }, "Activity / context", "e.g. Group investigation", singleLine = false, minLines = 2)
            ElimuDropdownField("Evidence tool", tool, tools.map { DropdownOption(it, it) }, { tool = it })
            ElimuDropdownField("Core competency", competency, competencies.map { DropdownOption(it, it) }, { competency = it })
            ElimuDropdownField("National value", value, values.map { DropdownOption(it, it) }, { value = it })
            ElimuDropdownField("Performance level", level, levels.map { DropdownOption(it, it) }, { level = it })
            ElimuTextField(evidence, { evidence = it }, "Observable evidence", "Describe what the learner did, said, created or demonstrated.", singleLine = false, minLines = 4, testTag = "evidence_note_input")
            ElimuTextField(feedback, { feedback = it }, "Feedback given", "What feedback did the learner receive?", singleLine = false, minLines = 2)
            ElimuTextField(reflection, { reflection = it }, "Learner reflection", "What did the learner say or write about the activity?", singleLine = false, minLines = 2)
            ElimuTextField(nextStep, { nextStep = it }, "Next learning step / intervention", "What should happen next?", singleLine = false, minLines = 2)
            Spacer(modifier = Modifier.height(12.dp))
            ElimuPrimaryButton(
                text = "Save evidence offline",
                onClick = {
                    if (onAddEvidence(selectedLearnerIdx, learningArea, activity, tool, competency, value, level, evidence, feedback, reflection, nextStep)) {
                        selectedStrandKey = ""; activity = ""; evidence = ""; feedback = ""; reflection = ""; nextStep = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "save_evidence_button",
                enabled = learners.isNotEmpty()
            )
            ElimuSectionTitle("Recent evidence \u00B7 ${state.selectedClass} (${classEvidence.size})")
            if (classEvidence.isEmpty()) {
                Text("No evidence for ${state.selectedClass} yet. Add the first record above.", style = MaterialTheme.typography.bodySmall, color = c.mute)
            } else {
                classEvidence.take(12).forEach { item ->
                    ElimuCard(modifier = Modifier.padding(bottom = 8.dp)) {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                                Text(item.learnerName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c.ink)
                                Text("${item.learningArea.ifBlank { "Learning area" }} \u00B7 ${item.tool}", style = MaterialTheme.typography.bodySmall, color = c.teal)
                            }
                            ElimuLevelBadge(level = item.level)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(item.activity, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                        Text(item.evidence, style = MaterialTheme.typography.bodySmall, color = c.mute)
                        if (item.competency.isNotBlank() || item.value.isNotBlank()) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = listOfNotNull(
                                    item.competency.takeIf { it.isNotBlank() },
                                    item.value.takeIf { it.isNotBlank() }
                                ).joinToString(" \u00B7 "),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.teal
                            )
                        }
                        if (item.nextStep.isNotBlank()) Text("Next: ${item.nextStep}", style = MaterialTheme.typography.bodySmall, color = c.mute)
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
