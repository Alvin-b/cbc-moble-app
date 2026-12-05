package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AttendanceStatus
import com.example.data.CurriculumData
import com.example.data.CurriculumItem
import com.example.data.EvidenceItem
import com.example.data.ElimuBackendClient
import com.example.data.ElimuRepository
import com.example.data.ElimuUtils
import com.example.data.LessonPlanEntry
import com.example.data.ObservationItem
import com.example.data.PersistedAppState
import com.example.data.PlanFormState
import com.example.data.RecordFormState
import com.example.data.RecordOfWorkEntry
import com.example.data.SchemeEntry
import com.example.data.SchemeFormState
import com.example.data.TimetableEntry
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class AttendanceCounts(
    val present: Int,
    val absent: Int,
    val unmarked: Int
)

data class ReportCardSummary(
    val subjectRows: List<Pair<String, Int?>>,
    val average: Int?,
    val overallLevel: String,
    val presentDays: Int,
    val recordedDays: Int,
    val attendancePercent: Int
)

data class ElimuUiState(
    val isLoaded: Boolean = false,
    val user: String? = null,
    val backendUrl: String = "",
    val backendConnected: Boolean = false,
    val selectedClass: String = "Grade 7 Eta",
    val selectedSubjectCode: String = CurriculumData.subjects.first().code,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val attendance: Map<String, AttendanceStatus> = emptyMap(),
    val marks: Map<String, Int?> = emptyMap(),
    val observations: List<ObservationItem> = emptyList(),
    val evidence: List<EvidenceItem> = emptyList(),
    val schemes: List<SchemeEntry> = emptyList(),
    val lessonPlans: List<LessonPlanEntry> = emptyList(),
    val records: List<RecordOfWorkEntry> = emptyList(),
    val timetable: List<TimetableEntry> = emptyList(),
    val reportComments: Map<String, String> = emptyMap(),
    val registerMode: String = "take", // "take" | "view"
    val viewMode: String = "day", // "day" | "week"
    val viewDateIso: String = ElimuUtils.todayIso(),
    val viewWeekIso: String = ElimuUtils.isoDate(ElimuUtils.mondayOf(java.util.Calendar.getInstance()).time),
    val schemeForm: SchemeFormState = SchemeFormState(),
    val planForm: PlanFormState = PlanFormState(date = ElimuUtils.todayIso()),
    val recordForm: RecordFormState = RecordFormState(date = ElimuUtils.todayIso(), status = "Taught"),
    val loginError: String = "",
    val toastMessage: String? = null
)

class ElimuViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ElimuRepository(application.applicationContext)
    private var backend: ElimuBackendClient? = null
    private var sessionToken: String? = null

    private val _uiState = MutableStateFlow(ElimuUiState())
    val uiState: StateFlow<ElimuUiState> = _uiState.asStateFlow()

    private var toastJob: Job? = null

    init {
        viewModelScope.launch {
            val loaded = repository.loadState()
            val defaultSubj = defaultCurriculumSubject(loaded.selectedClass)
            _uiState.update {
                it.copy(
                    isLoaded = true,
                    user = loaded.user,
                    backendUrl = loaded.backendUrl,
                    backendConnected = loaded.backendToken != null && loaded.backendUrl.isNotBlank(),
                    selectedClass = loaded.selectedClass,
                    selectedSubjectCode = loaded.selectedSubjectCode,
                    themeMode = loaded.themeMode,
                    attendance = loaded.attendance,
                    marks = loaded.marks,
                    observations = loaded.observations,
                    evidence = loaded.evidence,
                    schemes = loaded.schemes,
                    lessonPlans = loaded.lessonPlans,
                    records = loaded.records,
                    timetable = loaded.timetable,
                    reportComments = loaded.reportComments,
                    schemeForm = SchemeFormState(subj = defaultSubj),
                    planForm = PlanFormState(subj = defaultSubj, date = ElimuUtils.todayIso()),
                    recordForm = RecordFormState(
                        subj = defaultSubj,
                        date = ElimuUtils.todayIso(),
                        status = "Taught"
                    )
                )
            }
            // Testing stage: do not restore or activate backend credentials.
            sessionToken = null
            backend = null
        }
    }

    private fun persistCurrentState() {
        val s = _uiState.value
        if (!s.isLoaded) return
        val persisted = PersistedAppState(
            user = s.user,
            backendUrl = s.backendUrl,
            backendToken = null,
            selectedClass = s.selectedClass,
            selectedSubjectCode = s.selectedSubjectCode,
            themeMode = s.themeMode,
            attendance = s.attendance,
            marks = s.marks,
            observations = s.observations,
            evidence = s.evidence,
            schemes = s.schemes,
            lessonPlans = s.lessonPlans,
            records = s.records,
            timetable = s.timetable,
            reportComments = s.reportComments
        )
        viewModelScope.launch {
            repository.saveState(persisted)
        }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(1800)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    fun login(username: String, password: String, backendUrl: String = _uiState.value.backendUrl): Boolean {
        val trimmed = username.trim()
        if (trimmed.isEmpty() || password.isEmpty()) {
            _uiState.update { it.copy(loginError = "Enter your username and password.") }
            return false
        }
        // Testing stage: authentication is intentionally local-only. Backend
        // credentials and session tokens will be enabled in a later phase.
        val formatted = trimmed.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        _uiState.update { it.copy(user = formatted, loginError = "", backendConnected = false) }
        persistCurrentState()
        return true
    }

    fun logout() {
        sessionToken = null
        backend = null
        _uiState.update { it.copy(user = null, loginError = "", backendConnected = false) }
        persistCurrentState()
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        persistCurrentState()
    }

    fun selectClass(className: String) {
        if (className !in CurriculumData.learnersByClass) return
        val defaultSubj = defaultCurriculumSubject(className)
        _uiState.update {
            it.copy(
                selectedClass = className,
                schemeForm = SchemeFormState(subj = defaultSubj),
                planForm = PlanFormState(subj = defaultSubj, date = ElimuUtils.todayIso()),
                recordForm = RecordFormState(subj = defaultSubj, date = ElimuUtils.todayIso(), status = "Taught")
            )
        }
        persistCurrentState()
        refreshRemoteSchemes()
    }

    fun selectSubjectCode(code: String) {
        _uiState.update { it.copy(selectedSubjectCode = code) }
        persistCurrentState()
    }

    fun updateTimetableEntry(day: String, period: Int, subject: String) {
        _uiState.update { current ->
            val cls = current.selectedClass
            val exists = current.timetable.any { it.className == cls && it.day == day && it.period == period }
            val updatedList = if (exists) {
                current.timetable.map { entry ->
                    if (entry.className == cls && entry.day == day && entry.period == period) {
                        entry.copy(subject = subject.trim())
                    } else {
                        entry
                    }
                }
            } else {
                val colTime = CurriculumData.timetableColumnsFor(cls)
                    .firstOrNull { it.period == period }?.timeRange.orEmpty()
                current.timetable + TimetableEntry(
                    className = cls,
                    day = day,
                    period = period,
                    time = colTime,
                    subject = subject.trim()
                )
            }
            current.copy(timetable = updatedList)
        }
        persistCurrentState()
    }

    fun notifyTimetableSaved() {
        persistCurrentState()
        showToast("Timetable saved for ${_uiState.value.selectedClass}")
    }

    fun resetTimetableForSelectedClass() {
        val cls = _uiState.value.selectedClass
        val freshForClass = CurriculumData.seedEditableTimetable().filter { it.className == cls }
        _uiState.update { current ->
            current.copy(
                timetable = current.timetable.filterNot { it.className == cls } + freshForClass
            )
        }
        persistCurrentState()
        showToast("Reset $cls timetable to default")
    }

    // --- Register ---
    fun setRegisterMode(mode: String) {
        _uiState.update { it.copy(registerMode = mode) }
    }

    fun setViewMode(mode: String) {
        _uiState.update { it.copy(viewMode = mode) }
    }

    fun setViewDateIso(dateIso: String) {
        _uiState.update { it.copy(viewDateIso = dateIso.ifBlank { ElimuUtils.todayIso() }) }
    }

    fun setViewWeekIso(weekIso: String) {
        _uiState.update { it.copy(viewWeekIso = weekIso) }
    }

    fun markAttendance(learnerIndex: Int, status: AttendanceStatus) {
        val today = ElimuUtils.todayIso()
        val cls = _uiState.value.selectedClass
        val updated = _uiState.value.attendance.toMutableMap()
        updated[ElimuUtils.attKey(today, cls, learnerIndex)] = status
        _uiState.update { it.copy(attendance = updated) }
        persistCurrentState()
        if (countsFor(today, cls, updated).unmarked == 0) {
            showToast("All learners marked. Tap Save and view.")
        }
    }

    fun markAllPresent() {
        val today = ElimuUtils.todayIso()
        val cls = _uiState.value.selectedClass
        val learners = CurriculumData.learnersByClass[cls].orEmpty()
        val updated = _uiState.value.attendance.toMutableMap()
        learners.indices.forEach { idx ->
            updated[ElimuUtils.attKey(today, cls, idx)] = AttendanceStatus.PRESENT
        }
        _uiState.update { it.copy(attendance = updated) }
        persistCurrentState()
    }

    fun saveAttendance(): Boolean {
        val today = ElimuUtils.todayIso()
        val s = _uiState.value
        val c = countsFor(today, s.selectedClass, s.attendance)
        if (c.unmarked > 0) {
            showToast("${c.unmarked} learner${if (c.unmarked > 1) "s" else ""} not marked yet")
            return false
        }
        _uiState.update {
            it.copy(
                registerMode = "view",
                viewMode = "day",
                viewDateIso = today
            )
        }
        persistCurrentState()
        showToast("Register saved: ${c.present} present, ${c.absent} absent")
        return true
    }

    fun countsFor(
        dateIso: String = ElimuUtils.todayIso(),
        className: String = _uiState.value.selectedClass,
        attMap: Map<String, AttendanceStatus> = _uiState.value.attendance
    ): AttendanceCounts {
        val learners = CurriculumData.learnersByClass[className].orEmpty()
        var p = 0
        var a = 0
        var n = 0
        learners.indices.forEach { i ->
            when (attMap[ElimuUtils.attKey(dateIso, className, i)]) {
                AttendanceStatus.PRESENT -> p++
                AttendanceStatus.ABSENT -> a++
                null -> n++
            }
        }
        return AttendanceCounts(p, a, n)
    }

    // --- Marks ---
    fun updateScore(learnerIndex: Int, rawInput: String) {
        val s = _uiState.value
        val parsed = if (rawInput.isBlank()) {
            null
        } else {
            rawInput.toIntOrNull()?.coerceIn(0, 100) ?: return
        }
        val updated = s.marks.toMutableMap()
        updated[ElimuUtils.markKey(s.selectedClass, learnerIndex, s.selectedSubjectCode)] = parsed
        _uiState.update { it.copy(marks = updated) }
        persistCurrentState()
    }

    fun saveMarks() {
        val s = _uiState.value
        val learners = CurriculumData.learnersByClass[s.selectedClass].orEmpty()
        val count = learners.indices.count { i ->
            s.marks[ElimuUtils.markKey(s.selectedClass, i, s.selectedSubjectCode)] != null
        }
        persistCurrentState()
        showToast("Marks saved for $count learners")
    }

    // --- Observations ---
    fun addObservation(learnerIndex: Int, note: String): Boolean {
        val trimmed = note.trim()
        if (trimmed.isEmpty()) {
            showToast("Write a note first")
            return false
        }
        val cls = _uiState.value.selectedClass
        val learnerName = CurriculumData.learnersByClass[cls]?.getOrNull(learnerIndex) ?: return false
        val item = ObservationItem(
            id = UUID.randomUUID().toString(),
            className = cls,
            learnerName = learnerName,
            note = trimmed,
            dateDisplay = ElimuUtils.todayDisplay()
        )
        _uiState.update { it.copy(observations = listOf(item) + it.observations) }
        persistCurrentState()
        showToast("Observation saved")
        return true
    }

    fun addEvidence(
        learnerIndex: Int,
        learningArea: String,
        activity: String,
        tool: String,
        competency: String,
        value: String,
        level: String,
        evidence: String,
        feedback: String,
        reflection: String,
        nextStep: String
    ): Boolean {
        val cls = _uiState.value.selectedClass
        val learnerName = CurriculumData.learnersByClass[cls]?.getOrNull(learnerIndex) ?: return false
        if (activity.trim().isEmpty() || evidence.trim().isEmpty()) {
            showToast("Add an activity and evidence first")
            return false
        }
        val item = EvidenceItem(
            id = UUID.randomUUID().toString(),
            className = cls,
            learnerName = learnerName,
            learningArea = learningArea.trim(),
            activity = activity.trim(),
            tool = tool.trim(),
            competency = competency.trim(),
            value = value.trim(),
            level = level.trim(),
            evidence = evidence.trim(),
            feedback = feedback.trim(),
            reflection = reflection.trim(),
            nextStep = nextStep.trim(),
            date = ElimuUtils.todayIso()
        )
        _uiState.update { it.copy(evidence = listOf(item) + it.evidence) }
        persistCurrentState()
        showToast("Evidence saved offline")
        return true
    }

    // --- Schemes of Work ---
    fun updateSchemeForm(transform: (SchemeFormState) -> SchemeFormState) {
        _uiState.update { it.copy(schemeForm = transform(it.schemeForm)) }
    }

    fun selectSchemeSubject(subj: String) {
        _uiState.update {
            it.copy(schemeForm = SchemeFormState(subj = subj))
        }
        refreshRemoteSchemes()
    }

    fun pickSchemeCurriculum(cidStr: String) {
        val cid = cidStr.toIntOrNull()
        val item = CurriculumData.curriculum.firstOrNull { it.id == cid }
        if (item == null) {
            updateSchemeForm { it.copy(cid = "") }
            return
        }
        updateSchemeForm {
            it.copy(
                cid = cidStr,
                strand = "${item.strandNo} ${item.strand}",
                sub = "${item.subStrandNo} ${item.subStrand}",
                outcomes = item.outcomes.mapIndexed { i, x -> "${('a' + i)}) $x" }.joinToString("\n"),
                experiences = item.experiences.joinToString("\n") { e -> "\u2022 $e" },
                kiq = item.kiq
            )
        }
    }

    fun addScheme() {
        val s = _uiState.value
        val f = s.schemeForm
        if (f.sub.isBlank() && f.outcomes.isBlank()) {
            showToast("Add a sub-strand or outcomes first")
            return
        }
        val subj = f.subj.ifBlank { defaultCurriculumSubject(s.selectedClass) }
        val wk = f.week.ifBlank { "Week 1" }
        val wn = wk.removePrefix("Week ").toIntOrNull() ?: 1
        val entry = SchemeEntry(
            id = UUID.randomUUID().toString(),
            className = s.selectedClass,
            subject = subj,
            week = wk,
            weekNum = wn,
            lesson = f.lesson.trim(),
            strand = f.strand.trim(),
            subStrand = f.sub.trim(),
            outcomes = f.outcomes.trim(),
            experiences = f.experiences.trim(),
            kiq = f.kiq.trim(),
            resources = f.resources.trim(),
            assessment = f.assessment.trim(),
            curriculumId = f.cid.toIntOrNull()
        )
        _uiState.update {
            it.copy(
                schemes = it.schemes + entry,
                schemeForm = SchemeFormState(subj = subj)
            )
        }
        persistCurrentState()
        val client = backend
        if (client != null && _uiState.value.backendConnected) {
            viewModelScope.launch {
                runCatching {
                    val subjectId = CurriculumData.subjects.firstOrNull { it.name == subj }?.code ?: subj
                    client.saveScheme(s.selectedClass, subjectId, "Term 3", entry)
                }.onSuccess { showToast("Saved to school scheme of work") }
                    .onFailure { showToast("Saved offline; sync failed: ${it.message}") }
            }
        } else {
            showToast("Added offline — connect to sync")
        }
    }

    fun generateSchemes(selectedIds: Set<Int>, lessonsPerWeek: Int, startWeek: Int, teachingWeeks: Int, breakWeeks: Int) {
        val s = _uiState.value
        val subject = s.schemeForm.subj.ifBlank { defaultCurriculumSubject(s.selectedClass) }
        val grade = ElimuUtils.gradeOf(s.selectedClass)
        val selected = CurriculumData.curriculumFor(grade, subject)
            .filter { it.id in selectedIds }
            .sortedWith(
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
        if (selected.isEmpty()) {
            showToast("Select at least one strand or sub-strand first")
            return
        }
        val existing = s.schemes.filter { it.className == s.selectedClass && it.subject == subject }
        val existingKeys = existing.map { "${it.strand}::${it.subStrand}" }.toSet()
        val candidates = selected.filterNot { "${it.strand}::${it.subStrand}" in existingKeys }
        if (candidates.isEmpty()) {
            showToast("The selected sub-strands are already in this scheme")
            return
        }
        val availableLessons = (teachingWeeks - breakWeeks).coerceAtLeast(0) * lessonsPerWeek.coerceIn(1, 6)
        val requestedLessons = candidates.sumOf { (it.lessons ?: 1).coerceIn(1, 20) }
        if (requestedLessons > availableLessons) {
            showToast("The selected content needs $requestedLessons lessons, but only $availableLessons fit in the teaching period")
            return
        }
        val usedSlots = existing.map { it.weekNum to (it.lesson.toIntOrNull() ?: 1) }.toMutableSet()
        val firstWeek = startWeek.coerceIn(1, 40)
        val lastWeek = (startWeek + (teachingWeeks - breakWeeks).coerceAtLeast(0) - 1).coerceAtMost(40)
        val lessonSlots = buildList {
            for (slotWeek in firstWeek..lastWeek) {
                for (slotLesson in 1..lessonsPerWeek.coerceIn(1, 6)) {
                    if ((slotWeek to slotLesson) !in usedSlots) add(slotWeek to slotLesson)
                }
            }
        }
        if (requestedLessons > lessonSlots.size) {
            showToast("The selected content needs $requestedLessons free lessons, but only ${lessonSlots.size} are available")
            return
        }
        val generated = mutableListOf<SchemeEntry>()
        var slotIndex = 0
        candidates.forEach { item ->
            repeat((item.lessons ?: 1).coerceIn(1, 20)) {
                val (slotWeek, slotLesson) = lessonSlots[slotIndex++]
                generated += SchemeEntry(
                    id = UUID.randomUUID().toString(), className = s.selectedClass, subject = subject,
                    week = "Week $slotWeek", weekNum = slotWeek, lesson = slotLesson.toString(),
                    strand = "${item.strandNo} ${item.strand}",
                    subStrand = "${item.subStrandNo} ${item.subStrand}",
                    outcomes = item.outcomes.mapIndexed { i, value -> "${('a' + i)}) $value" }.joinToString("\n"),
                    experiences = item.experiences.joinToString("\n") { "• $it" },
                    kiq = item.kiq, resources = "", assessment = "", curriculumId = item.id
                )
            }
        }
        if (generated.isEmpty()) {
            showToast("No free weeks left from the selected start week")
            return
        }
        _uiState.update { it.copy(schemes = it.schemes + generated) }
        persistCurrentState()
        showToast("${generated.size} lesson${if (generated.size == 1) "" else "s"} added")
    }

    private fun refreshRemoteSchemes() {
        val client = backend ?: return
        val s = _uiState.value
        val subject = CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.name == s.schemeForm.subj }
            ?: CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.code == s.selectedSubjectCode }
            ?: return
        viewModelScope.launch {
            runCatching { client.listSchemes(s.selectedClass, subject.code, "Term 3") }
                .onSuccess { remote ->
                    val retained = _uiState.value.schemes.filterNot {
                        it.className == s.selectedClass && it.subject == subject.name
                    }
                    _uiState.update {
                        it.copy(
                            schemes = retained + remote.map { item -> item.copy(subject = subject.name) },
                            backendConnected = true
                        )
                    }
                    persistCurrentState()
                }
                .onFailure { _uiState.update { it.copy(backendConnected = false) } }
        }
    }

    fun deleteScheme(id: String) {
        _uiState.update { it.copy(schemes = it.schemes.filterNot { item -> item.id == id }) }
        persistCurrentState()
    }

    fun preparePlanFromScheme(scheme: SchemeEntry) {
        val curr = scheme.curriculumId?.let { id -> CurriculumData.curriculum.firstOrNull { it.id == id } }
        _uiState.update {
            it.copy(
                planForm = PlanFormState(
                    subj = scheme.subject,
                    from = scheme.id,
                    date = ElimuUtils.todayIso(),
                    schemeId = scheme.id,
                    term = "Term 3",
                    weekNum = scheme.weekNum,
                    lessonNum = scheme.lesson.toIntOrNull() ?: 1,
                    strand = scheme.strand,
                    sub = scheme.subStrand,
                    outcomes = scheme.outcomes,
                    kiq = scheme.kiq,
                    resources = scheme.resources,
                    assess = scheme.assessment,
                    comps = curr?.competencies.orEmpty(),
                    values = curr?.values.orEmpty(),
                    pcis = curr?.pcis.orEmpty()
                )
            )
        }
    }

    // --- Lesson Plans ---
    fun updatePlanForm(transform: (PlanFormState) -> PlanFormState) {
        _uiState.update { it.copy(planForm = transform(it.planForm)) }
    }

    fun selectPlanSubject(subj: String) {
        _uiState.update {
            it.copy(
                planForm = PlanFormState(
                    subj = subj,
                    date = it.planForm.date.ifBlank { ElimuUtils.todayIso() }
                )
            )
        }
    }

    fun pickPlanFromSchemeId(schemeId: String) {
        val scheme = _uiState.value.schemes.firstOrNull { it.id == schemeId }
        if (scheme == null) {
            updatePlanForm { it.copy(from = "") }
            return
        }
        preparePlanFromScheme(scheme)
    }

    fun pickPlanCurriculum(cidStr: String) {
        val cid = cidStr.toIntOrNull()
        val item = CurriculumData.curriculum.firstOrNull { it.id == cid }
        if (item == null) {
            updatePlanForm { it.copy(cid = "") }
            return
        }
        updatePlanForm {
            it.copy(
                cid = cidStr,
                strand = "${item.strandNo} ${item.strand}",
                sub = "${item.subStrandNo} ${item.subStrand}",
                outcomes = item.outcomes.mapIndexed { i, x -> "${('a' + i)}) $x" }.joinToString("\n"),
                kiq = item.kiq,
                comps = item.competencies,
                values = item.values,
                pcis = item.pcis
            )
        }
    }

    fun addLessonPlan() {
        val s = _uiState.value
        val f = s.planForm
        if (f.sub.isBlank() && f.outcomes.isBlank()) {
            showToast("Add a sub-strand or outcomes first")
            return
        }
        val subj = f.subj.ifBlank { defaultCurriculumSubject(s.selectedClass) }
        val entry = LessonPlanEntry(
            id = UUID.randomUUID().toString(),
            className = s.selectedClass,
            subject = subj,
            date = f.date.ifBlank { ElimuUtils.todayIso() },
            time = f.time.trim(),
            boys = f.boys.trim(),
            girls = f.girls.trim(),
            strand = f.strand.trim(),
            subStrand = f.sub.trim(),
            outcomes = f.outcomes.trim(),
            kiq = f.kiq.trim(),
            competencies = f.comps.trim(),
            values = f.values.trim(),
            pcis = f.pcis.trim(),
            resources = f.resources.trim(),
            organisation = f.org.trim(),
            introduction = f.intro.trim(),
            development = f.dev.trim(),
            conclusion = f.concl.trim(),
            summary = f.summary.trim(),
            extendedActivities = f.ext.trim(),
            assessment = f.assess.trim(),
            reflection = f.reflect.trim(),
            schemeId = f.from,
            term = "Term 3",
            weekNum = f.weekNum,
            lessonNum = f.lessonNum
        )
        _uiState.update {
            it.copy(
                lessonPlans = listOf(entry) + it.lessonPlans,
                planForm = PlanFormState(subj = subj, date = ElimuUtils.todayIso())
            )
        }
        persistCurrentState()
        showToast("Lesson plan saved")
    }

    fun deleteLessonPlan(id: String) {
        _uiState.update { it.copy(lessonPlans = it.lessonPlans.filterNot { item -> item.id == id }) }
        persistCurrentState()
    }

    fun prepareRecordFromPlan(plan: LessonPlanEntry) {
        val strandJoined = if (plan.strand.isNotBlank()) "${plan.strand} \u203A ${plan.subStrand}" else plan.subStrand
        _uiState.update {
            it.copy(
                recordForm = RecordFormState(
                    subj = plan.subject,
                    from = plan.id,
                    week = "Week 1",
                    date = ElimuUtils.todayIso(),
                    status = "Taught",
                    schemeId = plan.schemeId,
                    lessonPlanId = plan.id,
                    topic = plan.subStrand.ifBlank { plan.strand },
                    subStrand = plan.subStrand,
                    weekNum = plan.weekNum,
                    lesson = plan.lessonNum.toString(),
                    strand = strandJoined,
                    work = if (plan.subStrand.isNotBlank()) "Covered ${plan.subStrand}." else "",
                    reflect = plan.reflection
                )
            )
        }
    }

    // --- Records of Work ---
    fun updateRecordForm(transform: (RecordFormState) -> RecordFormState) {
        _uiState.update { it.copy(recordForm = transform(it.recordForm)) }
    }

    fun selectRecordSubject(subj: String) {
        _uiState.update {
            it.copy(
                recordForm = RecordFormState(
                    subj = subj,
                    date = it.recordForm.date.ifBlank { ElimuUtils.todayIso() },
                    status = "Taught"
                )
            )
        }
    }

    fun pickRecordFromPlanId(planId: String) {
        val plan = _uiState.value.lessonPlans.firstOrNull { it.id == planId }
        if (plan == null) {
            updateRecordForm { it.copy(from = "") }
            return
        }
        prepareRecordFromPlan(plan)
    }

    fun addRecord() {
        val s = _uiState.value
        val f = s.recordForm
        if (f.work.isBlank() && f.reflect.isBlank()) {
            showToast("Write the work done or a reason first")
            return
        }
        val subj = f.subj.ifBlank { defaultCurriculumSubject(s.selectedClass) }
        val wk = f.week.ifBlank { "Week 1" }
        val wn = wk.removePrefix("Week ").toIntOrNull() ?: 1
        val entry = RecordOfWorkEntry(
            id = UUID.randomUUID().toString(),
            className = s.selectedClass,
            subject = subj,
            week = wk,
            weekNum = wn,
            date = f.date.ifBlank { ElimuUtils.todayIso() },
            lesson = f.lesson.trim(),
            status = f.status.ifBlank { "Taught" },
            strand = f.strand.trim(),
            work = f.work.trim(),
            reflect = f.reflect.trim(),
            signed = "",
            schemeId = f.schemeId,
            lessonPlanId = f.lessonPlanId,
            topic = f.topic.ifBlank { f.subStrand.ifBlank { f.work } },
            subStrand = f.subStrand,
            classSize = f.classSize,
            absences = f.absences,
            homework = f.homework
        )
        _uiState.update {
            it.copy(
                records = it.records + entry,
                recordForm = RecordFormState(subj = subj, date = ElimuUtils.todayIso(), status = "Taught")
            )
        }
        persistCurrentState()
        showToast("Record saved")
    }

    fun signRecord(id: String) {
        val user = _uiState.value.user ?: "Teacher"
        val stamp = "$user, ${ElimuUtils.todayDisplay()}"
        _uiState.update { state ->
            state.copy(
                records = state.records.map { item ->
                    if (item.id == id) item.copy(signed = stamp) else item
                }
            )
        }
        persistCurrentState()
    }

    fun deleteRecord(id: String) {
        _uiState.update { it.copy(records = it.records.filterNot { item -> item.id == id }) }
        persistCurrentState()
    }

    // --- Report Cards ---
    fun reportCardSummary(learnerIndex: Int): ReportCardSummary {
        val s = _uiState.value
        val cls = s.selectedClass
        var total = 0
        var count = 0
        val rows = CurriculumData.subjects.map { sj ->
            val score = s.marks[ElimuUtils.markKey(cls, learnerIndex, sj.code)]
            if (score != null) {
                total += score
                count++
            }
            sj.name to score
        }
        val avg = if (count > 0) Math.round(total.toFloat() / count) else null
        val suffix = "|$cls|$learnerIndex"
        var presentDays = 0
        var recordedDays = 0
        s.attendance.forEach { (k, v) ->
            if (k.endsWith(suffix)) {
                recordedDays++
                if (v == AttendanceStatus.PRESENT) presentDays++
            }
        }
        val pct = if (recordedDays > 0) Math.round(presentDays.toFloat() / recordedDays * 100f) else 0
        return ReportCardSummary(
            subjectRows = rows,
            average = avg,
            overallLevel = ElimuUtils.performanceLevel(avg),
            presentDays = presentDays,
            recordedDays = recordedDays,
            attendancePercent = pct
        )
    }

    fun saveReportComment(learnerIndex: Int, comment: String) {
        val cls = _uiState.value.selectedClass
        val updated = _uiState.value.reportComments.toMutableMap()
        updated[ElimuUtils.learnerKey(cls, learnerIndex)] = comment
        _uiState.update { it.copy(reportComments = updated) }
        persistCurrentState()
        showToast("Comment saved")
    }

    private fun defaultCurriculumSubject(className: String): String {
        val grade = ElimuUtils.gradeOf(className)
        val hit = CurriculumData.subjectsForClass(className).firstOrNull {
            CurriculumData.curriculumFor(grade, it.name).isNotEmpty()
        }
        return hit?.name ?: CurriculumData.subjectsForClass(className).firstOrNull()?.name ?: "Mathematics"
    }
}
