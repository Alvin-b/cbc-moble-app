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
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuDropdownField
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
    onAddEvidence: (Int, String, String, String, String, String, String, String, String, String, String) -> Boolean
) {
    val c = ElimuTheme.colors
    val learners = CurriculumData.learnersByClass[state.selectedClass].orEmpty()
    var selectedLearnerIdx by remember(state.selectedClass) { mutableIntStateOf(0) }
    var learningArea by remember { mutableStateOf("") }
    var activity by remember { mutableStateOf("") }
    var tool by remember { mutableStateOf(tools.first()) }
    var competency by remember { mutableStateOf(competencies.first()) }
    var value by remember { mutableStateOf(values.first()) }
    var level by remember { mutableStateOf(levels[1]) }
    var evidence by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var reflection by remember { mutableStateOf("") }
    var nextStep by remember { mutableStateOf("") }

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
                onBackClick = onBack
            )
            ElimuDropdownField("Learner", selectedLearnerIdx.toString(), learners.mapIndexed { idx, name -> DropdownOption(idx.toString(), name) }, { selectedLearnerIdx = it.toIntOrNull() ?: 0 }, "evidence_learner")
            ElimuTextField(learningArea, { learningArea = it }, "Learning area", "e.g. Integrated Science")
            ElimuTextField(activity, { activity = it }, "Activity / context", "e.g. Group investigation", singleLine = false, minLines = 2)
            ElimuDropdownField("Evidence tool", tool, tools.map { DropdownOption(it, it) }, { tool = it })
            ElimuDropdownField("Core competency", competency, competencies.map { DropdownOption(it, it) }, { competency = it })
            ElimuDropdownField("National value", value, values.map { DropdownOption(it, it) }, { value = it })
            ElimuDropdownField("Performance level", level, levels.map { DropdownOption(it, it) }, { level = it })
            ElimuTextField(evidence, { evidence = it }, "Observable evidence", "Describe what the learner did, said, created or demonstrated.", singleLine = false, minLines = 4)
            ElimuTextField(feedback, { feedback = it }, "Feedback given", "What feedback did the learner receive?", singleLine = false, minLines = 2)
            ElimuTextField(reflection, { reflection = it }, "Learner reflection", "What did the learner say or write about the activity?", singleLine = false, minLines = 2)
            ElimuTextField(nextStep, { nextStep = it }, "Next learning step / intervention", "What should happen next?", singleLine = false, minLines = 2)
            Spacer(modifier = Modifier.height(12.dp))
            ElimuPrimaryButton(
                text = "Save evidence offline",
                onClick = {
                    if (onAddEvidence(selectedLearnerIdx, learningArea, activity, tool, competency, value, level, evidence, feedback, reflection, nextStep)) {
                        activity = ""; evidence = ""; feedback = ""; reflection = ""; nextStep = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "save_evidence_button"
            )
            ElimuSectionTitle("Recent evidence")
            if (state.evidence.isEmpty()) {
                Text("No evidence yet. Add the first record above.", style = MaterialTheme.typography.bodySmall, color = c.mute)
            } else {
                state.evidence.take(12).forEach { item ->
                    ElimuCard(modifier = Modifier.padding(bottom = 8.dp)) {
                        Text(item.learnerName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c.ink)
                        Text("${item.learningArea.ifBlank { "Learning area" }} · ${item.level} · ${item.tool}", style = MaterialTheme.typography.bodySmall, color = c.teal)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(item.activity, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                        Text(item.evidence, style = MaterialTheme.typography.bodySmall, color = c.mute)
                        if (item.nextStep.isNotBlank()) Text("Next: ${item.nextStep}", style = MaterialTheme.typography.bodySmall, color = c.mute)
                    }
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
