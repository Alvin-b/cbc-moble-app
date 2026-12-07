package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AttendanceStatus
import com.example.data.CurriculumData
import com.example.data.CurriculumItem
import com.example.data.EvidenceItem
import com.example.data.ElimuBackendClient
import com.example.data.BackendLearner
import com.example.data.BackendAttendance
import com.example.data.BackendMark
import com.example.data.BackendHttpException
import com.example.data.SecureSessionStore
import com.example.data.StoredTeacherSession
import com.example.data.GeneratedSchemeRow
import com.example.data.SchemeCalendar
import com.example.data.SchemeCurriculumDesign
import com.example.data.ElimuRepository
import com.example.data.ElimuUtils
import com.example.data.LessonPlanEntry
import com.example.data.ObservationItem
import com.example.data.PersistedAppState
import com.example.data.SyncOutboxItem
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
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject
import java.io.IOException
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
    val attendancePercent: Int,
    val evidenceItems: List<EvidenceItem> = emptyList(),
    val observations: List<ObservationItem> = emptyList(),
    val demonstratedCompetencies: List<String> = emptyList(),
    val demonstratedValues: List<String> = emptyList()
)

data class ElimuUiState(
    val isLoaded: Boolean = false,
    val user: String? = null,
    val accountId: String? = null,
    val backendUrl: String = "",
    val backendConnected: Boolean = false,
    val offlineMode: Boolean = false,
    val serverStreams: List<String> = emptyList(),
    val teacherServices: Set<String> = emptySet(),
    val serverLearners: List<BackendLearner> = emptyList(),
    val rosterLoading: Boolean = false,
    val rosterError: String = "",
    val isSigningIn: Boolean = false,
    val selectedClass: String = "Grade 7 Eta",
    val selectedSubjectCode: String = CurriculumData.subjects.first().code,
    val activeTerm: String = ElimuUtils.currentTermLabel(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val attendance: Map<String, AttendanceStatus> = emptyMap(),
    val marks: Map<String, Int?> = emptyMap(),
    val observations: List<ObservationItem> = emptyList(),
    val evidence: List<EvidenceItem> = emptyList(),
    val evidencePrefill: ObservationItem? = null,
    val schemes: List<SchemeEntry> = emptyList(),
    val schemeDesigns: List<SchemeCurriculumDesign> = emptyList(),
    val schemeLoading: Boolean = false,
    val schemeError: String = "",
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
    val toastMessage: String? = null,
    val schoolName: String = "",
    val syncOutbox: List<SyncOutboxItem> = emptyList()
) {
    fun availableClasses(): List<String> =
        if (backendConnected || offlineMode) serverStreams.ifEmpty { listOf(selectedClass) }
        else if (BuildConfig.DEBUG) CurriculumData.classNames
        else listOf(selectedClass)

    fun hasLocalUnsyncedWork(): Boolean =
        lessonPlans.isNotEmpty() ||
            records.isNotEmpty() ||
            evidence.isNotEmpty() ||
            observations.isNotEmpty() ||
            reportComments.isNotEmpty() ||
            syncOutbox.any { it.status !in setOf("sent", "submitted") }

    fun learnersForClass(className: String): List<BackendLearner> =
        if (backendConnected || offlineMode) serverLearners.filter { it.stream == className }
        else if (BuildConfig.DEBUG) CurriculumData.learnersForClass(className).mapIndexed { index, name ->
            BackendLearner("debug:$className:$index", name, className, ElimuUtils.gradeOf(className))
        } else emptyList()
}

class ElimuViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ElimuRepository(application.applicationContext)
    private val secureSessionStore = SecureSessionStore(application.applicationContext)
    private var backend: ElimuBackendClient? = null
    private var sessionToken: String? = null
    private val syncRetryMutex = Mutex()

    private val _uiState = MutableStateFlow(ElimuUiState())
    val uiState: StateFlow<ElimuUiState> = _uiState.asStateFlow()

    private var toastJob: Job? = null

    init {
        viewModelScope.launch {
            val loaded = repository.loadState()
            val defaultSubj = defaultCurriculumSubject(loaded.selectedClass)
            _uiState.update {
                it.copy(
                    isLoaded = false,
                    user = loaded.user.takeIf { BuildConfig.DEBUG },
                    accountId = loaded.accountId,
                    backendUrl = loaded.backendUrl,
                    backendConnected = false,
                    offlineMode = false,
                    serverStreams = loaded.serverStreams,
                    teacherServices = loaded.teacherServices,
                    serverLearners = loaded.serverLearners,
                    selectedClass = loaded.selectedClass,
                    selectedSubjectCode = CurriculumData.resolveSubjectCodeForClass(loaded.selectedClass, loaded.selectedSubjectCode),
                    activeTerm = loaded.activeTerm,
                    themeMode = loaded.themeMode,
                    attendance = loaded.attendance,
                    marks = loaded.marks,
                    syncOutbox = loaded.syncOutbox,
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
            sessionToken = null
            backend = null
            restoreTeacherSession(loaded)
        }
    }

    private suspend fun restoreTeacherSession(cached: PersistedAppState) {
        val stored = try {
            secureSessionStore.load()
        } catch (_: Exception) {
            null
        }
        if (stored == null) {
            _uiState.update { it.copy(isLoaded = true, isSigningIn = false) }
            return
        }
        _uiState.update { it.copy(backendUrl = stored.baseUrl, isSigningIn = true, loginError = "") }
        val client = try {
            ElimuBackendClient(
                ElimuBackendClient.validateBaseUrl(stored.baseUrl, BuildConfig.DEBUG),
                stored.token
            )
        } catch (error: Exception) {
            secureSessionStore.clear()
            _uiState.update { it.copy(isLoaded = true, isSigningIn = false, loginError = error.message.orEmpty()) }
            return
        }
        try {
            val session = client.validateSession()
            requireValidTeacherAccess(session)
            installSession(client, session, stored.baseUrl)
            _uiState.update { it.copy(isLoaded = true, isSigningIn = false) }
            persistCurrentState()
            refreshTeacherRecords()
            retryPendingSync()
            refreshRemoteSchemes()
        } catch (error: Exception) {
            val rejected = error is BackendHttpException && error.statusCode in setOf(401, 403)
            val invalidStoredGrant = error !is IOException && !rejected
            if (rejected || invalidStoredGrant) secureSessionStore.clear()
            val canRestoreOffline = error is IOException &&
                stored.expiresAtMillis > System.currentTimeMillis() &&
                !stored.staffId.isBlank() && stored.staffId == cached.accountId &&
                !cached.user.isNullOrBlank() && cached.serverStreams.isNotEmpty()
            if (canRestoreOffline) {
                _uiState.update {
                    it.copy(
                        isLoaded = true,
                        isSigningIn = false,
                        user = cached.user,
                        accountId = cached.accountId,
                        backendUrl = stored.baseUrl,
                        backendConnected = false,
                        offlineMode = true,
                        serverStreams = cached.serverStreams,
                        teacherServices = cached.teacherServices,
                        serverLearners = cached.serverLearners,
                        rosterError = ""
                    )
                }
                showToast("Offline mode — local changes are not synchronized")
                return
            }
            _uiState.update {
                it.copy(
                    isLoaded = true,
                    isSigningIn = false,
                    loginError = if (rejected) {
                        error.message ?: "Your saved session expired. Sign in again."
                    } else {
                        "Could not verify your saved session. Check your connection and sign in again; the encrypted session was kept."
                    }
                )
            }
        }
    }

    private fun requireValidTeacherAccess(session: com.example.data.BackendSession) {
        if (session.role != "teacher") {
            throw IllegalStateException("Sign in with a teacher account assigned to this school.")
        }
        if (session.mustChangeLogin) throw IllegalStateException("This account requires a password change. Sign in to the school website and change your password before using the mobile app.")
        if (session.streams.isEmpty()) throw IllegalStateException("No classes are assigned to this teacher account.")
        if (session.services.isEmpty()) throw IllegalStateException("No services are granted to this teacher account. Ask your school administrator to assign access.")
    }

    private fun installSession(
        client: ElimuBackendClient,
        session: com.example.data.BackendSession,
        baseUrl: String
    ) {
        sessionToken = session.token
        client.onUnauthorized = { expireSession(client) }
        backend = client
        val fallbackName = _uiState.value.user.orEmpty()
        val sameAccount = session.staffId.isNotBlank() && session.staffId == _uiState.value.accountId
        val selectedClass = _uiState.value.selectedClass.takeIf { it in session.streams } ?: session.streams.first()
        _uiState.update {
            it.copy(
                user = session.userName.ifBlank { fallbackName },
                schoolName = session.tenantName,
                accountId = session.staffId,
                backendUrl = baseUrl,
                backendConnected = true,
                offlineMode = false,
                serverStreams = session.streams,
                teacherServices = session.services.toSet(),
                serverLearners = if (sameAccount) it.serverLearners else emptyList(),
                rosterLoading = false,
                rosterError = "",
                selectedClass = selectedClass,
                selectedSubjectCode = CurriculumData.resolveSubjectCodeForClass(selectedClass, it.selectedSubjectCode),
                schemeForm = SchemeFormState(subj = defaultCurriculumSubject(selectedClass)),
                planForm = PlanFormState(subj = defaultCurriculumSubject(selectedClass), date = ElimuUtils.todayIso()),
                recordForm = RecordFormState(subj = defaultCurriculumSubject(selectedClass), date = ElimuUtils.todayIso(), status = "Taught"),
                attendance = if (sameAccount) it.attendance else emptyMap(),
                marks = if (sameAccount) it.marks else emptyMap(),
                syncOutbox = if (sameAccount) it.syncOutbox else emptyList(),
                observations = if (sameAccount) it.observations else emptyList(),
                evidence = if (sameAccount) it.evidence else emptyList(),
                schemes = if (sameAccount) it.schemes else emptyList(),
                schemeDesigns = emptyList(),
                lessonPlans = if (sameAccount) it.lessonPlans else emptyList(),
                records = if (sameAccount) it.records else emptyList(),
                timetable = if (sameAccount) it.timetable else emptyList(),
                reportComments = if (sameAccount) it.reportComments else emptyMap(),
                schemeError = "",
                loginError = "",
                isSigningIn = false
            )
        }
        persistCurrentState()
    }

    private fun expireSession(client: ElimuBackendClient) {
        viewModelScope.launch {
            if (backend !== client) return@launch
            secureSessionStore.clear()
            sessionToken = null
            backend = null
            _uiState.update {
                it.copy(
                    user = null,
                    schoolName = "",
                    accountId = null,
                    backendConnected = false,
                    offlineMode = false,
                    serverStreams = emptyList(),
                    teacherServices = emptySet(),
                    serverLearners = emptyList(),
                    attendance = emptyMap(),
                    marks = emptyMap(),
                    syncOutbox = emptyList(),
                    observations = emptyList(),
                    evidence = emptyList(),
                    schemes = emptyList(),
                    schemeDesigns = emptyList(),
                    lessonPlans = emptyList(),
                    records = emptyList(),
                    timetable = emptyList(),
                    reportComments = emptyMap(),
                    loginError = "Your school session expired. Sign in again."
                )
            }
            persistCurrentState()
        }
    }

    private fun persistCurrentState() {
        val s = _uiState.value
        if (!s.isLoaded) return
        val persisted = PersistedAppState(
            user = s.user,
            accountId = s.accountId,
            backendUrl = s.backendUrl,
            serverStreams = s.serverStreams,
            teacherServices = s.teacherServices,
            serverLearners = s.serverLearners,
            selectedClass = s.selectedClass,
            selectedSubjectCode = s.selectedSubjectCode,
            activeTerm = s.activeTerm,
            themeMode = s.themeMode,
            attendance = s.attendance,
            marks = s.marks,
            observations = s.observations,
            evidence = s.evidence,
            schemes = if (s.backendConnected) emptyList() else s.schemes,
            lessonPlans = s.lessonPlans,
            records = s.records,
            timetable = s.timetable,
            reportComments = s.reportComments,
            syncOutbox = s.syncOutbox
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

    fun login(schoolCode: String, username: String, password: String) {
        val trimmed = username.trim()
        val baseUrl = BuildConfig.ELIMU_API_BASE_URL.trim()
        if (schoolCode.trim().isEmpty() || trimmed.isEmpty() || password.isEmpty()) {
            _uiState.update { it.copy(loginError = "Enter your school code, username and password.") }
            return
        }
        if (baseUrl.isBlank()) {
            if (BuildConfig.DEBUG) {
                val formatted = trimmed.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                _uiState.update { it.copy(user = formatted, loginError = "", backendConnected = false, serverStreams = emptyList()) }
                persistCurrentState()
            } else _uiState.update { it.copy(loginError = "Sign-in is not configured for this app build. Ask your school administrator to provide the app's API configuration.") }
            return
        }
        authenticate(baseUrl) { client -> client.login(schoolCode.trim(), trimmed, password) }
    }

    fun acceptInvitation(inviteCode: String, password: String) {
        val code = inviteCode.trim()
        val baseUrl = BuildConfig.ELIMU_API_BASE_URL.trim()
        if (code.isEmpty() || password.isEmpty()) {
            _uiState.update { it.copy(loginError = "Enter your invitation code and choose a password.") }
            return
        }
        if (baseUrl.isBlank()) {
            _uiState.update { it.copy(loginError = "Invitation acceptance is unavailable because this app build has no API configured.") }
            return
        }
        authenticate(baseUrl) { client -> client.acceptInvite(code, password) }
    }

    private fun authenticate(baseUrl: String, signIn: suspend (ElimuBackendClient) -> com.example.data.BackendSession) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true, loginError = "") }
            try {
                val normalized = ElimuBackendClient.validateBaseUrl(baseUrl, BuildConfig.DEBUG)
                val client = ElimuBackendClient(normalized, null)
                val session = signIn(client)
                requireValidTeacherAccess(session)
                secureSessionStore.save(StoredTeacherSession(
                    token = session.token,
                    baseUrl = normalized,
                    expiresAtMillis = session.expiresAtMillis,
                    userName = session.userName,
                    staffId = session.staffId
                ))
                installSession(client, session, normalized)
                refreshTeacherRecords()
                retryPendingSync()
                refreshRemoteSchemes()
            } catch (error: Exception) {
                sessionToken = null
                backend = null
                _uiState.update { it.copy(isSigningIn = false, loginError = error.message ?: "Could not sign in to the school server. Check your connection and try again.") }
            }
        }
    }

    fun logout() {
        val activeBackend = backend
        sessionToken = null
        backend = null
        _uiState.update {
            it.copy(
                user = null,
                accountId = null,
                loginError = "",
                backendConnected = false,
                offlineMode = false,
                serverStreams = emptyList(),
                teacherServices = emptySet(),
                serverLearners = emptyList(),
                selectedClass = "Grade 7 Eta",
                attendance = emptyMap(),
                marks = emptyMap(),
                syncOutbox = emptyList(),
                observations = emptyList(),
                evidence = emptyList(),
                schemeDesigns = emptyList(),
                schemes = emptyList(),
                lessonPlans = emptyList(),
                records = emptyList(),
                timetable = emptyList(),
                reportComments = emptyMap()
            )
        }
        persistCurrentState()
        viewModelScope.launch {
            runCatching { secureSessionStore.clear() }
            if (activeBackend != null) runCatching { activeBackend.logout() }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        persistCurrentState()
    }

    fun setActiveTerm(term: String) {
        val cleaned = term.trim()
        if (cleaned.isEmpty()) return
        _uiState.update { it.copy(activeTerm = cleaned) }
        persistCurrentState()
    }

    fun selectClass(className: String) {
        if (!(BuildConfig.DEBUG && className in CurriculumData.learnersByClass) && className !in _uiState.value.serverStreams) return
        val defaultSubj = defaultCurriculumSubject(className)
        _uiState.update {
            it.copy(
                selectedClass = className,
                selectedSubjectCode = CurriculumData.resolveSubjectCodeForClass(className, it.selectedSubjectCode),
                schemeForm = SchemeFormState(subj = defaultSubj),
                schemeDesigns = emptyList(),
                schemeError = "",
                planForm = PlanFormState(subj = defaultSubj, date = ElimuUtils.todayIso(), term = it.activeTerm),
                recordForm = RecordFormState(subj = defaultSubj, date = ElimuUtils.todayIso(), status = "Taught")
            )
        }
        persistCurrentState()
        refreshRemoteSchemes()
    }

    private fun refreshTeacherRecords() {
        val client = backend ?: return
        val grants = _uiState.value.teacherServices
        val rosterAllowed = grants.any { it in setOf("learners", "marks", "attendance", "observations", "reportcards", "progress") }
        if (!rosterAllowed) return
        viewModelScope.launch {
            _uiState.update { it.copy(rosterLoading = true, rosterError = "") }
            runCatching { client.listLearners() }
                .onSuccess { roster ->
                    val allowed = roster.filter { it.stream in _uiState.value.serverStreams }
                    val byId = allowed.associateBy { it.id }
                    _uiState.update { it.copy(serverLearners = allowed, rosterLoading = false, rosterError = "") }
                    if ("observations" in grants) runCatching { client.listObservations() }
                        .onSuccess { remote ->
                            _uiState.update { current ->
                                val remoteIds = remote.mapTo(HashSet()) { it.id }
                                val reconciled = current.syncOutbox.filterNot {
                                    it.kind == "observation" && it.status == "submitted" && it.key in remoteIds
                                }
                                val merged = (remote + current.observations).distinctBy { it.id }
                                current.copy(observations = merged, syncOutbox = reconciled)
                            }
                            persistCurrentState()
                        }.onFailure { showToast("Could not load observations: ${it.message ?: "server error"}") }
                    if ("attendance" in grants) runCatching { client.listAttendance() }
                        .onSuccess { records ->
                            val mapped = records.filter { byId.containsKey(it.learnerId) }.associate {
                                ElimuUtils.attKey(it.day, byId.getValue(it.learnerId).stream, it.learnerId) to it.status
                            }
                            _uiState.update { current ->
                                val reconciled = reconcileAttendanceOutbox(mapped, current.syncOutbox)
                                current.copy(attendance = mergeServerAttendance(mapped, current.attendance, reconciled), syncOutbox = reconciled)
                            }
                            persistCurrentState()
                        }.onFailure { showToast("Could not load attendance: ${it.message ?: "server error"}") }
                    if ("marks" in grants) runCatching { client.listMarks() }
                        .onSuccess { records ->
                            val mapped = records.filter { byId.containsKey(it.learnerId) }.associate {
                                ElimuUtils.markKey(byId.getValue(it.learnerId).stream, it.learnerId, it.subjectId) to it.score
                            }
                            _uiState.update { current ->
                                val reconciled = reconcileMarksOutbox(mapped, current.syncOutbox)
                                current.copy(marks = mergeServerMarks(mapped, current.marks, reconciled), syncOutbox = reconciled)
                            }
                            persistCurrentState()
                        }.onFailure { showToast("Could not load marks: ${it.message ?: "server error"}") }
                }
                .onFailure { failure ->
                    _uiState.update { it.copy(rosterLoading = false, rosterError = failure.message ?: "Could not load the school learner roster") }
                }
        }
    }

    fun retryPendingSync() {
        val client = backend ?: run { showToast("Reconnect to the school server before retrying."); return }
        viewModelScope.launch {
            if (!syncRetryMutex.tryLock()) return@launch
            try {
            val grants = _uiState.value.teacherServices
            _uiState.value.syncOutbox.toList().forEach { item ->
                if (item.status == "submitted" || item.status == "sent" || (item.kind == "attendance" && "attendance" !in grants) || (item.kind == "marks" && "marks" !in grants) || (item.kind == "observation" && "observations" !in grants)) return@forEach
                val sending = item.copy(status = "sending", error = "")
                _uiState.update { state -> state.copy(syncOutbox = transitionOutboxSnapshot(state.syncOutbox, item, sending)) }
                if (_uiState.value.syncOutbox.none { it == sending }) return@forEach
                persistCurrentState()
                val result = runCatching {
                    when (item.kind) {
                        "attendance" -> client.saveAttendance(listOf(BackendAttendance(item.learnerId, item.day, if (item.value == 1) AttendanceStatus.ABSENT else AttendanceStatus.PRESENT)))
                        "marks" -> client.saveMarks(listOf(BackendMark(item.learnerId, item.subjectId, item.value)))
                        "observation" -> client.saveObservation(item.payload)
                        else -> error("Unsupported queued write type")
                    }
                }
                val completed = sending.copy(
                    status = if (result.isSuccess) "submitted" else "failed",
                    error = result.exceptionOrNull()?.message.orEmpty(),
                )
                _uiState.update { state -> state.copy(syncOutbox = transitionOutboxSnapshot(state.syncOutbox, sending, completed)) }
                persistCurrentState()
            }
            refreshTeacherRecords()
            } finally {
                syncRetryMutex.unlock()
            }
        }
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
        showToast("Timetable saved on this device; not synchronized")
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
        showToast("Reset $cls timetable locally; not synchronized")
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
        if (!BuildConfig.DEBUG && "attendance" !in _uiState.value.teacherServices) { showToast("Attendance access is not enabled for this teacher account."); return }
        val today = ElimuUtils.todayIso()
        val s = _uiState.value
        val cls = s.selectedClass
        val learner = s.learnersForClass(cls).getOrNull(learnerIndex) ?: return
        val updated = _uiState.value.attendance.toMutableMap()
        updated[ElimuUtils.attKey(today, cls, learner.id)] = status
        _uiState.update { it.copy(attendance = updated) }
        persistCurrentState()
        if (countsFor(today, cls, updated).unmarked == 0) showToast("All learners marked. Tap Save and view.")
    }

    fun markAllPresent() {
        if (!BuildConfig.DEBUG && "attendance" !in _uiState.value.teacherServices) { showToast("Attendance access is not enabled for this teacher account."); return }
        val today = ElimuUtils.todayIso()
        val cls = _uiState.value.selectedClass
        val learners = _uiState.value.learnersForClass(cls)
        if (learners.isEmpty()) {
            showToast("No class roster is synced for this stream. Attendance is unavailable.")
            return
        }
        val updated = _uiState.value.attendance.toMutableMap()
        learners.forEach { learner ->
            updated[ElimuUtils.attKey(today, cls, learner.id)] = AttendanceStatus.PRESENT
        }
        _uiState.update { it.copy(attendance = updated) }
        persistCurrentState()
    }

    fun saveAttendance(): Boolean {
        val today = ElimuUtils.todayIso()
        val s = _uiState.value
        val learners = s.learnersForClass(s.selectedClass)
        if (!BuildConfig.DEBUG && "attendance" !in s.teacherServices) { showToast("Attendance access is not enabled for this teacher account."); return false }
        if (learners.isEmpty()) {
            showToast("No class roster is synced for this stream. Attendance was not saved.")
            return false
        }
        val c = countsFor(today, s.selectedClass, s.attendance)
        if (c.unmarked > 0) {
            showToast("${c.unmarked} learner${if (c.unmarked > 1) "s" else ""} not marked yet")
            return false
        }
        if (backend != null) {
            val records = learners.mapNotNull { learner ->
                s.attendance[ElimuUtils.attKey(today, s.selectedClass, learner.id)]?.let { BackendAttendance(learner.id, today, it) }
            }
            _uiState.update { state -> state.copy(syncOutbox = state.syncOutbox.filterNot { it.kind == "attendance" && it.key.substringBeforeLast("|") == "$today|${s.selectedClass}" } + records.map { r -> SyncOutboxItem("attendance", ElimuUtils.attKey(today, s.selectedClass, r.learnerId), r.learnerId, day = today, value = if (r.status == AttendanceStatus.ABSENT) 1 else 0) }) }
            persistCurrentState()
            _uiState.update { it.copy(registerMode = "view", viewMode = "day", viewDateIso = today) }
            retryPendingSync()
            return false
        }
        _uiState.update { state -> state.copy(registerMode = "view", viewMode = "day", viewDateIso = today, syncOutbox = state.syncOutbox.filterNot { it.kind == "attendance" && it.key.startsWith("$today|${s.selectedClass}|") } + learners.mapNotNull { learner -> s.attendance[ElimuUtils.attKey(today, s.selectedClass, learner.id)]?.let { v -> SyncOutboxItem("attendance", ElimuUtils.attKey(today, s.selectedClass, learner.id), learner.id, day = today, value = if (v == AttendanceStatus.ABSENT) 1 else 0, status = "device-only") } }) }
        persistCurrentState()
        showToast("Attendance saved on this device only; not synchronized.")
        return true
    }

    fun countsFor(
        dateIso: String = ElimuUtils.todayIso(),
        className: String = _uiState.value.selectedClass,
        attMap: Map<String, AttendanceStatus> = _uiState.value.attendance
    ): AttendanceCounts {
        val learners = _uiState.value.learnersForClass(className)
        var p = 0
        var a = 0
        var n = 0
        learners.forEach { learner ->
            when (attMap[ElimuUtils.attKey(dateIso, className, learner.id)]) {
                AttendanceStatus.PRESENT -> p++
                AttendanceStatus.ABSENT -> a++
                null -> n++
            }
        }
        return AttendanceCounts(p, a, n)
    }

    // --- Marks ---
    fun updateScore(learnerIndex: Int, rawInput: String) {
        if (!BuildConfig.DEBUG && "marks" !in _uiState.value.teacherServices) { showToast("Marks access is not enabled for this teacher account."); return }
        val s = _uiState.value
        val learner = s.learnersForClass(s.selectedClass).getOrNull(learnerIndex) ?: return
        val parsed = if (rawInput.isBlank()) {
            null
        } else {
            rawInput.toIntOrNull()?.coerceIn(0, 100) ?: return
        }
        val updated = s.marks.toMutableMap()
        updated[ElimuUtils.markKey(s.selectedClass, learner.id, s.selectedSubjectCode)] = parsed
        _uiState.update { it.copy(marks = updated) }
        persistCurrentState()
    }

    fun setRubricLevel(learnerIndex: Int, level: String) {
        val score = when (level) {
            "EE" -> 88
            "ME" -> 65
            "AE" -> 40
            "BE" -> 20
            else -> return
        }
        updateScore(learnerIndex, score.toString())
    }

    fun saveMarks() {
        val s = _uiState.value
        val learners = s.learnersForClass(s.selectedClass)
        if (!BuildConfig.DEBUG && "marks" !in _uiState.value.teacherServices) { showToast("Marks access is not enabled for this teacher account."); return }
        if (learners.isEmpty()) {
            showToast("No class roster is synced for this stream. Marks were not saved.")
            return
        }
        val subjectId = CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.code == s.selectedSubjectCode }?.code
        if (subjectId.isNullOrBlank()) { showToast("This learning area has no valid school-server ID."); return }
        val records = learners.mapNotNull { learner -> s.marks[ElimuUtils.markKey(s.selectedClass, learner.id, subjectId)]?.let { BackendMark(learner.id, subjectId, it) } }
        if (records.isEmpty()) { showToast("Enter at least one mark before saving."); return }
        if (backend != null) {
            _uiState.update { state -> state.copy(syncOutbox = state.syncOutbox.filterNot { it.kind == "marks" && it.key.startsWith("${s.selectedClass}|") && it.key.endsWith("|$subjectId") } + records.map { r -> SyncOutboxItem("marks", ElimuUtils.markKey(s.selectedClass, r.learnerId, subjectId), r.learnerId, subjectId = subjectId, value = r.score) }) }
            persistCurrentState()
            retryPendingSync()
        } else {
            _uiState.update { state -> state.copy(syncOutbox = state.syncOutbox.filterNot { it.kind == "marks" && it.key.startsWith("${s.selectedClass}|") && it.key.endsWith("|$subjectId") } + records.map { r -> SyncOutboxItem("marks", ElimuUtils.markKey(s.selectedClass, r.learnerId, subjectId), r.learnerId, subjectId = subjectId, value = r.score, status = "device-only") }) }
            persistCurrentState()
            showToast("Marks saved on this device only; not synchronized.")
        }
    }

    // --- Observations ---
    fun addObservation(learnerIndex: Int, note: String): Boolean {
        val trimmed = note.trim()
        if (trimmed.isEmpty()) {
            showToast("Write a note first")
            return false
        }
        val state = _uiState.value
        val cls = state.selectedClass
        val learner = state.learnersForClass(cls).getOrNull(learnerIndex) ?: return false
        val item = ObservationItem(
            id = "mob_${UUID.randomUUID()}",
            className = cls,
            learnerName = learner.name,
            note = trimmed,
            dateDisplay = ElimuUtils.todayDisplay(),
            learnerId = learner.id,
            day = ElimuUtils.todayIso()
        )
        val payload = JSONObject().put("id", item.id).put("learnerId", item.learnerId)
            .put("day", item.day).put("note", item.note).toString()
        _uiState.update { state ->
            state.copy(
                observations = listOf(item) + state.observations,
                syncOutbox = state.syncOutbox.filterNot { it.kind == "observation" && it.key == item.id } +
                    SyncOutboxItem(
                        kind = "observation", key = item.id, learnerId = item.learnerId,
                        day = item.day, status = if (backend == null) "device-only" else "pending",
                        payload = payload
                    )
            )
        }
        persistCurrentState()
        if (backend == null) showToast("Observation saved on this device; reconnect and retry to synchronize.")
        else retryPendingSync()
        return true
    }

    fun prepareEvidenceFromObservation(obs: ObservationItem) {
        _uiState.update { it.copy(evidencePrefill = obs) }
    }

    fun clearEvidencePrefill() {
        _uiState.update { it.copy(evidencePrefill = null) }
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
        val state = _uiState.value
        val cls = state.selectedClass
        val learner = state.learnersForClass(cls).getOrNull(learnerIndex) ?: return false
        if (activity.trim().isEmpty() || evidence.trim().isEmpty()) {
            showToast("Add an activity and evidence first")
            return false
        }
        val resolvedArea = learningArea.trim().ifBlank { defaultCurriculumSubject(cls) }
        val item = EvidenceItem(
            id = UUID.randomUUID().toString(),
            className = cls,
            learnerName = learner.name,
            learningArea = resolvedArea,
            activity = activity.trim(),
            tool = tool.trim(),
            competency = competency.trim(),
            value = value.trim(),
            level = level.trim(),
            evidence = evidence.trim(),
            feedback = feedback.trim(),
            reflection = reflection.trim(),
            nextStep = nextStep.trim(),
            date = ElimuUtils.todayIso(),
            learnerId = learner.id
        )
        _uiState.update { it.copy(evidence = listOf(item) + it.evidence, evidencePrefill = null) }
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
            it.copy(schemeForm = SchemeFormState(subj = subj), schemeDesigns = emptyList(), schemeError = "")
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
        val client = backend
        if (client != null && _uiState.value.backendConnected) {
            viewModelScope.launch {
                _uiState.update { it.copy(schemeLoading = true, schemeError = "") }
                runCatching {
                    val subjectId = CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.name == subj }?.code ?: subj
                    client.saveScheme(s.selectedClass, subjectId, entry.term, entry)
                }.onSuccess {
                    _uiState.update {
                        it.copy(
                            schemeLoading = false,
                            schemeForm = SchemeFormState(subj = subj)
                        )
                    }
                    showToast("Saved to school scheme of work")
                    refreshRemoteSchemes()
                }.onFailure { failure ->
                    _uiState.update {
                        it.copy(
                            schemeLoading = false,
                            schemeError = failure.message ?: "Could not save the shared scheme"
                        )
                    }
                    showToast("Not saved. Check the connection and retry.")
                }
            }
        } else {
            if (!BuildConfig.DEBUG) {
                showToast("Connect to the ElimuTrack backend worker to save a shared Scheme of Work.")
                return
            }
            _uiState.update {
                it.copy(
                    schemes = it.schemes + entry,
                    schemeForm = SchemeFormState(subj = subj)
                )
            }
            persistCurrentState()
            showToast("Saved only on this debug test device")
        }
    }

    fun generateSchemes(term: String, rows: List<GeneratedSchemeRow>, repairRows: List<GeneratedSchemeRow>, calendar: SchemeCalendar) {
        val s = _uiState.value
        val subject = CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.name == s.schemeForm.subj }
            ?: CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.code == s.selectedSubjectCode }
            ?: return
        if (rows.isEmpty() && repairRows.isEmpty()) {
            showToast("Select at least one strand or sub-strand first")
            return
        }
        val client = backend
        if (client != null) {
            viewModelScope.launch {
                _uiState.update { it.copy(schemeLoading = true, schemeError = "") }
                runCatching { client.saveSchemeBulk(s.selectedClass, subject.code, term, rows, repairRows, calendar) }
                    .onSuccess { result ->
                        val message = buildList {
                            if (result.created > 0) add("${result.created} lessons added")
                            if (result.repaired > 0) add("${result.repaired} existing rows filled")
                            if (result.skipped > 0) add("${result.skipped} occupied slots skipped")
                            if (isEmpty()) add("Nothing new to add")
                        }.joinToString(" · ")
                        showToast(message)
                        refreshRemoteSchemes()
                    }
                    .onFailure { failure ->
                        _uiState.update {
                            it.copy(schemeLoading = false, schemeError = failure.message ?: "Could not create the shared scheme")
                        }
                    }
            }
            return
        }
        if (!BuildConfig.DEBUG) {
            showToast("Connect to the ElimuTrack backend worker to create a shared Scheme of Work.")
            return
        }
        val additions = rows.map { row ->
            SchemeEntry(
                id = "local_${UUID.randomUUID()}", className = s.selectedClass, subject = subject.name,
                week = "Week ${row.week}", weekNum = row.week, lesson = row.lesson.toString(),
                strand = row.strand, subStrand = row.subStrand, outcomes = row.outcomes,
                experiences = row.experiences, kiq = row.inquiry, resources = row.resources,
                assessment = row.assessment, curriculumId = null, term = term, remarks = row.remarks
            )
        }
        _uiState.update { it.copy(schemes = it.schemes + additions) }
        persistCurrentState()
        showToast("${additions.size} lessons added to this device")
    }

    fun refreshRemoteSchemes() {
        val client = backend ?: return
        val s = _uiState.value
        if ("schemes" !in s.teacherServices && "kicd" !in s.teacherServices) return
        val subject = CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.name == s.schemeForm.subj }
            ?: CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.code == s.selectedSubjectCode }
            ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(schemeLoading = true, schemeError = "") }
            val designsResult = if ("kicd" in s.teacherServices) runCatching {
                client.listCurriculum(ElimuUtils.gradeOf(s.selectedClass), subject.code)
            } else Result.success(emptyList())
            val rowsResult = if ("schemes" in s.teacherServices) runCatching {
                client.listSchemes(s.selectedClass, subject.code)
            } else Result.success(emptyList())
            val failure = designsResult.exceptionOrNull() ?: rowsResult.exceptionOrNull()
            _uiState.update { current ->
                val remoteRows = rowsResult.getOrDefault(emptyList()).map { it.copy(subject = subject.name) }
                current.copy(
                    schemes = if ("schemes" in s.teacherServices && rowsResult.isSuccess) {
                        current.schemes.filterNot { row -> row.className == s.selectedClass && row.subject == subject.name && !row.id.startsWith("local_") } + remoteRows
                    } else current.schemes,
                    schemeDesigns = designsResult.getOrDefault(emptyList()),
                    schemeLoading = false,
                    schemeError = failure?.message.orEmpty(),
                    backendConnected = true
                )
                }
        }
    }

    fun fetchSchemesForSubject(subjectName: String) {
        val client = backend ?: return
        val s = _uiState.value
        if ("schemes" !in s.teacherServices) return
        val subject = CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.name == subjectName } ?: return
        viewModelScope.launch {
            runCatching { client.listSchemes(s.selectedClass, subject.code) }
                .onSuccess { remote ->
                    _uiState.update { current ->
                        val retained = current.schemes.filterNot {
                            it.className == s.selectedClass && it.subject == subject.name
                        }
                        current.copy(schemes = retained + remote.map { item -> item.copy(subject = subject.name) })
                    }
                }
        }
    }

    fun deleteScheme(id: String) {
        val client = backend
        if (client != null) {
            viewModelScope.launch {
                _uiState.update { it.copy(schemeLoading = true, schemeError = "") }
                runCatching { client.deleteScheme(id) }
                    .onSuccess { showToast("Scheme row deleted from the backend worker"); refreshRemoteSchemes() }
                    .onFailure { failure ->
                        _uiState.update { it.copy(schemeLoading = false, schemeError = failure.message ?: "Could not delete scheme row") }
                    }
            }
            return
        }
        if (!BuildConfig.DEBUG) {
            showToast("Connect to the ElimuTrack backend worker to delete a shared Scheme of Work.")
            return
        }
        _uiState.update { it.copy(schemes = it.schemes.filterNot { item -> item.id == id }) }
        persistCurrentState()
    }

    private fun matchingCurriculumForScheme(scheme: SchemeEntry): CurriculumItem? {
        scheme.curriculumId?.let { cid ->
            CurriculumData.curriculum.firstOrNull { it.id == cid }?.let { return it }
        }
        val grade = ElimuUtils.gradeOf(scheme.className)
        val pool = CurriculumData.curriculumFor(grade, scheme.subject)
        if (pool.isEmpty()) return null
        val targetSub = scheme.subStrand.trim().lowercase()
        val targetStrand = scheme.strand.trim().lowercase()
        return pool.firstOrNull {
            it.subStrand.trim().equals(targetSub, ignoreCase = true) ||
                "${it.subStrandNo} ${it.subStrand}".trim().equals(targetSub, ignoreCase = true)
        } ?: pool.firstOrNull {
            it.strand.trim().equals(targetStrand, ignoreCase = true) ||
                targetSub.contains(it.subStrand.trim().lowercase())
        }
    }

    fun preparePlanFromScheme(scheme: SchemeEntry) {
        val curr = matchingCurriculumForScheme(scheme)
        val termLabel = scheme.term.ifBlank { _uiState.value.activeTerm }
        _uiState.update {
            it.copy(
                planForm = PlanFormState(
                    subj = scheme.subject,
                    from = scheme.id,
                    date = ElimuUtils.todayIso(),
                    schemeId = scheme.id,
                    term = termLabel,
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
        fetchSchemesForSubject(scheme.subject)
    }

    fun preparePlanForSubject(subjectName: String) {
        val s = _uiState.value
        val nextScheme = s.schemes.firstOrNull { it.className == s.selectedClass && it.subject == subjectName }
        if (nextScheme != null) {
            preparePlanFromScheme(nextScheme)
        } else {
            selectPlanSubject(subjectName)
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
                    date = it.planForm.date.ifBlank { ElimuUtils.todayIso() },
                    term = it.activeTerm
                )
            )
        }
        fetchSchemesForSubject(subj)
    }

    fun pickPlanFromSchemeId(schemeId: String) {
        val scheme = _uiState.value.schemes.firstOrNull { it.id == schemeId }
        if (scheme == null) {
            updatePlanForm { it.copy(from = "", schemeId = "") }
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
            term = f.term.ifBlank { s.activeTerm },
            weekNum = f.weekNum,
            lessonNum = f.lessonNum
        )
        _uiState.update {
            it.copy(
                lessonPlans = listOf(entry) + it.lessonPlans,
                planForm = PlanFormState(subj = subj, date = ElimuUtils.todayIso(), term = it.activeTerm)
            )
        }
        persistCurrentState()
        showToast("Lesson plan saved on this device; not synchronized")
    }

    fun deleteLessonPlan(id: String) {
        _uiState.update { it.copy(lessonPlans = it.lessonPlans.filterNot { item -> item.id == id }) }
        persistCurrentState()
    }

    fun prepareRecordFromPlan(plan: LessonPlanEntry) {
        val strandJoined = if (plan.strand.isNotBlank()) "${plan.strand} \u203A ${plan.subStrand}" else plan.subStrand
        val wkNum = plan.weekNum.coerceAtLeast(1)
        _uiState.update {
            it.copy(
                recordForm = RecordFormState(
                    subj = plan.subject,
                    from = plan.id,
                    week = "Week $wkNum",
                    date = ElimuUtils.todayIso(),
                    status = "Taught",
                    schemeId = plan.schemeId,
                    lessonPlanId = plan.id,
                    topic = plan.subStrand.ifBlank { plan.strand },
                    subStrand = plan.subStrand,
                    weekNum = wkNum,
                    lesson = if (plan.lessonNum > 0) plan.lessonNum.toString() else "",
                    strand = strandJoined,
                    work = if (plan.subStrand.isNotBlank()) "Covered ${plan.subStrand}." else "",
                    reflect = plan.reflection
                )
            )
        }
        fetchSchemesForSubject(plan.subject)
    }

    fun prepareRecordFromScheme(scheme: SchemeEntry) {
        val strandJoined = if (scheme.strand.isNotBlank()) "${scheme.strand} \u203A ${scheme.subStrand}" else scheme.subStrand
        val wkNum = scheme.weekNum.coerceAtLeast(1)
        _uiState.update {
            it.copy(
                recordForm = RecordFormState(
                    subj = scheme.subject,
                    from = "",
                    week = "Week $wkNum",
                    date = ElimuUtils.todayIso(),
                    status = "Taught",
                    schemeId = scheme.id,
                    lessonPlanId = "",
                    topic = scheme.subStrand.ifBlank { scheme.strand },
                    subStrand = scheme.subStrand,
                    weekNum = wkNum,
                    lesson = scheme.lesson,
                    strand = strandJoined,
                    work = if (scheme.subStrand.isNotBlank()) "Covered ${scheme.subStrand}." else "",
                    reflect = scheme.remarks
                )
            )
        }
    }

    fun prepareRecordForSubject(subjectName: String) {
        val s = _uiState.value
        val plan = s.lessonPlans.firstOrNull { it.className == s.selectedClass && it.subject == subjectName }
        if (plan != null) {
            prepareRecordFromPlan(plan)
            return
        }
        val scheme = s.schemes.firstOrNull { it.className == s.selectedClass && it.subject == subjectName }
        if (scheme != null) {
            prepareRecordFromScheme(scheme)
            return
        }
        selectRecordSubject(subjectName)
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
        fetchSchemesForSubject(subj)
    }

    fun pickRecordFromPlanId(planId: String) {
        val plan = _uiState.value.lessonPlans.firstOrNull { it.id == planId }
        if (plan == null) {
            updateRecordForm { it.copy(from = "", lessonPlanId = "") }
            return
        }
        prepareRecordFromPlan(plan)
    }

    fun pickRecordFromSchemeId(schemeId: String) {
        val scheme = _uiState.value.schemes.firstOrNull { it.id == schemeId }
        if (scheme == null) {
            updateRecordForm { it.copy(schemeId = "") }
            return
        }
        prepareRecordFromScheme(scheme)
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
        val wn = wk.removePrefix("Week ").toIntOrNull() ?: f.weekNum.coerceAtLeast(1)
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
        showToast("Record saved on this device; not synchronized")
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
        val learner = s.learnersForClass(cls).getOrNull(learnerIndex)
            ?: return ReportCardSummary(emptyList(), null, "", 0, 0, 0)
        var total = 0
        var count = 0
        val rows = CurriculumData.subjectsForClass(cls).map { sj ->
            val score = s.marks[ElimuUtils.markKey(cls, learner.id, sj.code)]
            if (score != null) {
                total += score
                count++
            }
            sj.name to score
        }
        val avg = if (count > 0) Math.round(total.toFloat() / count) else null
        val suffix = "|$cls|${learner.id}"
        var presentDays = 0
        var recordedDays = 0
        s.attendance.forEach { (k, v) ->
            if (k.endsWith(suffix)) {
                recordedDays++
                if (v == AttendanceStatus.PRESENT) presentDays++
            }
        }
        val pct = if (recordedDays > 0) Math.round(presentDays.toFloat() / recordedDays * 100f) else 0
        val learnerEvidence = s.evidence.filter { ev ->
            ev.className == cls && (
                (ev.learnerId.isNotBlank() && ev.learnerId == learner.id) ||
                    (ev.learnerId.isBlank() && ev.learnerName == learner.name)
                )
        }
        val learnerObs = s.observations.filter { obs ->
            obs.className == cls && (
                (obs.learnerId.isNotBlank() && obs.learnerId == learner.id) ||
                    (obs.learnerId.isBlank() && obs.learnerName == learner.name)
                )
        }
        val comps = learnerEvidence.map { it.competency.trim() }.filter { it.isNotBlank() }.distinct()
        val vals = learnerEvidence.map { it.value.trim() }.filter { it.isNotBlank() }.distinct()
        return ReportCardSummary(
            subjectRows = rows,
            average = avg,
            overallLevel = ElimuUtils.performanceLevel(avg),
            presentDays = presentDays,
            recordedDays = recordedDays,
            attendancePercent = pct,
            evidenceItems = learnerEvidence,
            observations = learnerObs,
            demonstratedCompetencies = comps,
            demonstratedValues = vals
        )
    }

    fun saveReportComment(learnerIndex: Int, comment: String) {
        val cls = _uiState.value.selectedClass
        val learner = _uiState.value.learnersForClass(cls).getOrNull(learnerIndex) ?: return
        val updated = _uiState.value.reportComments.toMutableMap()
        updated[ElimuUtils.learnerKey(cls, learner.id)] = comment
        _uiState.update { it.copy(reportComments = updated) }
        persistCurrentState()
        showToast("Comment saved on this device; not synchronized")
    }

    private fun defaultCurriculumSubject(className: String): String {
        val grade = ElimuUtils.gradeOf(className)
        val hit = CurriculumData.subjectsForClass(className).firstOrNull {
            CurriculumData.curriculumFor(grade, it.name).isNotEmpty()
        }
        return hit?.name ?: CurriculumData.subjectsForClass(className).firstOrNull()?.name ?: "Mathematics"
    }
}
