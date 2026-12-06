package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.AttendanceStatus
import com.example.data.BackendLearner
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
import com.example.ui.components.ElimuSegmentedTabs
import com.example.ui.theme.ElimuTheme
import kotlin.math.roundToInt

private val rubricLevels = listOf("EE", "ME", "AE", "BE")
private val subBandRows = listOf(
    listOf("EE1", "EE2", "ME1", "ME2"),
    listOf("AE1", "AE2", "BE1", "BE2")
)

@Composable
fun MarksScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onSelectSubject: (String) -> Unit,
    onScoreChange: (Int, String) -> Unit,
    onSelectRubric: (Int, String) -> Unit,
    onSbaScoreChange: (Int, String) -> Unit,
    onSelectSbaRubric: (Int, String) -> Unit,
    onSaveMarks: () -> Unit,
    onProfileClick: () -> Unit
) {
    val c = ElimuTheme.colors
    val learners = state.learnersForClass(state.selectedClass)
    var portfolioLearner by remember(state.selectedClass) { mutableStateOf<BackendLearner?>(null) }
    val canEditMarks = BuildConfig.DEBUG || ((state.backendConnected || state.offlineMode) && "marks" in state.teacherServices)
    val isLowerTier = CurriculumData.timetableTierFor(state.selectedClass) == CurriculumData.TimetableTier.LOWER
    val grade = ElimuUtils.gradeOf(state.selectedClass)
    val supportsSba = !grade.startsWith("PP") && grade !in setOf("Grade 1", "Grade 2", "Grade 3")

    var cbaLayer by remember(state.selectedClass) { mutableStateOf("main") } // "main" | "sba"
    val activeLayer = if (supportsSba) cbaLayer else "main"
    var entryMode by remember(state.selectedClass) {
        mutableStateOf(if (isLowerTier) "rubric" else "numeric")
    }

    val scoreMap = if (activeLayer == "sba") state.sbaMarks else state.marks
    val activeScoreChange = if (activeLayer == "sba") onSbaScoreChange else onScoreChange
    val activeRubricSelect = if (activeLayer == "sba") onSelectSbaRubric else onSelectRubric

    var total = 0
    var entered = 0
    learners.indices.forEach { i ->
        val score = scoreMap[ElimuUtils.markKey(state.selectedClass, learners[i].id, state.selectedSubjectCode)]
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
                    onProfileClick = onProfileClick,
                    classOptions = state.availableClasses()
                )

                if (state.rosterLoading) Text("Loading the school roster\u2026", style = MaterialTheme.typography.bodySmall, color = c.mute)
                else if (state.rosterError.isNotBlank()) Text(state.rosterError, style = MaterialTheme.typography.bodySmall, color = c.bad)
                else if (!canEditMarks) Text("Marks access is not enabled for this teacher account.", style = MaterialTheme.typography.bodySmall, color = c.mute)
                else if (learners.isEmpty()) Text("No server roster is available for this class. Marks cannot be entered.", style = MaterialTheme.typography.bodySmall, color = c.mute)

                ElimuDropdownField(
                    label = "Learning area",
                    selectedValue = state.selectedSubjectCode,
                    options = CurriculumData.subjectsForClass(state.selectedClass).map { DropdownOption(it.code, it.name) },
                    onSelect = onSelectSubject,
                    testTag = "marks_subject_dropdown"
                )

                if (supportsSba) {
                    ElimuSegmentedTabs(
                        options = listOf("main" to "Classroom / Exam", "sba" to "KNEC SBA Project"),
                        selectedKey = activeLayer,
                        onSelect = { cbaLayer = it }
                    )
                }

                ElimuSegmentedTabs(
                    options = listOf(
                        "numeric" to "0\u2013100",
                        "rubric" to "EE\u2013BE",
                        "subband" to "8-Pt (EE1\u2013BE2)"
                    ),
                    selectedKey = entryMode,
                    onSelect = { entryMode = it }
                )

                Text(
                    text = when {
                        activeLayer == "sba" -> "School-Based Assessment (SBA) practical/project scores saved on device for CBA readiness."
                        entryMode == "rubric" -> "Tap EE (Exceeding), ME (Meeting), AE (Approaching), or BE (Below)."
                        entryMode == "subband" -> "Tap KNEC's 8-point sub-band (EE1\u2013BE2) for precision CBE reporting."
                        else -> "Enter a score from 0 to 100. KNEC 4-band and 8-point levels update automatically."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                learners.forEachIndexed { idx, learner ->
                    val name = learner.name
                    val score = scoreMap[ElimuUtils.markKey(state.selectedClass, learner.id, state.selectedSubjectCode)]
                    val level = ElimuUtils.performanceLevel(score)
                    val subBand = ElimuUtils.subBandLevel(score)
                    val displayBadge = if (entryMode == "subband") subBand else level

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
                                Column {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = c.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (subBand.isNotBlank() && entryMode == "numeric") {
                                        Text(
                                            text = "KNEC: $subBand",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.mute
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            if (entryMode == "numeric") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = score?.toString().orEmpty(),
                                        enabled = canEditMarks && learners.isNotEmpty(),
                                        onValueChange = { raw ->
                                            val digits = raw.filter { it.isDigit() }.take(3)
                                            activeScoreChange(idx, digits)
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
                            } else {
                                ElimuLevelBadge(level = displayBadge)
                            }
                        }

                        TextButton(
                            onClick = { portfolioLearner = learner },
                            modifier = Modifier.testTag("portfolio_btn_$idx")
                        ) {
                            Text("Student portfolio", color = c.teal)
                        }

                        if (entryMode == "rubric") {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rubricLevels.forEach { lvl ->
                                    val active = level == lvl
                                    val activeColor = when (lvl) {
                                        "EE" -> c.ok
                                        "ME" -> c.teal
                                        "AE" -> c.warn
                                        else -> c.bad
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(
                                                enabled = canEditMarks && learners.isNotEmpty(),
                                                role = Role.Button
                                            ) { activeRubricSelect(idx, lvl) }
                                            .testTag("rubric_${idx}_$lvl"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (active) activeColor.copy(alpha = 0.18f) else c.surf2,
                                        border = BorderStroke(1.dp, if (active) activeColor else c.line)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = lvl,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = if (active) activeColor else c.ink
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (entryMode == "subband") {
                            Spacer(modifier = Modifier.height(6.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                subBandRows.forEach { bandRow ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        bandRow.forEach { band ->
                                            val active = subBand == band
                                            val activeColor = when {
                                                band.startsWith("EE") -> c.ok
                                                band.startsWith("ME") -> c.teal
                                                band.startsWith("AE") -> c.warn
                                                else -> c.bad
                                            }
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(
                                                        enabled = canEditMarks && learners.isNotEmpty(),
                                                        role = Role.Button
                                                    ) { activeRubricSelect(idx, band) }
                                                    .testTag("subband_${idx}_$band"),
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (active) activeColor.copy(alpha = 0.18f) else c.surf2,
                                                border = BorderStroke(1.dp, if (active) activeColor else c.line)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = band,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = if (active) activeColor else c.ink
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            if (activeLayer == "main") {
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

    portfolioLearner?.let { learner ->
        val subjects = CurriculumData.subjectsForClass(state.selectedClass)
        val attendanceRows = state.attendance.filterKeys { key ->
            key.contains("|${state.selectedClass}|${learner.id}")
        }
        val present = attendanceRows.values.count { it == AttendanceStatus.PRESENT }
        val absent = attendanceRows.values.count { it == AttendanceStatus.ABSENT }
        val learnerEvidence = state.evidence.filter { ev ->
            ev.className == state.selectedClass && (ev.learnerId == learner.id || (ev.learnerId.isBlank() && ev.learnerName == learner.name))
        }
        val learnerObs = state.observations.filter { obs ->
            obs.className == state.selectedClass && (obs.learnerId == learner.id || (obs.learnerId.isBlank() && obs.learnerName == learner.name))
        }

        AlertDialog(
            onDismissRequest = { portfolioLearner = null },
            containerColor = c.surf,
            title = { Text(learner.name, color = c.ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("${state.selectedClass} \u00B7 CBE Student portfolio", color = c.mute)
                    Text(
                        "Attendance recorded: $present present \u00B7 $absent absent \u00B7 ${attendanceRows.size} register entries",
                        color = c.ink,
                        modifier = Modifier.padding(top = 8.dp)
                    )

                    Text("Assessments & KNEC rubric bands", style = MaterialTheme.typography.titleSmall, color = c.ink, modifier = Modifier.padding(top = 12.dp))
                    subjects.forEach { subject ->
                        val score = state.marks[ElimuUtils.markKey(state.selectedClass, learner.id, subject.code)]
                        val sba = state.sbaMarks[ElimuUtils.markKey(state.selectedClass, learner.id, subject.code)]
                        val sbaBit = sba?.let { " | SBA: $it" }.orEmpty()
                        val subBit = ElimuUtils.subBandLevel(score).takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                        Text(
                            "${subject.name}: ${score?.let { "$it/100 \u00B7 ${ElimuUtils.performanceLevel(it)}$subBit" } ?: "No mark recorded"}$sbaBit",
                            color = c.ink,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 5.dp)
                        )
                    }

                    if (learnerEvidence.isNotEmpty()) {
                        HorizontalDivider(color = c.line, modifier = Modifier.padding(vertical = 10.dp))
                        Text("Learning evidence (${learnerEvidence.size})", style = MaterialTheme.typography.titleSmall, color = c.ink)
                        learnerEvidence.take(5).forEach { ev ->
                            Text(
                                "\u2022 ${ev.learningArea}: ${ev.activity} [${ev.level}]${if (ev.isCsl) " (CSL)" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.teal,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            if (ev.evidence.isNotBlank()) {
                                Text("  ${ev.evidence}", style = MaterialTheme.typography.bodySmall, color = c.mute)
                            }
                        }
                    }

                    if (learnerObs.isNotEmpty()) {
                        HorizontalDivider(color = c.line, modifier = Modifier.padding(vertical = 10.dp))
                        Text("Teacher observations (${learnerObs.size})", style = MaterialTheme.typography.titleSmall, color = c.ink)
                        learnerObs.take(4).forEach { obs ->
                            val tag = obs.category.takeIf { it.isNotBlank() }?.let { "[$it] " }.orEmpty()
                            Text(
                                "\u2022 $tag${obs.note} (${obs.dateDisplay})",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }

                    Text(
                        "\u2018No mark recorded\u2019 means no score is currently available for that learning area. Local portfolio evidence and SBA scores remain safely on this device.",
                        color = c.mute,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { portfolioLearner = null }) {
                    Text("Close", color = c.teal)
                }
            }
        )
    }
}
