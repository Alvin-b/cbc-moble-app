package com.example.ui.screens

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CurriculumData
import com.example.data.ElimuUtils
import com.example.data.GeneratedSchemeRow
import com.example.data.SchemeCalendar
import com.example.data.SchemeCurriculumDesign
import com.example.data.SchemeEntry
import com.example.data.SchemeLessonSlot
import com.example.data.fitSchemeLessonCounts
import com.example.data.mergeSchemeDesigns
import com.example.data.parseSchemeBreakWeeks
import com.example.data.schemeDesignKey
import com.example.data.schemePrintHtml
import com.example.data.teachingSchemeSlots
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuAccordionCard
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuDetailLine
import com.example.ui.components.ElimuDropdownField
import com.example.ui.components.ElimuGhostButton
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuPrimaryButton
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.components.ElimuTextField
import com.example.ui.theme.ElimuTheme
import java.util.Calendar

@Composable
fun SchemesScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onSelectSubject: (String) -> Unit,
    onTermChange: (String) -> Unit,
    onGenerateSchemes: (String, List<GeneratedSchemeRow>, List<GeneratedSchemeRow>, SchemeCalendar) -> Unit,
    onPlanFromScheme: (SchemeEntry) -> Unit,
    onRecordFromScheme: (SchemeEntry) -> Unit,
    onDeleteScheme: (String) -> Unit
) {
    val c = ElimuTheme.colors
    val context = LocalContext.current
    val grade = ElimuUtils.gradeOf(state.selectedClass)
    val subjects = CurriculumData.subjectsForClass(state.selectedClass)
    val subjectName = state.schemeForm.subj.ifBlank { subjects.firstOrNull()?.name.orEmpty() }
    val localDesigns = remember(grade, subjectName) {
        CurriculumData.curriculumFor(grade, subjectName).map { item ->
            SchemeCurriculumDesign(
                id = "local-${item.id}", grade = grade, subjectId = subjectName,
                strand = item.strand, subStrand = item.subStrand,
                suggestedLessons = item.lessons?.coerceAtLeast(1) ?: 1,
                outcomes = item.outcomes, experiences = item.experiences,
                inquiry = item.kiq.lines().map(String::trim).filter(String::isNotBlank),
                resources = emptyList(), assessment = listOf("Teacher observation and learner work"), status = "local"
            )
        }
    }
    val sortSubjectId = subjects.firstOrNull { it.name == subjectName }?.code.orEmpty()
    val designs = remember(state.schemeDesigns, localDesigns, sortSubjectId) { mergeSchemeDesigns(state.schemeDesigns, localDesigns, sortSubjectId) }
    val schemeWorkerAccess = state.backendConnected && "schemes" in state.teacherServices
    val now = Calendar.getInstance()
    val year = now.get(Calendar.YEAR)
    val recommendedLessons = CurriculumData.recommendedLessonsPerWeek(state.selectedClass, subjectName) ?: 5
    var term by remember(state.activeTerm) { mutableStateOf(state.activeTerm) }
    var lessonsPerWeek by remember(state.selectedClass, subjectName) { mutableIntStateOf(recommendedLessons) }
    var termWeeks by remember(state.selectedClass, subjectName) { mutableIntStateOf(13) }
    var breakText by remember(state.selectedClass, subjectName) { mutableStateOf("") }
    var startWeek by remember(state.selectedClass, subjectName) { mutableIntStateOf(1) }
    var firstLesson by remember(state.selectedClass, subjectName) { mutableIntStateOf(1) }
    var lastLesson by remember(state.selectedClass, subjectName) { mutableIntStateOf(recommendedLessons) }
    val selected = remember(state.selectedClass, subjectName, term) { mutableStateMapOf<String, Boolean>() }
    val allocations = remember(state.selectedClass, subjectName, term) { mutableStateMapOf<String, Int>() }
    val termOptions = (listOf(term) + (year..year + 1).flatMap { y -> (1..3).map { "Term $it $y" } } + state.schemes.map { it.term }).distinct().sorted()
    val saved = state.schemes.filter { it.className == state.selectedClass && it.subject == subjectName && it.term == term }
        .sortedWith(compareBy({ it.weekNum }, { it.lesson.toIntOrNull() ?: 1 }))
    val hasContent: (SchemeEntry) -> Boolean = { it.outcomes.isNotBlank() || it.experiences.isNotBlank() || it.kiq.isNotBlank() }
    val filledKeys = saved.filter(hasContent).map { schemeDesignKey(it.strand, it.subStrand) }.toSet()
    val blankRows = saved.filterNot(hasContent).associateBy { schemeDesignKey(it.strand, it.subStrand) }
    val chosen = designs.filter { selected[it.id] == true }
    val newDesigns = chosen.filter { schemeDesignKey(it.strand, it.subStrand) !in filledKeys && schemeDesignKey(it.strand, it.subStrand) !in blankRows }
    val repairDesigns = chosen.filter { schemeDesignKey(it.strand, it.subStrand) !in filledKeys && schemeDesignKey(it.strand, it.subStrand) in blankRows }
    val countFor: (SchemeCurriculumDesign) -> Int = { allocations[it.id] ?: it.suggestedLessons.coerceAtLeast(1) }
    val breaks = parseSchemeBreakWeeks(breakText)
    val endWeek = (startWeek + termWeeks - 1).coerceAtMost(40)
    val calendar = SchemeCalendar(startWeek, endWeek, firstLesson, lastLesson, lessonsPerWeek, breaks.orEmpty())
    val allSlots = teachingSchemeSlots(calendar)
    val occupied = saved.map { SchemeLessonSlot(it.weekNum, it.lesson.toIntOrNull() ?: 1) }
    val freeSlots = teachingSchemeSlots(calendar, occupied)
    val needed = newDesigns.sumOf(countFor)
    val calendarError = when {
        breaks == null -> "Enter break weeks as positions or ranges, e.g. 8 or 8-9."
        allSlots.isEmpty() -> "The teaching window has no lessons. Check weeks, lesson range and breaks."
        else -> ""
    }

    Column(
        modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding().widthIn(max = 760.dp)
            .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ElimuPageHeader(
            title = "Schemes of work",
            subtitle = "Uses the same ElimuTrack backend worker as the main system: load KICD designs, plan the term, then save the scheme.",
            selectedClass = state.selectedClass, userName = state.user.orEmpty(),
            onSelectClass = onSelectClass, onProfileClick = onProfileClick,
            backLabel = "Services", onBackClick = onBack,
            classOptions = state.availableClasses()
        )
        ElimuCard {
            ElimuSectionTitle("1. Class, learning area and term")
            ElimuDropdownField("Learning area", subjectName, subjects.map { DropdownOption(it.name, it.name) }, onSelectSubject, testTag = "scheme_subject_dropdown")
            ElimuDropdownField("Term", term, termOptions.map { DropdownOption(it, it) }, {
                term = it
                onTermChange(it)
            })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ElimuDropdownField("Lessons / week", lessonsPerWeek.toString(), (1..20).map { DropdownOption(it.toString(), it.toString()) }, {
                    lessonsPerWeek = it.toInt(); firstLesson = firstLesson.coerceAtMost(lessonsPerWeek); lastLesson = lessonsPerWeek
                }, modifier = Modifier.weight(1f))
                ElimuDropdownField("Term weeks", termWeeks.toString(), (1..40).map { DropdownOption(it.toString(), "$it weeks") }, { termWeeks = it.toInt() }, modifier = Modifier.weight(1f))
            }
            ElimuTextField(value = breakText, onValueChange = { breakText = it }, label = "Break week positions", placeholder = "e.g. 8, 12-13")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ElimuDropdownField("Start week", startWeek.toString(), (1..40).map { DropdownOption(it.toString(), "Week $it") }, { startWeek = it.toInt() }, modifier = Modifier.weight(1f))
                ElimuDropdownField("First lesson", firstLesson.toString(), (1..lessonsPerWeek).map { DropdownOption(it.toString(), "Lesson $it") }, { firstLesson = it.toInt() }, modifier = Modifier.weight(1f))
                ElimuDropdownField("Last lesson", lastLesson.toString(), (1..lessonsPerWeek).map { DropdownOption(it.toString(), "Lesson $it") }, { lastLesson = it.toInt() }, modifier = Modifier.weight(1f))
            }
            Text("Teaching window: weeks $startWeek–$endWeek • $lessonsPerWeek lessons weekly", color = c.mute, style = MaterialTheme.typography.bodySmall)
            if (calendarError.isNotBlank()) Text(calendarError, color = c.bad, style = MaterialTheme.typography.bodySmall)
        }
        ElimuCard {
            ElimuSectionTitle("2. Select curriculum and allocate lessons")
            Text("$grade $subjectName • ${designs.size} sub-strands", color = c.mute, style = MaterialTheme.typography.bodySmall)
            if (state.schemeLoading) Text("Loading shared curriculum and schemes…", color = c.teal, style = MaterialTheme.typography.bodySmall)
            if (state.schemeError.isNotBlank()) Text(state.schemeError, color = c.bad, style = MaterialTheme.typography.bodySmall)
            if (!state.backendConnected) Text("On-device curriculum remains available for planning. Connect to the ElimuTrack backend to load worker-managed curriculum and save shared schemes.", color = c.warn, style = MaterialTheme.typography.bodySmall)
            else if ("kicd" !in state.teacherServices) Text("Showing the bundled curriculum while KICD Designs access is unavailable. Ask the administrator to enable KICD Designs for a live worker refresh.", color = c.warn, style = MaterialTheme.typography.bodySmall)
            if (state.backendConnected) ElimuGhostButton("Refresh from backend worker", { onSelectSubject(subjectName) }, modifier = Modifier.fillMaxWidth())
            if (designs.isEmpty() && state.backendConnected && !state.schemeLoading) Text("No active curriculum designs were returned for this grade and learning area.", color = c.warn, style = MaterialTheme.typography.bodySmall)
            designs.groupBy { it.strand }.forEach { (strand, group) ->
                ElimuCard(modifier = Modifier.padding(top = 8.dp)) {
                    Text(strand, color = c.ink, style = MaterialTheme.typography.titleSmall)
                    group.forEach { design ->
                        val key = schemeDesignKey(design.strand, design.subStrand)
                        val isChecked = selected[design.id] == true
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(checked = isChecked, onCheckedChange = { selected[design.id] = it })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(design.subStrand, color = c.ink, style = MaterialTheme.typography.bodyMedium)
                                Text("Suggested ${design.suggestedLessons} lessons" + when {
                                    key in filledKeys -> " • already in scheme"
                                    key in blankRows -> " • blank row will be repaired"
                                    else -> ""
                                }, color = if (key in filledKeys) c.warn else c.mute, style = MaterialTheme.typography.labelSmall)
                            }
                            if (isChecked && key !in filledKeys && key !in blankRows) {
                                ElimuDropdownField("Lessons", countFor(design).toString(), (1..40).map { DropdownOption(it.toString(), it.toString()) }, { allocations[design.id] = it.toInt() }, modifier = Modifier.weight(.6f))
                            }
                        }
                    }
                }
            }
            Text("${freeSlots.size} free slots • $needed lessons allocated • ${allSlots.size - freeSlots.size} occupied", color = if (needed > freeSlots.size) c.warn else c.teal, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            var previewOffset = 0
            newDesigns.forEach { design ->
                val slots = freeSlots.drop(previewOffset).take(countFor(design))
                previewOffset += countFor(design)
                if (slots.isNotEmpty()) Text(
                    "Preview · ${design.subStrand}: ${slots.first().let { "W${it.week}/L${it.lesson}" }}–${slots.last().let { "W${it.week}/L${it.lesson}" }} (${slots.size} lessons)",
                    color = c.mute, style = MaterialTheme.typography.labelSmall
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ElimuGhostButton("Select all", { designs.forEach { selected[it.id] = true } }, modifier = Modifier.weight(1f))
                ElimuGhostButton("Clear", { selected.clear() }, modifier = Modifier.weight(1f))
                ElimuGhostButton("Fit to term", {
                    fitSchemeLessonCounts(newDesigns.map { it.suggestedLessons }, freeSlots.size)?.let { counts ->
                        newDesigns.forEachIndexed { index, design -> allocations[design.id] = counts[index] }
                    }
                }, modifier = Modifier.weight(1f), isActive = true)
            }
            val canSave = schemeWorkerAccess && chosen.isNotEmpty() && calendarError.isBlank() && needed <= freeSlots.size && (newDesigns.isNotEmpty() || repairDesigns.isNotEmpty()) && !state.schemeLoading
            ElimuPrimaryButton(
                text = if (state.schemeLoading) "Saving…" else if (schemeWorkerAccess) "Generate and save shared scheme" else if (state.backendConnected) "Request worker access" else "Connect to save shared scheme",
                onClick = {
                    val rows = mutableListOf<GeneratedSchemeRow>()
                    var cursor = 0
                    newDesigns.forEach { design ->
                        val outcomes = design.outcomes.map(String::trim).filter(String::isNotBlank)
                        val experiences = design.experiences.map(String::trim).filter(String::isNotBlank)
                        val outcomeText = if (outcomes.isEmpty()) "" else (if (outcomes.any { it.startsWith("By the end", true) }) "" else "By the end of the lesson the learner should be able to:\n") + outcomes.joinToString("\n") { "• $it" }
                        val experienceText = if (experiences.isEmpty()) "" else (if (experiences.any { it.startsWith("The learner is guided", true) }) "" else "The learner is guided to:\n") + experiences.joinToString("\n") { "• $it" }
                        repeat(countFor(design)) {
                            val slot = freeSlots[cursor++]
                            rows += GeneratedSchemeRow(slot.week, slot.lesson, design.strand, design.subStrand, outcomeText, experienceText, design.inquiry.joinToString("\n"), design.resources.joinToString(", "), design.assessment.joinToString(", "))
                        }
                    }
                    val repairs = repairDesigns.mapNotNull { design ->
                        val old = blankRows[schemeDesignKey(design.strand, design.subStrand)] ?: return@mapNotNull null
                        val outcomes = design.outcomes.map(String::trim).filter(String::isNotBlank)
                        val experiences = design.experiences.map(String::trim).filter(String::isNotBlank)
                        val outcomeText = if (outcomes.isEmpty()) "" else (if (outcomes.any { it.startsWith("By the end", true) }) "" else "By the end of the lesson the learner should be able to:\n") + outcomes.joinToString("\n") { "• $it" }
                        val experienceText = if (experiences.isEmpty()) "" else (if (experiences.any { it.startsWith("The learner is guided", true) }) "" else "The learner is guided to:\n") + experiences.joinToString("\n") { "• $it" }
                        GeneratedSchemeRow(old.weekNum, old.lesson.toIntOrNull() ?: 1, design.strand, design.subStrand,
                            outcomeText, experienceText,
                            design.inquiry.filter(String::isNotBlank).joinToString("\n"), design.resources.filter(String::isNotBlank).joinToString(", "), design.assessment.filter(String::isNotBlank).joinToString(", "))
                    }
                    onGenerateSchemes(term, rows, repairs, calendar)
                },
                enabled = canSave, modifier = Modifier.fillMaxWidth()
            )
        }
        val classPlans = state.lessonPlans.filter { it.className == state.selectedClass && it.subject == subjectName }
        val classRecords = state.records.filter { it.className == state.selectedClass && it.subject == subjectName }
        val taughtCount = saved.count { entry ->
            classRecords.any { r ->
                (r.schemeId == entry.id || (r.weekNum == entry.weekNum && r.lesson == entry.lesson)) &&
                    r.status.equals("Taught", ignoreCase = true)
            }
        }
        val plannedCount = saved.count { entry ->
            classPlans.any { p -> p.schemeId == entry.id || (p.weekNum == entry.weekNum && p.lessonNum.toString() == entry.lesson) }
        }
        ElimuSectionTitle("3. Saved scheme \u2022 ${state.selectedClass} \u2022 $subjectName \u2022 $term")
        if (saved.isNotEmpty()) ElimuGhostButton("Print scheme (landscape)", {
            val printableTerm = term.replace(Regex("\\s+\\d{4}$"), "").uppercase()
            printScheme(context, schemePrintHtml(state.schoolName.ifBlank { "SCHOOL NAME" }, state.user.orEmpty().ifBlank { "TEACHER'S NAME" }, grade, subjectName, printableTerm, saved), "${state.selectedClass}-${subjectName}-scheme")
        }, modifier = Modifier.fillMaxWidth())
        if (saved.isNotEmpty()) {
            Text(
                text = "Coverage: $taughtCount of ${saved.size} taught \u2022 $plannedCount planned",
                color = if (taughtCount > 0) c.ok else c.teal,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
            )
        }
        if (saved.isEmpty()) Text("No saved scheme rows for this class, learning area and term.", color = c.mute, style = MaterialTheme.typography.bodySmall)
        saved.forEach { entry ->
            val recMatch = classRecords.lastOrNull { r ->
                r.schemeId == entry.id || (r.weekNum == entry.weekNum && r.lesson == entry.lesson)
            }
            val planMatch = classPlans.firstOrNull { p ->
                p.schemeId == entry.id || (p.weekNum == entry.weekNum && p.lessonNum.toString() == entry.lesson)
            }
            val statusLabel = when {
                recMatch != null -> recMatch.status
                planMatch != null -> "Planned"
                else -> "Pending"
            }
            ElimuAccordionCard(
                title = "Week ${entry.weekNum} \u00B7 Lesson ${entry.lesson.ifBlank { "1" }} \u00B7 ${entry.subStrand.ifBlank { "Untitled" }}",
                subtitle = "Status: $statusLabel",
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                ElimuDetailLine("Status", statusLabel)
                ElimuDetailLine("Strand", entry.strand)
                ElimuDetailLine("Sub-strand", entry.subStrand)
                ElimuDetailLine("Specific learning outcomes", entry.outcomes)
                ElimuDetailLine("Learning experiences", entry.experiences)
                ElimuDetailLine("Key inquiry question", entry.kiq)
                ElimuDetailLine("Learning resources", entry.resources)
                ElimuDetailLine("Assessment", entry.assessment)
                ElimuDetailLine("Remarks", entry.remarks)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ElimuGhostButton("Plan lesson", { onPlanFromScheme(entry) }, modifier = Modifier.weight(1f))
                    ElimuGhostButton("Record lesson", { onRecordFromScheme(entry) }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                ElimuGhostButton("Delete from website", { onDeleteScheme(entry.id) }, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

private fun printScheme(context: Context, html: String, documentName: String) {
    val webView = WebView(context)
    webView.settings.javaScriptEnabled = false
    webView.webViewClient = object : WebViewClient() {
        override fun onPageFinished(view: WebView, url: String?) {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val adapter = view.createPrintDocumentAdapter(documentName.replace(Regex("[^A-Za-z0-9_-]"), "_"))
            val attributes = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.UNKNOWN_LANDSCAPE)
                .setResolution(PrintAttributes.Resolution("scheme", "Scheme print", 300, 300))
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
            printManager.print(documentName, adapter, attributes)
        }
    }
    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
}
