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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.unit.dp
import com.example.data.CurriculumData
import com.example.data.CurriculumItem
import com.example.data.ElimuUtils
import com.example.data.SchemeEntry
import com.example.data.SchemeFormState
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuAccordionCard
import com.example.ui.components.ElimuCard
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
    onGenerateSchemes: (Set<Int>, Int, Int, Int, Int) -> Unit,
    onPlanFromScheme: (SchemeEntry) -> Unit,
    onDeleteScheme: (String) -> Unit
) {
    val c = ElimuTheme.colors
    val form = state.schemeForm
    val grade = ElimuUtils.gradeOf(state.selectedClass)
    val subj = form.subj.ifBlank { "Mathematics" }
    val currRows = CurriculumData.curriculumFor(grade, subj).sortedWith(
        compareBy<CurriculumItem> {
            it.strandNo.toDoubleOrNull() ?: Double.MAX_VALUE
        }.thenBy {
            it.strand
        }.thenBy {
            it.subStrandNo.toDoubleOrNull() ?: Double.MAX_VALUE
        }.thenBy {
            it.subStrand
        }.thenBy { it.id }
    )
    val subjectOptions = CurriculumData.subjectsForClass(state.selectedClass).map { sj ->
        DropdownOption(sj.name, sj.name + if (CurriculumData.curriculumFor(grade, sj.name).isNotEmpty()) " • curriculum" else "")
    }
    val weekOptions = (1..13).map { DropdownOption("Week $it", "Week $it") }
    val list = state.schemes.filter { it.className == state.selectedClass && it.subject == subj }.sortedWith(compareBy({ it.weekNum }, { it.lesson }))
    val groups = currRows.groupBy { "${it.strandNo} ${it.strand}" }
    var selectedIds by remember(grade, subj) { mutableStateOf(emptySet<Int>()) }
    val recommendedLessons = CurriculumData.recommendedLessonsPerWeek(state.selectedClass, subj)
    var lessonsPerWeek by remember(grade, subj) { mutableIntStateOf(recommendedLessons ?: 1) }
    var teachingWeeks by remember(grade, subj) { mutableIntStateOf(13) }
    var breakWeeks by remember(grade, subj) { mutableIntStateOf(0) }
    var startWeek by remember(grade, subj) { mutableIntStateOf(1) }
    val totalLessons = currRows.filter { it.id in selectedIds }.sumOf { (it.lessons ?: 1).coerceIn(1, 20) }
    val availableLessons = (teachingWeeks - breakWeeks).coerceAtLeast(0) * lessonsPerWeek
    val overCapacity = totalLessons > availableLessons
    val existingKeys = list.map { "${it.strand}::${it.subStrand}" }.toSet()

    Box(
        modifier = Modifier.fillMaxSize().background(c.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            ElimuPageHeader(
                title = "Schemes of work",
                subtitle = "Choose the class, learning area and term, then select the strands to cover",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                backLabel = "Services",
                onBackClick = onBack
            )

            ElimuCard {
                ElimuSectionTitle(title = "1. Class, learning area and term", modifier = Modifier.padding(top = 0.dp))
                ElimuDropdownField("Learning area", subj, subjectOptions, onSelectSubject, testTag = "scheme_subject_dropdown")
                ElimuDropdownField("Term", "Term 3", listOf(DropdownOption("Term 3", "Term 3")), {})
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ElimuDropdownField(
                        label = "Lessons per week", selectedValue = lessonsPerWeek.toString(),
                        options = (1..6).map { DropdownOption(it.toString(), it.toString()) },
                        onSelect = { lessonsPerWeek = it.toInt() }, modifier = Modifier.weight(1f)
                    )
                    ElimuDropdownField(
                        label = "Teaching weeks", selectedValue = teachingWeeks.toString(),
                        options = (1..20).map { DropdownOption(it.toString(), "${it} weeks") },
                        onSelect = { teachingWeeks = it.toInt() }, modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ElimuDropdownField(
                        label = "Break weeks", selectedValue = breakWeeks.toString(),
                        options = (0..6).map { DropdownOption(it.toString(), it.toString()) },
                        onSelect = { breakWeeks = it.toInt().coerceAtMost((teachingWeeks - 1).coerceAtLeast(0)) }, modifier = Modifier.weight(1f)
                    )
                    ElimuDropdownField(
                        label = "Start week", selectedValue = startWeek.toString(),
                        options = (1..13).map { DropdownOption(it.toString(), "Week $it") },
                        onSelect = { startWeek = it.toInt() }, modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = if (recommendedLessons != null) "KICD recommends $recommendedLessons lessons per week for this learning area. You can override it for your school timetable." else "No verified KICD default is loaded for this learning area; choose the school timetable value.",
                    style = MaterialTheme.typography.labelSmall, color = c.mute, modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    text = "Capacity: $availableLessons lessons • selected: $totalLessons • ${if (overCapacity) "${totalLessons - availableLessons} over capacity" else "${availableLessons - totalLessons} remaining"}",
                    style = MaterialTheme.typography.labelSmall, color = if (overCapacity) c.warn else c.teal, modifier = Modifier.padding(top = 4.dp)
                )
            }

            ElimuCard {
                ElimuSectionTitle(title = "2. Select the strands to cover this term", modifier = Modifier.padding(top = 0.dp))
                Text(
                    text = "${groups.size} strand${if (groups.size == 1) "" else "s"} • ${currRows.size} sub-strand${if (currRows.size == 1) "" else "s"} for $grade $subj",
                    style = MaterialTheme.typography.bodySmall, color = c.mute
                )
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ElimuGhostButton("Select all", { selectedIds = currRows.map { it.id }.toSet() }, modifier = Modifier.weight(1f))
                    ElimuGhostButton("Clear", { selectedIds = emptySet() }, modifier = Modifier.weight(1f))
                }

                groups.forEach { (strand, items) ->
                    val ids = items.map { it.id }.toSet()
                    val allSelected = ids.all { it in selectedIds }
                    val someSelected = ids.any { it in selectedIds }
                    ElimuCard(
                        modifier = Modifier.padding(top = 8.dp),
                        borderColor = if (someSelected) c.teal.copy(alpha = 0.7f) else c.line,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = allSelected,
                                onCheckedChange = { checked -> selectedIds = if (checked) selectedIds + ids else selectedIds - ids },
                                colors = CheckboxDefaults.colors(checkedColor = c.teal, checkmarkColor = c.tealInk)
                            )
                            Text("Strand $strand", color = c.ink, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.weight(1f))
                            Text("${items.size} sub-strand${if (items.size == 1) "" else "s"}", color = c.mute, style = MaterialTheme.typography.labelSmall)
                        }
                        items.forEach { item ->
                            CurriculumSelectionCard(
                                item = item,
                                checked = item.id in selectedIds,
                                alreadyInScheme = "${item.strand}::${item.subStrand}" in existingKeys,
                                onCheckedChange = { checked -> selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id }
                            )
                        }
                    }
                }

                ElimuCard(
                    modifier = Modifier.padding(top = 12.dp),
                    borderColor = c.teal.copy(alpha = 0.45f)
                ) {
                    Text("${selectedIds.size} sub-strands selected • $totalLessons lessons", color = c.ink, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    ElimuPrimaryButton(
                        text = "Generate scheme of work",
                        onClick = { onGenerateSchemes(selectedIds, lessonsPerWeek, startWeek, teachingWeeks, breakWeeks) },
                        enabled = !overCapacity && selectedIds.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(), testTag = "generate_scheme_button"
                    )
                }
            }

            ElimuSchoolHeaderCard("Scheme of work", state.selectedClass, subj, state.user.orEmpty())
            Text(
                text = if (state.backendConnected) "Synced with school workspace" else "Testing mode • local scheme draft",
                style = MaterialTheme.typography.labelSmall, color = if (state.backendConnected) c.teal else c.mute,
                modifier = Modifier.padding(top = 8.dp)
            )
            ElimuSectionTitle("3. ${state.selectedClass} $subj schemes of work · Term 3")
            if (list.isEmpty()) {
                Text("Nothing in this scheme yet. Select curriculum sub-strands above or add one row manually.", color = c.mute, style = MaterialTheme.typography.bodySmall)
            } else {
                list.forEach { entry ->
                    val lessonBit = if (entry.lesson.isNotBlank()) " · Lesson ${entry.lesson}" else ""
                    ElimuAccordionCard("${entry.week}$lessonBit · ${entry.subStrand.ifBlank { "Untitled" }}", modifier = Modifier.padding(bottom = 8.dp)) {
                        ElimuDetailLine("Strand", entry.strand)
                        ElimuDetailLine("Sub-strand", entry.subStrand)
                        ElimuDetailLine("Specific learning outcomes", entry.outcomes)
                        ElimuDetailLine("Learning experiences", entry.experiences)
                        ElimuDetailLine("Key inquiry question", entry.kiq)
                        ElimuDetailLine("Learning resources", entry.resources)
                        ElimuDetailLine("Assessment", entry.assessment)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            ElimuGhostButton("Plan this lesson", { onPlanFromScheme(entry) })
                            ElimuGhostButton("Remove", { onDeleteScheme(entry.id) })
                        }
                    }
                }
            }

            ElimuCard {
                ElimuSectionTitle("4. Add one row manually", modifier = Modifier.padding(top = 0.dp))
                ElimuDropdownField("Week", form.week.ifBlank { "Week 1" }, weekOptions, { wk -> onUpdateForm { it.copy(week = wk) } })
                ElimuTextField(form.lesson, { v -> onUpdateForm { it.copy(lesson = v) } }, "Lesson number", "e.g. 1")
                if (currRows.isNotEmpty()) {
                    ElimuDropdownField("Pick from curriculum", form.cid, listOf(DropdownOption("", "— choose a sub-strand —")) + currRows.map { DropdownOption(it.id.toString(), "${it.subStrandNo} ${it.subStrand}") }, onPickCurriculum)
                }
                ElimuTextField(form.strand, { v -> onUpdateForm { it.copy(strand = v) } }, "Strand")
                ElimuTextField(form.sub, { v -> onUpdateForm { it.copy(sub = v) } }, "Sub-strand")
                ElimuTextField(form.outcomes, { v -> onUpdateForm { it.copy(outcomes = v) } }, "Specific learning outcomes", singleLine = false, minLines = 3)
                ElimuTextField(form.experiences, { v -> onUpdateForm { it.copy(experiences = v) } }, "Learning experiences", singleLine = false, minLines = 3)
                ElimuTextField(form.kiq, { v -> onUpdateForm { it.copy(kiq = v) } }, "Key inquiry question", singleLine = false, minLines = 2)
                ElimuTextField(form.resources, { v -> onUpdateForm { it.copy(resources = v) } }, "Learning resources", singleLine = false, minLines = 2)
                ElimuTextField(form.assessment, { v -> onUpdateForm { it.copy(assessment = v) } }, "Assessment")
                ElimuPrimaryButton("Add to scheme", onAddScheme, modifier = Modifier.fillMaxWidth(), testTag = "add_scheme_button")
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun CurriculumSelectionCard(item: CurriculumItem, checked: Boolean, alreadyInScheme: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val c = ElimuTheme.colors
    ElimuCard(
        modifier = Modifier.padding(top = 6.dp),
        borderColor = if (checked) c.teal.copy(alpha = 0.7f) else c.line,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)
    ) {
        Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
            Checkbox(checked = checked, onCheckedChange = onCheckedChange, colors = CheckboxDefaults.colors(checkedColor = c.teal, checkmarkColor = c.tealInk))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.subStrand, color = c.ink, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${(item.lessons ?: 1).coerceIn(1, 20)} lessons suggested${if (alreadyInScheme) " · already in scheme" else ""}",
                    color = if (alreadyInScheme) c.warn else c.mute, style = MaterialTheme.typography.labelSmall
                )
                if (item.outcomes.isNotEmpty()) Text(item.outcomes.take(2).joinToString("; "), color = c.mute, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
        }
    }
}
