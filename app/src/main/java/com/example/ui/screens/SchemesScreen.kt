package com.example.ui.screens

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurriculumData
import com.example.data.ElimuUtils
import com.example.data.GeneratedSchemeRow
import com.example.data.SchemeCalendar
import com.example.data.SchemeCurriculumDesign
import com.example.data.SchemeDesignSelection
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
import com.example.ui.components.ElimuSegmentedTabs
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
    onConnectBackend: (String, String, String, String) -> Unit,
    onGenerateSchemes: (String, List<SchemeDesignSelection>, List<GeneratedSchemeRow>, List<GeneratedSchemeRow>, SchemeCalendar, Boolean) -> Unit,
    onOpenPipeline: () -> Unit,
    onAutoPlanScheme: (SchemeEntry) -> Unit,
    onAutoPlanAll: (List<SchemeEntry>, List<com.example.data.LessonPlanEntry>) -> Unit,
    onMarkSchemeTaught: (SchemeEntry) -> Unit,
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
    val usePureBackendDesigns = state.backendConnected &&
        ("kicd" in state.teacherServices || "schemes" in state.teacherServices) &&
        state.schemeDesigns.isNotEmpty()
    val designs = remember(state.schemeDesigns, localDesigns, sortSubjectId, usePureBackendDesigns) {
        if (usePureBackendDesigns) {
            mergeSchemeDesigns(state.schemeDesigns, emptyList(), sortSubjectId)
        } else {
            mergeSchemeDesigns(state.schemeDesigns, localDesigns, sortSubjectId)
        }
    }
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
    var outputViewMode by remember { mutableStateOf("table") } // "table" | "cards"
    var showConnectDialog by remember { mutableStateOf(false) }

    val selected = remember(state.selectedClass, subjectName, term) { mutableStateMapOf<String, Boolean>() }
    val allocations = remember(state.selectedClass, subjectName, term) { mutableStateMapOf<String, Int>() }
    var fitToTermRequested by remember(state.selectedClass, subjectName, term) { mutableStateOf(false) }
    val termOptions = (listOf(term) + (year..year + 1).flatMap { y -> (1..3).map { "Term $it $y" } } + state.schemes.map { it.term }).distinct().sorted()
    val saved = state.schemes
        .filter { it.className == state.selectedClass && it.subject == subjectName && ElimuUtils.sameTerm(it.term, term) }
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

    LaunchedEffect(state.backendConnected) {
        if (state.backendConnected) showConnectDialog = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .widthIn(max = 760.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ElimuPageHeader(
            title = "Schemes of work",
            subtitle = "Generated & saved directly on your ElimuTrack backend for Lesson Plans and Records of Work.",
            selectedClass = state.selectedClass,
            userName = state.user.orEmpty(),
            onSelectClass = onSelectClass,
            onProfileClick = onProfileClick,
            backLabel = "Services",
            onBackClick = onBack,
            classOptions = state.availableClasses()
        )

        if (!state.backendConnected) {
            ElimuCard {
                Text(
                    text = "Backend connection required for Schemes of Work",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.warn
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Connect to your school's ElimuTrack backend so curriculum designs are loaded and schemes are generated in the backend—ready for Lesson Plans and Records of Work.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute
                )
                Spacer(Modifier.height(10.dp))
                ElimuPrimaryButton(
                    text = "Connect to backend",
                    onClick = { showConnectDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "connect_backend_from_schemes_btn"
                )
            }
        } else {
            ElimuCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Connected to backend",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.ok
                        )
                        Text(
                            text = state.schoolName.ifBlank { "ElimuTrack School Backend" },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.mute,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ElimuGhostButton(
                        text = "Sync",
                        onClick = { onSelectSubject(subjectName) }
                    )
                }
            }
        }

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

        val groupedStrands = designs.groupBy { it.strand }
        ElimuCard {
            ElimuSectionTitle("2. Select strands & sub-strands")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${groupedStrands.size} strands \u00B7 ${designs.size} sub-strands for $grade \u00B7 $subjectName",
                    color = c.mute,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ElimuGhostButton("Select all", { designs.forEach { selected[it.id] = true } }, modifier = Modifier.weight(1f))
                ElimuGhostButton("Clear", { selected.clear() }, modifier = Modifier.weight(1f))
                ElimuGhostButton("Fit to term", {
                    fitToTermRequested = true
                    fitSchemeLessonCounts(newDesigns.map { it.suggestedLessons }, freeSlots.size)?.let { counts ->
                        newDesigns.forEachIndexed { index, design -> allocations[design.id] = counts[index] }
                    }
                }, modifier = Modifier.weight(1f), isActive = true)
            }

            if (state.schemeLoading) Text("Communicating with ElimuTrack backend…", color = c.teal, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            if (state.schemeError.isNotBlank()) Text(state.schemeError, color = c.bad, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            if (state.backendConnected && "kicd" !in state.teacherServices && "schemes" !in state.teacherServices) {
                Text("Showing bundled curriculum while KICD Designs access is unavailable. Ask your administrator to enable Schemes or KICD Designs.", color = c.warn, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            }
            if (designs.isEmpty() && state.backendConnected && !state.schemeLoading) {
                Text("No active curriculum designs were returned by the backend for $grade · $subjectName.", color = c.warn, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            }

            groupedStrands.forEach { (strand, group) ->
                val allStrandSelected = group.isNotEmpty() && group.all { selected[it.id] == true }
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = c.surf2.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, c.line)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = allStrandSelected,
                                onCheckedChange = { checkAll ->
                                    group.forEach { selected[it.id] = checkAll }
                                }
                            )
                            Text(
                                text = "Strand: $strand",
                                color = c.ink,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = c.bg,
                                border = BorderStroke(1.dp, c.line)
                            ) {
                                Text(
                                    text = "${group.size} SUB-STRAND${if (group.size == 1) "" else "S"}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = c.mute,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        group.forEach { design ->
                            val key = schemeDesignKey(design.strand, design.subStrand)
                            val isChecked = selected[design.id] == true
                            val outcomesPreview = design.outcomes
                                .map { it.trim().removePrefix("•").trim() }
                                .filter { it.isNotBlank() }
                                .take(2)
                                .joinToString("; ")
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isChecked) c.teal.copy(alpha = 0.08f) else c.bg,
                                border = BorderStroke(1.dp, if (isChecked) c.teal.copy(alpha = 0.45f) else c.line)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                        Checkbox(checked = isChecked, onCheckedChange = { selected[design.id] = it })
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = design.subStrand,
                                                color = c.ink,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                            Text(
                                                text = "${design.suggestedLessons} lessons suggested" + when {
                                                    key in filledKeys -> " \u00B7 already in scheme"
                                                    key in blankRows -> " \u00B7 blank row will be repaired"
                                                    else -> ""
                                                },
                                                color = if (key in filledKeys) c.warn else c.mute,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        if (isChecked && key !in filledKeys && key !in blankRows) {
                                            ElimuDropdownField(
                                                label = "Lessons",
                                                selectedValue = countFor(design).toString(),
                                                options = (1..40).map { DropdownOption(it.toString(), it.toString()) },
                                                onSelect = {
                                                    fitToTermRequested = false
                                                    allocations[design.id] = it.toInt()
                                                },
                                                modifier = Modifier.width(88.dp)
                                            )
                                        }
                                    }
                                    if (outcomesPreview.isNotBlank()) {
                                        Text(
                                            text = outcomesPreview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.mute,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(start = 12.dp, end = 6.dp, bottom = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "${freeSlots.size} free slots \u2022 $needed lessons allocated \u2022 ${allSlots.size - freeSlots.size} occupied",
                color = if (needed > freeSlots.size) c.warn else c.teal,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 10.dp)
            )
            var previewOffset = 0
            newDesigns.forEach { design ->
                val slots = freeSlots.drop(previewOffset).take(countFor(design))
                previewOffset += countFor(design)
                if (slots.isNotEmpty()) Text(
                    "Preview \u00B7 ${design.subStrand}: ${slots.first().let { "W${it.week}/L${it.lesson}" }}–${slots.last().let { "W${it.week}/L${it.lesson}" }} (${slots.size} lessons)",
                    color = c.mute, style = MaterialTheme.typography.labelSmall
                )
            }
            Spacer(Modifier.height(8.dp))
            val canSave = schemeWorkerAccess && chosen.isNotEmpty() && calendarError.isBlank() && needed <= freeSlots.size && (newDesigns.isNotEmpty() || repairDesigns.isNotEmpty()) && !state.schemeLoading
            ElimuPrimaryButton(
                text = when {
                    state.schemeLoading -> "Generating on backend…"
                    !state.backendConnected -> "Connect backend to generate scheme"
                    "schemes" !in state.teacherServices -> "Scheme access not enabled"
                    else -> "Generate scheme on backend"
                },
                onClick = {
                    val selections = newDesigns.map { d ->
                        SchemeDesignSelection(d.id, d.strand, d.subStrand, countFor(d), isRepair = false)
                    } + repairDesigns.map { d ->
                        SchemeDesignSelection(d.id, d.strand, d.subStrand, 1, isRepair = true)
                    }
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
                    onGenerateSchemes(term, selections, rows, repairs, calendar, fitToTermRequested)
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth(),
                testTag = "generate_scheme_backend_btn"
            )
        }

        val classPlans = state.lessonPlans.filter { it.className == state.selectedClass && it.subject == subjectName }
        val classRecords = state.records.filter { it.className == state.selectedClass && it.subject == subjectName }
        val latestRecordFor: (SchemeEntry) -> com.example.data.RecordOfWorkEntry? = { entry ->
            classRecords.lastOrNull { r ->
                r.schemeId == entry.id || (r.weekNum == entry.weekNum && r.lesson == entry.lesson)
            }
        }
        val fullyCoveredCount = saved.count { entry ->
            latestRecordFor(entry)?.let { ElimuUtils.isFullyCoveredStatus(it.status) } == true
        }
        val partialCount = saved.count { entry ->
            latestRecordFor(entry)?.let { ElimuUtils.isPartiallyCoveredStatus(it.status) } == true
        }
        val carryOverCount = saved.count { entry ->
            latestRecordFor(entry)?.let { ElimuUtils.needsCarryOverStatus(it.status) } == true
        }
        val plannedCount = saved.count { entry ->
            classPlans.any { p -> p.schemeId == entry.id || (p.weekNum == entry.weekNum && p.lessonNum.toString() == entry.lesson) }
        }
        val printableTerm = term.replace(Regex("\\s+\\d{4}$"), "").uppercase()

        ElimuSectionTitle("3. Final scheme of work \u2022 ${state.selectedClass} \u2022 $subjectName \u2022 $term")

        if (saved.isNotEmpty()) {
            ElimuCard {
                Text(
                    text = "${grade.uppercase()} ${subjectName.uppercase()} SCHEMES OF WORK $printableTerm",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "SCHOOL NAME: ${state.schoolName.ifBlank { "ElimuTrack School" }}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = c.ink
                    )
                    Text(
                        text = "TEACHER'S NAME: ${state.user.orEmpty().ifBlank { "-" }}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = c.ink
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Coverage: $fullyCoveredCount/${saved.size} fully covered" +
                        (if (partialCount > 0) " \u2022 $partialCount partial" else "") +
                        (if (carryOverCount > partialCount) " \u2022 ${carryOverCount - partialCount} rescheduled/missed" else "") +
                        " \u2022 $plannedCount planned",
                    color = when {
                        carryOverCount > 0 -> c.warn
                        fullyCoveredCount > 0 -> c.ok
                        else -> c.teal
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                )
                state.pipelineStatus?.takeIf { it.total > 0 }?.let { ps ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Backend pipeline: ${ps.total} lessons \u2022 ${ps.planned} planned \u2022 ${ps.taught} taught \u2022 ${ps.approved} HOD approved" +
                            (if (ps.returned > 0) " \u2022 ${ps.returned} returned" else ""),
                        color = if (ps.returned > 0) c.warn else c.mute,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (state.backendConnected && plannedCount < saved.size) {
                    Spacer(Modifier.height(8.dp))
                    ElimuGhostButton(
                        text = "Auto-plan all missing (${saved.size - plannedCount})",
                        onClick = { onAutoPlanAll(saved, classPlans) },
                        isActive = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
                ElimuGhostButton(
                    text = "Open full teaching pipeline",
                    onClick = onOpenPipeline,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "schemes_open_pipeline_btn"
                )
            }

            ElimuSegmentedTabs(
                options = listOf("table" to "Table view", "cards" to "Cards & actions"),
                selectedKey = outputViewMode,
                onSelect = { outputViewMode = it }
            )

            ElimuGhostButton(
                text = "Print scheme (landscape PDF)",
                onClick = {
                    printScheme(
                        context,
                        schemePrintHtml(state.schoolName.ifBlank { "SCHOOL NAME" }, state.user.orEmpty().ifBlank { "TEACHER'S NAME" }, grade, subjectName, printableTerm, saved),
                        "${state.selectedClass}-${subjectName}-scheme"
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (saved.isEmpty()) {
            Text(
                text = if (state.backendConnected) {
                    "No backend scheme rows yet for ${state.selectedClass} \u00B7 $subjectName \u00B7 $term. Select strands above and tap \"Generate scheme on backend\"."
                } else {
                    "Connect to the school backend to load your finalized Schemes of Work."
                },
                color = c.mute,
                style = MaterialTheme.typography.bodySmall
            )
        } else if (outputViewMode == "table") {
            BackendSchemeTable(
                rows = saved,
                classPlans = classPlans,
                classRecords = classRecords,
                busySchemeId = state.pipelineBusySchemeId,
                backendConnected = state.backendConnected,
                onAutoPlanScheme = onAutoPlanScheme,
                onMarkSchemeTaught = onMarkSchemeTaught,
                onPlanFromScheme = onPlanFromScheme,
                onRecordFromScheme = onRecordFromScheme
            )
        } else {
            saved.forEach { entry ->
                val recMatch = latestRecordFor(entry)
                val planMatch = classPlans.firstOrNull { p ->
                    p.schemeId == entry.id || (p.weekNum == entry.weekNum && p.lessonNum.toString() == entry.lesson)
                }
                val statusLabel = when {
                    recMatch != null -> recMatch.status
                    planMatch != null -> "Planned"
                    else -> "Pending"
                }
                val needsFollowUp = recMatch != null && ElimuUtils.needsCarryOverStatus(recMatch.status)
                ElimuAccordionCard(
                    title = "Week ${entry.weekNum} \u00B7 Lesson ${entry.lesson.ifBlank { "1" }} \u00B7 ${entry.subStrand.ifBlank { "Untitled" }}",
                    subtitle = if (needsFollowUp) "Status: $statusLabel \u2022 Needs carry-over" else "Status: $statusLabel",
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
                    if (state.backendConnected) {
                        val rowBusy = state.pipelineBusySchemeId == entry.id
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ElimuPrimaryButton(
                                text = if (rowBusy) "Working…" else "Auto plan",
                                onClick = { onAutoPlanScheme(entry) },
                                enabled = !rowBusy,
                                modifier = Modifier.weight(1f)
                            )
                            ElimuGhostButton(
                                text = if (rowBusy) "Working…" else "Mark taught",
                                onClick = { onMarkSchemeTaught(entry) },
                                isActive = recMatch == null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ElimuGhostButton(
                            text = if (needsFollowUp) "Carry over plan" else "Edit plan",
                            onClick = { onPlanFromScheme(entry) },
                            modifier = Modifier.weight(1f),
                            isActive = needsFollowUp
                        )
                        ElimuGhostButton("Record details", { onRecordFromScheme(entry) }, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    ElimuGhostButton("Delete from backend", { onDeleteScheme(entry.id) }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        Spacer(Modifier.height(18.dp))
    }

    if (showConnectDialog) {
        ConnectBackendDialog(
            isSigningIn = state.isSigningIn,
            errorMessage = state.loginError,
            onDismiss = { showConnectDialog = false },
            onConnect = onConnectBackend
        )
    }
}

@Composable
private fun BackendSchemeTable(
    rows: List<SchemeEntry>,
    classPlans: List<com.example.data.LessonPlanEntry>,
    classRecords: List<com.example.data.RecordOfWorkEntry>,
    busySchemeId: String?,
    backendConnected: Boolean,
    onAutoPlanScheme: (SchemeEntry) -> Unit,
    onMarkSchemeTaught: (SchemeEntry) -> Unit,
    onPlanFromScheme: (SchemeEntry) -> Unit,
    onRecordFromScheme: (SchemeEntry) -> Unit
) {
    val c = ElimuTheme.colors
    val hScroll = rememberScrollState()
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.surf,
        border = BorderStroke(1.dp, c.line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.horizontalScroll(hScroll)) {
            Row(
                modifier = Modifier
                    .background(c.surf2)
                    .height(IntrinsicSize.Min)
            ) {
                SchemeHeaderCell("WK", 46.dp)
                SchemeHeaderCell("LSN", 48.dp)
                SchemeHeaderCell("STRAND", 120.dp)
                SchemeHeaderCell("SUB-STRAND", 130.dp)
                SchemeHeaderCell("SPECIFIC LEARNING OUTCOME", 230.dp)
                SchemeHeaderCell("LEARNING EXPERIENCES", 250.dp)
                SchemeHeaderCell("KEY INQUIRY QUESTION", 170.dp)
                SchemeHeaderCell("RESOURCES", 140.dp)
                SchemeHeaderCell("ASSESSMENT", 140.dp)
                SchemeHeaderCell("REFL.", 130.dp)
                SchemeHeaderCell("USE FOR", 150.dp)
            }
            HorizontalDivider(color = c.line)
            rows.forEach { entry ->
                val recMatch = classRecords.lastOrNull { r ->
                    r.schemeId == entry.id || (r.weekNum == entry.weekNum && r.lesson == entry.lesson)
                }
                val planMatch = classPlans.firstOrNull { p ->
                    p.schemeId == entry.id || (p.weekNum == entry.weekNum && p.lessonNum.toString() == entry.lesson)
                }
                val reflectionOrStatus = entry.remarks.ifBlank {
                    when {
                        recMatch != null -> recMatch.status
                        planMatch != null -> "Planned"
                        else -> "-"
                    }
                }
                Row(
                    modifier = Modifier
                        .background(c.bg)
                        .height(IntrinsicSize.Min)
                ) {
                    SchemeBodyCell(entry.weekNum.toString(), 46.dp, bold = true)
                    SchemeBodyCell(entry.lesson.ifBlank { "1" }, 48.dp)
                    SchemeBodyCell(entry.strand, 120.dp)
                    SchemeBodyCell(entry.subStrand, 130.dp, bold = true)
                    SchemeBodyCell(entry.outcomes, 230.dp)
                    SchemeBodyCell(entry.experiences, 250.dp)
                    SchemeBodyCell(entry.kiq, 170.dp)
                    SchemeBodyCell(entry.resources.ifBlank { "-" }, 140.dp)
                    SchemeBodyCell(entry.assessment.ifBlank { "-" }, 140.dp)
                    SchemeBodyCell(reflectionOrStatus, 130.dp)
                    Column(
                        modifier = Modifier
                            .width(156.dp)
                            .fillMaxHeight()
                            .border(0.5.dp, c.line)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val rowBusy = busySchemeId == entry.id
                        if (backendConnected) {
                            ElimuGhostButton(
                                text = if (rowBusy) "Working…" else "Auto plan",
                                onClick = { if (!rowBusy) onAutoPlanScheme(entry) },
                                isActive = planMatch == null,
                                modifier = Modifier.fillMaxWidth()
                            )
                            ElimuGhostButton(
                                text = if (rowBusy) "Working…" else "Mark taught",
                                onClick = { if (!rowBusy) onMarkSchemeTaught(entry) },
                                isActive = recMatch == null,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        ElimuGhostButton(
                            text = "Edit plan",
                            onClick = { onPlanFromScheme(entry) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        ElimuGhostButton(
                            text = "Record work",
                            onClick = { onRecordFromScheme(entry) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                HorizontalDivider(color = c.line)
            }
        }
    }
}

@Composable
private fun SchemeHeaderCell(text: String, width: Dp) {
    val c = ElimuTheme.colors
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .border(0.5.dp, c.line)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.TopStart
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = c.ink
        )
    }
}

@Composable
private fun SchemeBodyCell(text: String, width: Dp, bold: Boolean = false) {
    val c = ElimuTheme.colors
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .border(0.5.dp, c.line)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        contentAlignment = Alignment.TopStart
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = c.ink
        )
    }
}

@Composable
fun ConnectBackendDialog(
    isSigningIn: Boolean,
    errorMessage: String,
    onDismiss: () -> Unit,
    onConnect: (String, String, String, String) -> Unit
) {
    val c = ElimuTheme.colors
    var schoolCode by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surf,
        title = { Text("Sign in to ElimuTrack", color = c.ink, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Sign in with your school code, email or username, and password so Schemes of Work are generated and synced with the backend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute
                )
                ElimuTextField(
                    value = schoolCode,
                    onValueChange = { schoolCode = it },
                    label = "School code",
                    placeholder = "e.g. ELMT-XXXX",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false)
                )
                ElimuTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = "Email or username",
                    placeholder = "teacher@school.ac.ke",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false)
                )
                ElimuTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Password",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                if (errorMessage.isNotBlank()) {
                    Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = c.bad)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSigningIn,
                onClick = { onConnect("", schoolCode, username, password) }
            ) {
                Text(if (isSigningIn) "Connecting…" else "Connect", color = c.teal, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.mute)
            }
        }
    )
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
