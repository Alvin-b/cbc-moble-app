package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ObservationItem
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuDropdownField
import com.example.ui.components.ElimuGhostButton
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuPrimaryButton
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.components.ElimuTextField
import com.example.ui.theme.ElimuTheme

private val obsCategories = listOf("General", "Collaboration", "Critical Thinking", "Values & Conduct", "Needs Support")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObservationsScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onAddObservation: (Int, String, String) -> Boolean,
    onPromoteToEvidence: (ObservationItem) -> Unit
) {
    val c = ElimuTheme.colors
    val learners = state.learnersForClass(state.selectedClass)
    var selectedLearnerIdx by remember(state.selectedClass) { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(obsCategories.first()) }
    val classObservations = state.observations.filter { it.className == state.selectedClass }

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
                onBackClick = onBack,
                classOptions = state.availableClasses()
            )

            if (learners.isEmpty()) {
                Text(
                    text = "No learner roster is available for ${state.selectedClass}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            ElimuDropdownField(
                label = "Learner",
                selectedValue = selectedLearnerIdx.toString(),
                options = learners.mapIndexed { idx, learner -> DropdownOption(idx.toString(), learner.name) },
                onSelect = { selectedLearnerIdx = it.toIntOrNull() ?: 0 },
                testTag = "obs_learner_dropdown"
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "CBE Tag", style = MaterialTheme.typography.bodySmall, color = c.mute)
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                obsCategories.forEach { cat ->
                    val active = selectedCategory == cat
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedCategory = cat },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) c.teal.copy(alpha = 0.18f) else c.surf2
                    ) {
                        Text(
                            text = cat,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) c.teal else c.ink,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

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
                    if (onAddObservation(selectedLearnerIdx, note, selectedCategory)) {
                        note = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "add_obs_button",
                enabled = learners.isNotEmpty()
            )

            ElimuSectionTitle(title = "Recent \u00B7 ${state.selectedClass} (${classObservations.size})")

            if (classObservations.isEmpty()) {
                Text(
                    text = "No observations for ${state.selectedClass} yet. Add your first one above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute
                )
            } else {
                classObservations.forEachIndexed { idx, obs ->
                    ElimuCard(modifier = Modifier.padding(bottom = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = obs.learnerName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.ink,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (obs.category.isNotBlank()) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = c.teal.copy(alpha = 0.14f)) {
                                        Text(
                                            text = obs.category,
                                            fontSize = 11.sp,
                                            color = c.teal,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = c.surf2) {
                                    Text(
                                        text = if (obs.syncStatus == "synced") "Synced" else "Device-only",
                                        fontSize = 11.sp,
                                        color = if (obs.syncStatus == "synced") c.ok else c.mute,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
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
                        Spacer(modifier = Modifier.height(8.dp))
                        ElimuGhostButton(
                            text = "Promote to CBC Evidence",
                            onClick = { onPromoteToEvidence(obs) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "promote_obs_evidence_$idx"
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
