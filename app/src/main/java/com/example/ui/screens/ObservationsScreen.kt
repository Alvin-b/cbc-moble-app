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

@Composable
fun ObservationsScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onAddObservation: (Int, String) -> Boolean
) {
    val c = ElimuTheme.colors
    val learners = CurriculumData.learnersByClass[state.selectedClass].orEmpty()
    var selectedLearnerIdx by remember(state.selectedClass) { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("") }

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
                title = "Observation",
                subtitle = "Record what you notice in class",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                backLabel = "Services",
                onBackClick = onBack
            )

            ElimuDropdownField(
                label = "Learner",
                selectedValue = selectedLearnerIdx.toString(),
                options = learners.mapIndexed { idx, name -> DropdownOption(idx.toString(), name) },
                onSelect = { selectedLearnerIdx = it.toIntOrNull() ?: 0 },
                testTag = "obs_learner_dropdown"
            )

            ElimuTextField(
                value = note,
                onValueChange = { note = it },
                label = "Note",
                placeholder = "e.g. Explained fractions clearly to a classmate",
                singleLine = false,
                minLines = 3,
                testTag = "obs_note_input"
            )

            Spacer(modifier = Modifier.height(12.dp))

            ElimuPrimaryButton(
                text = "Save observation",
                onClick = {
                    if (onAddObservation(selectedLearnerIdx, note)) {
                        note = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "add_obs_button"
            )

            ElimuSectionTitle(title = "Recent")

            if (state.observations.isEmpty()) {
                Text(
                    text = "No observations yet. Add your first one above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute
                )
            } else {
                state.observations.forEach { obs ->
                    ElimuCard(modifier = Modifier.padding(bottom = 8.dp)) {
                        Text(
                            text = obs.learnerName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.ink
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = obs.note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.ink
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = obs.dateDisplay,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.mute
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
