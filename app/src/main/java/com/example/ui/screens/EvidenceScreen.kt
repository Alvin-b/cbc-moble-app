package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurriculumData
import com.example.data.ElimuPrintUtils
import com.example.data.ElimuUtils
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuDropdownField
import com.example.ui.components.ElimuGhostButton
import com.example.ui.components.ElimuLevelBadge
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuPrimaryButton
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.components.ElimuSegmentedTabs
import com.example.ui.components.ElimuTextField
import com.example.ui.theme.ElimuTheme
import kotlinx.coroutines.launch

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
    onAddEvidence: (Int, String, String, String, String, String, String, String, String, String, String, String, Boolean) -> Boolean,
    onAddBatchChecklist: (String, String, String, String, String, String, Boolean, Map<Int, String>) -> Int,
    onClearPrefill: () -> Unit
) {
    val c = ElimuTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val grade = ElimuUtils.gradeOf(state.selectedClass)
    val learners = state.learnersForClass(state.selectedClass)
    val subjects = CurriculumData.subjectsForClass(state.selectedClass)
    val defaultArea = subjects.firstOrNull()?.name ?: "Mathematics"

    var captureMode by remember { mutableStateOf("single") } // "single" | "checklist"
    var selectedLearnerIdx by remember(state.selectedClass) { mutableIntStateOf(0) }
    var learningArea by remember(state.selectedClass) { mutableStateOf(defaultArea) }
    var selectedStrandKey by remember(state.selectedClass, learningArea) { mutableStateOf("") }
    var activity by remember { mutableStateOf("") }
    var tool by remember { mutableStateOf(tools.first()) }
    var competency by remember { mutableStateOf(competencies.first()) }
    var selectedValue by remember { mutableStateOf(values.first()) }
    var level by remember { mutableStateOf(levels[1]) }
    var evidence by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var reflection by remember { mutableStateOf("") }
    var nextStep by remember { mutableStateOf("") }
    var isCsl by remember { mutableStateOf(false) }
    var photoPath by remember { mutableStateOf("") }
    var checklistSummary by remember { mutableStateOf("") }
    val batchLevels = remember(state.selectedClass) { mutableStateMapOf<Int, String>() }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = ElimuPrintUtils.copyEvidencePhotoToInternal(context, uri)
                if (saved != null) photoPath = saved
            }
        }
    }

    val attachedBitmap by produceState<Bitmap?>(initialValue = null, key1 = photoPath) {
        value = ElimuPrintUtils.loadBitmapThumbnail(photoPath)
    }

    LaunchedEffect(state.evidencePrefill) {
        val prefill = state.evidencePrefill ?: return@LaunchedEffect
        captureMode = "single"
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
                title = "Learning evidence",
                subtitle = "Capture CBE portfolios, photos, CSL tasks & class checklists",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                backLabel = "Services",
                onBackClick = onBack,
                classOptions = state.availableClasses()
            )

            ElimuSegmentedTabs(
                options = listOf("single" to "Single Learner", "checklist" to "Class Checklist"),
                selectedKey = captureMode,
                onSelect = {
                    captureMode = it
                    if (it == "checklist" && tool == tools.first()) {
                        tool = "Checklist"
                    }
                }
            )

            if (captureMode == "single") {
                ElimuDropdownField(
                    label = "Learner",
                    selectedValue = selectedLearnerIdx.toString(),
                    options = learners.mapIndexed { idx, learner -> DropdownOption(idx.toString(), learner.name) },
                    onSelect = { selectedLearnerIdx = it.toIntOrNull() ?: 0 },
                    testTag = "evidence_learner"
                )
            }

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
            ElimuDropdownField("National value", selectedValue, values.map { DropdownOption(it, it) }, { selectedValue = it })

            ElimuCard(modifier = Modifier.padding(top = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Community Service Learning (CSL)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink
                        )
                        Text(
                            text = "Tag as a school/community service project",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.mute
                        )
                    }
                    Switch(
                        checked = isCsl,
                        onCheckedChange = { isCsl = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.tealInk, checkedTrackColor = c.teal)
                    )
                }
            }

            if (captureMode == "single") {
                ElimuDropdownField("Performance level", level, levels.map { DropdownOption(it, it) }, { level = it })
                ElimuTextField(evidence, { evidence = it }, "Observable evidence", "Describe what the learner did, said, created or demonstrated.", singleLine = false, minLines = 4, testTag = "evidence_note_input")

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ElimuGhostButton(
                        text = if (photoPath.isBlank()) "Attach photo artifact" else "Replace photo",
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "attach_evidence_photo_btn"
                    )
                    if (photoPath.isNotBlank()) {
                        ElimuGhostButton(
                            text = "Remove",
                            onClick = { photoPath = "" }
                        )
                    }
                }
                attachedBitmap?.let { bmp ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Selected learner work artifact preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }

                ElimuTextField(feedback, { feedback = it }, "Feedback given", "What feedback did the learner receive?", singleLine = false, minLines = 2)
                ElimuTextField(reflection, { reflection = it }, "Learner reflection", "What did the learner say or write about the activity?", singleLine = false, minLines = 2)
                ElimuTextField(nextStep, { nextStep = it }, "Next learning step / intervention", "What should happen next?", singleLine = false, minLines = 2)
                Spacer(modifier = Modifier.height(12.dp))
                ElimuPrimaryButton(
                    text = "Save evidence offline",
                    onClick = {
                        if (onAddEvidence(selectedLearnerIdx, learningArea, activity, tool, competency, selectedValue, level, evidence, feedback, reflection, nextStep, photoPath, isCsl)) {
                            selectedStrandKey = ""; activity = ""; evidence = ""; feedback = ""; reflection = ""; nextStep = ""; photoPath = ""; isCsl = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "save_evidence_button",
                    enabled = learners.isNotEmpty()
                )
            } else {
                ElimuTextField(
                    value = checklistSummary,
                    onValueChange = { checklistSummary = it },
                    label = "Observation criterion (shared across class)",
                    placeholder = "e.g. Accurately measured soil & water samples in group task",
                    singleLine = false,
                    minLines = 2
                )
                ElimuSectionTitle("Tap EE, ME, AE or BE per learner (${batchLevels.size}/${learners.size} marked)")
                learners.forEachIndexed { idx, learner ->
                    val chosen = batchLevels[idx]
                    ElimuCard(modifier = Modifier.padding(bottom = 8.dp)) {
                        Text(
                            text = learner.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            levels.forEach { lvl ->
                                val active = chosen == lvl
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
                                        .clickable(role = Role.Button) {
                                            if (active) batchLevels.remove(idx) else batchLevels[idx] = lvl
                                        }
                                        .testTag("checklist_${idx}_$lvl"),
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
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                ElimuPrimaryButton(
                    text = "Save class checklist (${batchLevels.size})",
                    onClick = {
                        val savedCount = onAddBatchChecklist(learningArea, activity, tool, competency, selectedValue, checklistSummary, isCsl, batchLevels.toMap())
                        if (savedCount > 0) {
                            batchLevels.clear()
                            checklistSummary = ""
                            activity = ""
                            isCsl = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "save_batch_checklist_button",
                    enabled = learners.isNotEmpty()
                )
            }

            ElimuSectionTitle("Recent evidence \u00B7 ${state.selectedClass} (${classEvidence.size})")
            if (classEvidence.isEmpty()) {
                Text("No evidence for ${state.selectedClass} yet. Add the first record above.", style = MaterialTheme.typography.bodySmall, color = c.mute)
            } else {
                classEvidence.take(16).forEach { item ->
                    EvidenceHistoryCard(item = item)
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun EvidenceHistoryCard(item: com.example.data.EvidenceItem) {
    val c = ElimuTheme.colors
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = item.photoPath) {
        value = ElimuPrintUtils.loadBitmapThumbnail(item.photoPath, maxDim = 320)
    }

    ElimuCard(modifier = Modifier.padding(bottom = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.learnerName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c.ink)
                Text(
                    "${item.learningArea.ifBlank { "Learning area" }} \u00B7 ${item.tool}${if (item.isCsl) " \u00B7 CSL" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.teal
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(8.dp), color = c.surf2) {
                    Text(
                        text = if (item.syncStatus == "synced") "Synced" else "Device-only",
                        fontSize = 11.sp,
                        color = if (item.syncStatus == "synced") c.ok else c.mute,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                ElimuLevelBadge(level = item.level)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(item.activity, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
        Text(item.evidence, style = MaterialTheme.typography.bodySmall, color = c.mute)
        thumb?.let { bmp ->
            Spacer(modifier = Modifier.height(6.dp))
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Evidence photo for ${item.learnerName}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }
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
