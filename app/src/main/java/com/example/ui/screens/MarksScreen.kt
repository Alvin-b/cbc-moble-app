package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.CurriculumData
import com.example.data.ElimuUtils
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuAvatar
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuDropdownField
import com.example.ui.components.ElimuLevelBadge
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuPrimaryButton
import com.example.ui.theme.ElimuTheme
import kotlin.math.roundToInt

@Composable
fun MarksScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onSelectSubject: (String) -> Unit,
    onScoreChange: (Int, String) -> Unit,
    onSaveMarks: () -> Unit,
    onProfileClick: () -> Unit
) {
    val c = ElimuTheme.colors
    val learners = state.learnersForClass(state.selectedClass)
    val canEditMarks = BuildConfig.DEBUG || ((state.backendConnected || state.offlineMode) && "marks" in state.teacherServices)
    var total = 0
    var entered = 0
    learners.indices.forEach { i ->
        val score = state.marks[ElimuUtils.markKey(state.selectedClass, learners[i].id, state.selectedSubjectCode)]
        if (score != null) {
            total += score
            entered++
        }
    }
    val subtitle = buildString {
        append("$entered of ${learners.size} entered")
        if (entered > 0) {
            append(" \u00B7 average ${(total.toFloat() / entered).roundToInt()}")
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                ElimuPageHeader(
                    title = "Marks",
                    subtitle = subtitle,
                    selectedClass = state.selectedClass,
                    userName = state.user.orEmpty(),
                    onSelectClass = onSelectClass,
                    onProfileClick = onProfileClick
                )

                if (state.rosterLoading) Text("Loading the school roster…", style = MaterialTheme.typography.bodySmall, color = c.mute)
                else if (state.rosterError.isNotBlank()) Text(state.rosterError, style = MaterialTheme.typography.bodySmall, color = c.bad)
                else if (!canEditMarks) Text("Marks access is not enabled for this teacher account.", style = MaterialTheme.typography.bodySmall, color = c.mute)
                else if (learners.isEmpty()) Text("No server roster is available for this class. Marks cannot be entered.", style = MaterialTheme.typography.bodySmall, color = c.mute)

                ElimuDropdownField(
                    label = "Subject",
                    selectedValue = state.selectedSubjectCode,
                    options = CurriculumData.subjectsForClass(state.selectedClass).map { DropdownOption(it.code, it.name) },
                    onSelect = onSelectSubject,
                    testTag = "marks_subject_dropdown"
                )

                Spacer(modifier = Modifier.height(10.dp))

                learners.forEachIndexed { idx, learner ->
                    val name = learner.name
                    val score = state.marks[ElimuUtils.markKey(state.selectedClass, learner.id, state.selectedSubjectCode)]
                    val level = ElimuUtils.performanceLevel(score)
                    ElimuCard(
                        modifier = Modifier.padding(bottom = 8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ElimuAvatar(name = name)
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = c.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = score?.toString().orEmpty(),
                                    enabled = canEditMarks && learners.isNotEmpty(),
                                    onValueChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }.take(3)
                                        onScoreChange(idx, digits)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = c.surf,
                                        unfocusedContainerColor = c.surf,
                                        focusedBorderColor = c.teal,
                                        unfocusedBorderColor = c.line,
                                        focusedTextColor = c.ink,
                                        unfocusedTextColor = c.ink,
                                        cursorColor = c.teal
                                    ),
                                    textStyle = LocalTextStyle.current.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        textAlign = TextAlign.Center
                                    ),
                                    modifier = Modifier
                                        .width(74.dp)
                                        .testTag("score_input_$idx")
                                )

                                ElimuLevelBadge(level = level)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(c.bg.copy(alpha = 0f), c.bg.copy(alpha = 0.96f), c.bg)
                        )
                    )
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                ElimuPrimaryButton(
                    text = "Save marks",
                    onClick = onSaveMarks,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "save_marks_button",
                    enabled = canEditMarks && learners.isNotEmpty()
                )
            }
        }
    }
}
