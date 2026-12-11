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
import com.example.data.CbePathwaySummary
import com.example.data.SupportLearnerSummary
import com.example.data.SecureSessionStore
import com.example.data.StoredTeacherSession
import com.example.data.GeneratedSchemeRow
import com.example.data.SchemeCalendar
import com.example.data.SchemeCurriculumDesign
import com.example.data.SchemeDesignSelection
import com.example.data.ElimuRepository
import com.example.data.ElimuUtils
import com.example.data.LessonPlanEntry
import com.example.data.ObservationItem
import com.example.data.PersistedAppState
import com.example.data.PipelineStatus
import com.example.data.SyncOutboxItem
import com.example.data.PlanFormState
import com.example.data.RecordFormState
import com.example.data.RecordOfWorkEntry
import com.example.data.SchemeEntry
import com.example.data.SchemeFormState
import com.example.data.TimetableEntry
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.Calendar
import java.util.UUID
import kotlin.math.roundToInt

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
    val demonstratedValues: List<String> = emptyList(),
    val subBand: String = ElimuUtils.subBandLevel(average),
    val sbaRows: List<Pair<String, Int?>> = emptyList(),
    val pathwaySummary: CbePathwaySummary? = null,
    val weakAreas: List<String> = emptyList(),
    val remediationTips: List<String> = emptyList()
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
    val isSyncingWork: Boolean = false,
    val selectedClass: String = "Grade 7 Eta",
    val selectedSubjectCode: String = CurriculumData.subjects.first().code,
    val activeTerm: String = ElimuUtils.currentTermLabel(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val attendance: Map<String, AttendanceStatus> = emptyMap(),
    val marks: Map<String, Int?> = emptyMap(),
    val sbaMarks: Map<String, Int?> = emptyMap(),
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
    val viewWeekIso: String = ElimuUtils.isoDate(ElimuUtils.mondayOf(Calendar.getInstance()).time),
    val schemeForm: SchemeFormState = SchemeFormState(),
    val planForm: PlanFormState = PlanFormState(date = ElimuUtils.todayIso()),
    val recordForm: RecordFormState = RecordFormState(date = ElimuUtils.todayIso(), status = "Fully covered"),
    val loginError: String = "",
    val toastMessage: String? = null,
    val schoolName: String = "",
    val syncOutbox: List<SyncOutboxItem> = emptyList(),
    val pipelineStatus: PipelineStatus? = null,
    val pipelineBusySchemeId: String? = null
) {
    fun availableClasses(): List<String> =
        if (backendConnected || offlineMode) serverStreams.ifEmpty { listOf(selectedClass) }
        else if (BuildConfig.DEBUG) CurriculumData.classNames
        else listOf(selectedClass)

    fun pendingSyncCount(): Int =
        lessonPlans.count { it.syncStatus != "synced" } +
            records.count { it.syncStatus != "synced" } +
            evidence.count { it.syncStatus != "synced" } +
            observations.count { it.syncStatus != "synced" }

    fun hasLocalUnsyncedWork(): Boolean =
        pendingSyncCount() > 0 ||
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
                    sbaMarks = loaded.sbaMarks,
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
                        status = "Fully covered"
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
            syncPendingClassroomWork(quiet = true)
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
                recordForm = RecordFormState(subj = defaultCurriculumSubject(selectedClass), date = ElimuUtils.todayIso(), status = "Fully covered"),
                attendance = if (sameAccount) it.attendance else emptyMap(),
                marks = if (sameAccount) it.marks else emptyMap(),
                sbaMarks = if (sameAccount) it.sbaMarks else emptyMap(),
                syncOutbox = if (sameAccount) it.syncOutbox else emptyList(),
                observations = if (sameAccount) it.observations else emptyList(),
                evidence = if (sameAccount) it.evidence else emptyList(),
                schemes = if (sameAccount) {
                    it.schemes.filterNot { sc -> sc.id.startsWith("local_") || sc.id.startsWith("seed_") }
                } else emptyList(),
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

    private suspend fun clearEvidencePhotosDirectory() = withContext(Dispatchers.IO) {
        runCatching {
            File(getApplication<Application>().filesDir, "evidence_photos").deleteRecursively()
        }
    }

    private fun expireSession(client: ElimuBackendClient) {
        viewModelScope.launch {
            if (backend !== client) return@launch
            secureSessionStore.clear()
            clearEvidencePhotosDirectory()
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
                    sbaMarks = emptyMap(),
                    syncOutbox = emptyList(),
                    observations = emptyList(),
                    evidence = emptyList(),
                    schemes = emptyList(),
                    schemeDesigns = emptyList(),
                    lessonPlans = emptyList(),
                    records = emptyList(),
                    timetable = emptyList(),
                    reportComments = emptyMap(),
                    pipelineStatus = null,
                    pipelineBusySchemeId = null,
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
            sbaMarks = s.sbaMarks,
            observations = s.observations,
            evidence = s.evidence,
            schemes = s.schemes.filterNot { sc ->
                (s.backendConnected || s.offlineMode) && (sc.id.startsWith("local_") || sc.id.startsWith("seed_"))
            },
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

    fun login(baseUrlInput: String, schoolCode: String, username: String, password: String) {
        val trimmed = username.trim()
        val baseUrl = baseUrlInput.trim().ifBlank { BuildConfig.ELIMU_API_BASE_URL.trim() }
        if (baseUrl.isBlank()) {
            if (BuildConfig.DEBUG) {
                if (trimmed.isEmpty()) {
                    _uiState.update { it.copy(loginError = "Enter your email or username to sign in.") }
                    return
                }
                val formatted = trimmed.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                _uiState.update { it.copy(user = formatted, loginError = "", backendConnected = false, serverStreams = emptyList()) }
                persistCurrentState()
            } else {
                _uiState.update { it.copy(loginError = "School backend connection is not configured for this build.") }
            }
            return
        }
        if (schoolCode.trim().isEmpty() || trimmed.isEmpty() || password.isEmpty()) {
            _uiState.update { it.copy(loginError = "Enter your school code, email or username, and password.") }
            return
        }
        authenticate(baseUrl) { client -> client.login(schoolCode.trim(), trimmed, password) }
    }

    fun acceptInvitation(baseUrlInput: String, inviteCode: String, password: String) {
        val code = inviteCode.trim()
        val baseUrl = baseUrlInput.trim().ifBlank { BuildConfig.ELIMU_API_BASE_URL.trim() }
        if (baseUrl.isBlank()) {
            _uiState.update { it.copy(loginError = "School backend connection is not configured. Scan your invitation QR code to connect.") }
            return
        }
        if (code.isEmpty() || password.isEmpty()) {
            _uiState.update { it.copy(loginError = "Enter your invitation code and choose a password.") }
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
                syncPendingClassroomWork(quiet = true)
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
                sbaMarks = emptyMap(),
                syncOutbox = emptyList(),
                observations = emptyList(),
                evidence = emptyList(),
                schemeDesigns = emptyList(),
                schemes = emptyList(),
                lessonPlans = emptyList(),
                records = emptyList(),
                timetable = emptyList(),
                reportComments = emptyMap(),
                pipelineStatus = null,
                pipelineBusySchemeId = null
            )
        }
        persistCurrentState()
        viewModelScope.launch {
            runCatching { secureSessionStore.clear() }
            clearEvidencePhotosDirectory()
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
                pipelineStatus = null,
                planForm = PlanFormState(subj = defaultSubj, date = ElimuUtils.todayIso(), term = it.activeTerm),
                recordForm = RecordFormState(subj = defaultSubj, date = ElimuUtils.todayIso(), status = "Fully covered")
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
        val score = ElimuUtils.subBandScore(level) ?: return
        updateScore(learnerIndex, score.toString())
    }

    fun updateSbaScore(learnerIndex: Int, rawInput: String) {
        if (!BuildConfig.DEBUG && "marks" !in _uiState.value.teacherServices) { showToast("Marks access is not enabled for this teacher account."); return }
        val s = _uiState.value
        val learner = s.learnersForClass(s.selectedClass).getOrNull(learnerIndex) ?: return
        val parsed = if (rawInput.isBlank()) {
            null
        } else {
            rawInput.toIntOrNull()?.coerceIn(0, 100) ?: return
        }
        val updated = s.sbaMarks.toMutableMap()
        updated[ElimuUtils.markKey(s.selectedClass, learner.id, s.selectedSubjectCode)] = parsed
        _uiState.update { it.copy(sbaMarks = updated) }
        persistCurrentState()
    }

    fun setSbaRubricLevel(learnerIndex: Int, level: String) {
        val score = ElimuUtils.subBandScore(level) ?: return
        updateSbaScore(learnerIndex, score.toString())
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
    fun addObservation(learnerIndex: Int, note: String, category: String = ""): Boolean {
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
            category = category.trim(),
            syncStatus = "local",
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
        nextStep: String,
        photoPath: String = "",
        isCsl: Boolean = false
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
            syncStatus = "local",
            learnerId = learner.id,
            photoPath = photoPath,
            isCsl = isCsl
        )
        _uiState.update { it.copy(evidence = listOf(item) + it.evidence, evidencePrefill = null) }
        persistCurrentState()
        showToast("Evidence saved offline")
        return true
    }

    fun addBatchChecklistEvidence(
        learningArea: String,
        activity: String,
        tool: String,
        competency: String,
        value: String,
        criteriaSummary: String,
        isCsl: Boolean,
        learnerLevels: Map<Int, String>
    ): Int {
        val state = _uiState.value
        val cls = state.selectedClass
        val learners = state.learnersForClass(cls)
        if (activity.trim().isBlank()) {
            showToast("Add an activity or task name first")
            return 0
        }
        val resolvedArea = learningArea.trim().ifBlank { defaultCurriculumSubject(cls) }
        val newItems = learnerLevels.entries.mapNotNull { (idx, lvl) ->
            val learner = learners.getOrNull(idx) ?: return@mapNotNull null
            if (lvl.isBlank()) return@mapNotNull null
            EvidenceItem(
                id = UUID.randomUUID().toString(),
                className = cls,
                learnerName = learner.name,
                learningArea = resolvedArea,
                activity = activity.trim(),
                tool = tool.trim(),
                competency = competency.trim(),
                value = value.trim(),
                level = lvl,
                evidence = criteriaSummary.trim().ifBlank { "Assessed during $activity ($lvl)" },
                feedback = "",
                reflection = "",
                nextStep = if (lvl.startsWith("AE") || lvl.startsWith("BE")) "Follow-up targeted practice on $resolvedArea" else "",
                date = ElimuUtils.todayIso(),
                syncStatus = "local",
                learnerId = learner.id,
                isCsl = isCsl,
                criteriaSummary = criteriaSummary.trim()
            )
        }
        if (newItems.isEmpty()) {
            showToast("Tap EE, ME, AE or BE for at least one learner")
            return 0
        }
        _uiState.update { it.copy(evidence = newItems + it.evidence) }
        persistCurrentState()
        showToast("Saved checklist assessment for ${newItems.size} learners")
        return newItems.size
    }

    // --- Schemes of Work ---
    fun updateSchemeForm(transform: (SchemeFormState) -> SchemeFormState) {
        _uiState.update { it.copy(schemeForm = transform(it.schemeForm)) }
    }

    fun selectSchemeSubject(subj: String) {
        _uiState.update {
            it.copy(schemeForm = SchemeFormState(subj = subj), schemeDesigns = emptyList(), schemeError = "", pipelineStatus = null)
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

    fun generateSchemes(
        term: String,
        selections: List<SchemeDesignSelection>,
        rows: List<GeneratedSchemeRow>,
        repairRows: List<GeneratedSchemeRow>,
        calendar: SchemeCalendar,
        fitToTerm: Boolean = false
    ) {
        val s = _uiState.value
        val subject = CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.name == s.schemeForm.subj }
            ?: CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.code == s.selectedSubjectCode }
            ?: return
        if (selections.isEmpty() && rows.isEmpty() && repairRows.isEmpty()) {
            showToast("Select at least one strand or sub-strand first")
            return
        }
        val client = backend
        if (client == null || !s.backendConnected) {
            _uiState.update {
                it.copy(schemeError = "Sign in to the school backend to generate Schemes of Work.")
            }
            showToast("Sign in to the school backend first")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(schemeLoading = true, schemeError = "") }
            runCatching {
                client.generateSchemes(
                    stream = s.selectedClass,
                    subjectId = subject.code,
                    term = term,
                    selections = selections,
                    rows = rows,
                    repairRows = repairRows,
                    calendar = calendar,
                    fitToTerm = fitToTerm
                )
            }.onSuccess { result ->
                if (result.generatedRows.isNotEmpty()) {
                    val normalizedRows = result.generatedRows.map { row ->
                        row.copy(
                            subject = subject.name,
                            term = row.term.ifBlank { term }
                        )
                    }
                    _uiState.update { current ->
                        val retained = current.schemes.filterNot { existing ->
                            (existing.className == s.selectedClass &&
                                existing.subject == subject.name &&
                                ElimuUtils.sameTerm(existing.term, term)) ||
                                existing.id.startsWith("local_") ||
                                existing.id.startsWith("seed_")
                        }
                        current.copy(schemes = retained + normalizedRows)
                    }
                }
                val message = buildList {
                    if (result.created > 0) add("${result.created} lessons generated on backend")
                    if (result.repaired > 0) add("${result.repaired} existing rows filled")
                    if (result.skipped > 0) add("${result.skipped} occupied slots skipped")
                    if (isEmpty()) add("Scheme synced with backend")
                }.joinToString(" · ")
                showToast(message)
                refreshRemoteSchemes()
            }.onFailure { failure ->
                _uiState.update {
                    it.copy(schemeLoading = false, schemeError = failure.message ?: "Could not generate scheme on backend")
                }
            }
        }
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
            val canLoadDesigns = "kicd" in s.teacherServices || "schemes" in s.teacherServices
            val designsResult = if (canLoadDesigns) runCatching {
                client.listCurriculum(ElimuUtils.gradeOf(s.selectedClass), subject.code)
            } else Result.success(emptyList())
            val rowsResult = if ("schemes" in s.teacherServices) runCatching {
                client.listSchemes(s.selectedClass, subject.code)
            } else Result.success(emptyList())
            val plansResult = if ("schemes" in s.teacherServices || "lesson_plans" in s.teacherServices) runCatching {
                client.listLessonPlans(s.selectedClass, subject.code, subject.name)
            } else Result.success(emptyList())
            val recordsResult = if ("schemes" in s.teacherServices || "records_of_work" in s.teacherServices) runCatching {
                client.listRecordsOfWork(s.selectedClass, subject.code, subject.name)
            } else Result.success(emptyList())
            val statusResult = if ("schemes" in s.teacherServices) runCatching {
                client.fetchPipelineStatus(s.selectedClass, subject.code, s.activeTerm)
            } else Result.success(null)
            val failure = designsResult.exceptionOrNull() ?: rowsResult.exceptionOrNull()
            _uiState.update { current ->
                val remoteRows = rowsResult.getOrDefault(emptyList()).map { it.copy(subject = subject.name) }
                val updatedPlans = if (plansResult.isSuccess) {
                    mergeServerLessonPlans(s.selectedClass, subject.name, plansResult.getOrDefault(emptyList()), current.lessonPlans)
                } else current.lessonPlans
                val updatedRecords = if (recordsResult.isSuccess) {
                    mergeServerRecords(s.selectedClass, subject.name, recordsResult.getOrDefault(emptyList()), current.records)
                } else current.records
                current.copy(
                    schemes = if ("schemes" in s.teacherServices && rowsResult.isSuccess) {
                        current.schemes.filterNot { row ->
                            (row.className == s.selectedClass && row.subject == subject.name) ||
                                row.id.startsWith("local_") || row.id.startsWith("seed_")
                        } + remoteRows
                    } else current.schemes,
                    schemeDesigns = designsResult.getOrDefault(emptyList()),
                    lessonPlans = updatedPlans,
                    records = updatedRecords,
                    pipelineStatus = statusResult.getOrNull() ?: current.pipelineStatus,
                    schemeLoading = false,
                    schemeError = failure?.message.orEmpty(),
                    backendConnected = true
                )
            }
            persistCurrentState()
        }
    }

    fun fetchSchemesForSubject(subjectName: String) {
        val client = backend ?: return
        val s = _uiState.value
        if ("schemes" !in s.teacherServices && "lesson_plans" !in s.teacherServices && "records_of_work" !in s.teacherServices) return
        val subject = CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.name == subjectName } ?: return
        viewModelScope.launch {
            val schemesRes = if ("schemes" in s.teacherServices) runCatching {
                client.listSchemes(s.selectedClass, subject.code)
            } else Result.success(emptyList())
            val plansRes = runCatching { client.listLessonPlans(s.selectedClass, subject.code, subject.name) }
            val recordsRes = runCatching { client.listRecordsOfWork(s.selectedClass, subject.code, subject.name) }
            val statusRes = if ("schemes" in s.teacherServices) runCatching {
                client.fetchPipelineStatus(s.selectedClass, subject.code, s.activeTerm)
            } else Result.success(null)
            _uiState.update { current ->
                val updatedSchemes = if ("schemes" in s.teacherServices && schemesRes.isSuccess) {
                    val remote = schemesRes.getOrDefault(emptyList())
                    val retained = current.schemes.filterNot {
                        (it.className == s.selectedClass && it.subject == subject.name) ||
                            it.id.startsWith("local_") || it.id.startsWith("seed_")
                    }
                    retained + remote.map { item -> item.copy(subject = subject.name) }
                } else current.schemes
                val updatedPlans = if (plansRes.isSuccess) {
                    mergeServerLessonPlans(s.selectedClass, subject.name, plansRes.getOrDefault(emptyList()), current.lessonPlans)
                } else current.lessonPlans
                val updatedRecords = if (recordsRes.isSuccess) {
                    mergeServerRecords(s.selectedClass, subject.name, recordsRes.getOrDefault(emptyList()), current.records)
                } else current.records
                current.copy(
                    schemes = updatedSchemes,
                    lessonPlans = updatedPlans,
                    records = updatedRecords,
                    pipelineStatus = statusRes.getOrNull() ?: current.pipelineStatus
                )
            }
            persistCurrentState()
        }
    }

    fun autoPlanScheme(scheme: SchemeEntry, @Suppress("UNUSED_PARAMETER") onFallbackToEditor: (() -> Unit)? = null) {
        val current = _uiState.value
        val alreadyExists = current.lessonPlans.any { p ->
            p.className == scheme.className &&
                p.subject == scheme.subject &&
                ((p.schemeId.isNotBlank() && p.schemeId == scheme.id) ||
                    (p.weekNum > 0 && p.weekNum == scheme.weekNum && p.lessonNum.toString() == scheme.lesson.trim()))
        }
        if (alreadyExists) {
            showToast("Lesson plan already exists for ${scheme.subStrand.ifBlank { scheme.strand }}")
            return
        }
        val curr = matchingCurriculumForScheme(scheme)
        val autoTime = timetableTimeForSubject(scheme.className, scheme.subject)
        val entry = ElimuUtils.createOfflineLessonPlan(
            scheme = scheme,
            time = autoTime,
            competencies = curr?.competencies.orEmpty(),
            values = curr?.values.orEmpty(),
            pcis = curr?.pcis.orEmpty(),
            defaultTerm = current.activeTerm
        )
        _uiState.update { it.copy(lessonPlans = listOf(entry) + it.lessonPlans) }
        persistCurrentState()

        val client = backend
        if (client != null && current.backendConnected) {
            showToast("Lesson plan created; syncing to backend\u2026")
            viewModelScope.launch {
                runCatching { client.syncLessonPlans(listOf(entry)) }
                    .onSuccess { res ->
                        if (!res.unsupported && entry.id in res.syncedIds) {
                            _uiState.update { cur ->
                                cur.copy(lessonPlans = cur.lessonPlans.map { if (it.id == entry.id) it.copy(syncStatus = "synced") else it })
                            }
                            persistCurrentState()
                            fetchSchemesForSubject(scheme.subject)
                            showToast("Lesson plan created & synced")
                        } else {
                            showToast("Lesson plan created on device (queued for sync)")
                        }
                    }
                    .onFailure {
                        showToast("Lesson plan created offline (will sync when online)")
                    }
            }
        } else {
            showToast("Lesson plan created on device (will sync when online)")
        }
    }

    fun autoPlanAllMissing(schemes: List<SchemeEntry>, existingPlans: List<LessonPlanEntry>) {
        val current = _uiState.value
        val missing = schemes.filter { entry ->
            existingPlans.none { p ->
                (p.schemeId.isNotBlank() && p.schemeId == entry.id) ||
                    (p.className == entry.className &&
                        p.subject == entry.subject &&
                        p.weekNum > 0 &&
                        p.weekNum == entry.weekNum &&
                        p.lessonNum.toString() == entry.lesson.trim())
            }
        }
        if (missing.isEmpty()) {
            showToast("All lessons in this scheme already have lesson plans")
            return
        }
        val generated = missing.map { entry ->
            val curr = matchingCurriculumForScheme(entry)
            val autoTime = timetableTimeForSubject(entry.className, entry.subject)
            ElimuUtils.createOfflineLessonPlan(
                scheme = entry,
                time = autoTime,
                competencies = curr?.competencies.orEmpty(),
                values = curr?.values.orEmpty(),
                pcis = curr?.pcis.orEmpty(),
                defaultTerm = current.activeTerm
            )
        }
        _uiState.update { cur ->
            cur.copy(lessonPlans = generated.reversed() + cur.lessonPlans)
        }
        persistCurrentState()

        val client = backend
        if (client != null && current.backendConnected) {
            viewModelScope.launch {
                runCatching { client.syncLessonPlans(generated) }
                    .onSuccess { res ->
                        if (!res.unsupported && res.syncedIds.isNotEmpty()) {
                            _uiState.update { cur ->
                                cur.copy(lessonPlans = cur.lessonPlans.map { if (it.id in res.syncedIds) it.copy(syncStatus = "synced") else it })
                            }
                            persistCurrentState()
                            fetchSchemesForSubject(missing.first().subject)
                            showToast("${res.syncedCount} lesson plan(s) created & synced")
                        } else {
                            showToast("${generated.size} lesson plan(s) created on device")
                        }
                    }
                    .onFailure {
                        showToast("${generated.size} lesson plan(s) created offline (queued for sync)")
                    }
            }
        } else {
            showToast("${generated.size} lesson plan(s) created on device (will sync when online)")
        }
    }

    fun markSchemeTaught(scheme: SchemeEntry, @Suppress("UNUSED_PARAMETER") onFallbackToEditor: (() -> Unit)? = null) {
        val current = _uiState.value
        val matchingPlan = current.lessonPlans.lastOrNull { p ->
            (p.schemeId.isNotBlank() && p.schemeId == scheme.id) ||
                (p.className == scheme.className &&
                    p.subject == scheme.subject &&
                    p.weekNum > 0 &&
                    p.weekNum == scheme.weekNum &&
                    p.lessonNum.toString() == scheme.lesson.trim())
        }
        val alreadyLogged = current.records.any { r ->
            (r.schemeId.isNotBlank() && r.schemeId == scheme.id) ||
                (matchingPlan != null && r.lessonPlanId.isNotBlank() && r.lessonPlanId == matchingPlan.id) ||
                (r.className == scheme.className &&
                    r.subject == scheme.subject &&
                    r.weekNum == scheme.weekNum &&
                    r.lesson.trim() == scheme.lesson.trim())
        }
        if (alreadyLogged) {
            showToast("Already logged in Record of Work")
            return
        }
        val today = ElimuUtils.todayIso()
        val counts = countsFor(today, scheme.className)
        val classTotal = current.learnersForClass(scheme.className).size
        val entry = ElimuUtils.createOfflineRecordOfWork(
            scheme = scheme,
            plan = matchingPlan,
            dateIso = today,
            classSize = classTotal,
            absences = counts.absent.takeIf { counts.present + counts.absent > 0 }
        )
        val remarkText = "Fully covered on $today \u2014 ${entry.reflect}"
        _uiState.update { cur ->
            cur.copy(
                records = cur.records + entry,
                schemes = cur.schemes.map { sc -> if (sc.id == scheme.id) sc.copy(remarks = remarkText) else sc }
            )
        }
        persistCurrentState()

        val client = backend
        if (client != null && current.backendConnected) {
            val subjectId = CurriculumData.subjectsForClass(scheme.className).firstOrNull { it.name == scheme.subject }?.code
            viewModelScope.launch {
                val syncRes = runCatching { client.syncRecords(listOf(entry)) }
                syncRes.onSuccess { res ->
                    if (!res.unsupported && entry.id in res.syncedIds) {
                        _uiState.update { cur ->
                            cur.copy(records = cur.records.map { if (it.id == entry.id) it.copy(syncStatus = "synced") else it })
                        }
                        persistCurrentState()
                    }
                }
                if (!subjectId.isNullOrBlank() && !scheme.id.startsWith("local_") && !scheme.id.startsWith("seed_")) {
                    runCatching { client.saveScheme(scheme.className, subjectId, scheme.term, scheme.copy(remarks = remarkText)) }
                }
                if (syncRes.isSuccess && syncRes.getOrNull()?.unsupported == false) {
                    fetchSchemesForSubject(scheme.subject)
                    showToast("Marked taught & synced to Record of Work")
                } else {
                    showToast("Marked taught on device (queued for sync)")
                }
            }
        } else {
            showToast("Marked taught on device (will sync when online)")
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

    private fun timetableTimeForSubject(className: String, subjectName: String): String {
        val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val todayCode = when (dow) {
            Calendar.TUESDAY -> "TUE"
            Calendar.WEDNESDAY -> "WED"
            Calendar.THURSDAY -> "THU"
            Calendar.FRIDAY -> "FRI"
            else -> "MON"
        }
        val classSlots = _uiState.value.timetable.filter { it.className == className && it.subject.isNotBlank() }
        val todayMatch = classSlots.firstOrNull {
            it.day == todayCode &&
                CurriculumData.subjectNameForTimetableLabel(className, it.subject).equals(subjectName, ignoreCase = true)
        }
        val anyDayMatch = todayMatch ?: classSlots.firstOrNull {
            CurriculumData.subjectNameForTimetableLabel(className, it.subject).equals(subjectName, ignoreCase = true)
        }
        return anyDayMatch?.time?.replace(" / ", " – ")?.replace(" /", " –").orEmpty()
    }

    private fun buildLessonDevelopmentDraft(scheme: SchemeEntry): String {
        val expLines = scheme.experiences
            .lines()
            .map { it.trim().removePrefix("•").removePrefix("-").trim() }
            .filter { it.isNotBlank() && !it.startsWith("The learner is guided", ignoreCase = true) }
        if (expLines.isEmpty()) {
            return "Step 1 (10 min): Teacher guides learners to explore ${scheme.subStrand.ifBlank { scheme.strand }}.\n" +
                "Step 2 (15 min): Learners work in pairs/groups on hands-on activities.\n" +
                "Step 3 (10 min): Learners share findings and practice key skills."
        }
        return expLines.take(3).mapIndexed { index, step ->
            val duration = when (index) {
                0 -> "10 min"
                1 -> "15 min"
                else -> "10 min"
            }
            "Step ${index + 1} ($duration): $step"
        }.joinToString("\n")
    }

    fun preparePlanFromScheme(scheme: SchemeEntry) {
        val curr = matchingCurriculumForScheme(scheme)
        val termLabel = scheme.term.ifBlank { _uiState.value.activeTerm }
        val autoTime = timetableTimeForSubject(scheme.className, scheme.subject)
        val leadKiq = scheme.kiq.lines().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        _uiState.update {
            it.copy(
                planForm = PlanFormState(
                    subj = scheme.subject,
                    from = scheme.id,
                    date = ElimuUtils.todayIso(),
                    time = autoTime,
                    schemeId = scheme.id,
                    term = termLabel,
                    weekNum = scheme.weekNum,
                    lessonNum = scheme.lesson.toIntOrNull() ?: 1,
                    strand = scheme.strand,
                    sub = scheme.subStrand,
                    outcomes = scheme.outcomes,
                    kiq = scheme.kiq,
                    resources = scheme.resources,
                    assess = scheme.assessment.ifBlank { "Observation, oral questioning, and learner work" },
                    comps = curr?.competencies.orEmpty(),
                    values = curr?.values.orEmpty(),
                    pcis = curr?.pcis.orEmpty(),
                    previousKnowledge = "Prior learners' experiences in ${scheme.strand.ifBlank { scheme.subject }}.",
                    org = "Pairs and small collaborative groups",
                    intro = if (leadKiq.isNotBlank()) "Engage learners with key inquiry question: $leadKiq (5 min)." else "Review prior lesson and introduce ${scheme.subStrand} (5 min).",
                    dev = buildLessonDevelopmentDraft(scheme),
                    concl = "Learners summarise key concepts and complete a quick exit check (5 min).",
                    summary = "Key learning points on ${scheme.subStrand.ifBlank { scheme.strand }}.",
                    ext = "Extended practice: learners apply ${scheme.subStrand} using locally available resources.",
                    differentiation = "Provide concrete aids & peer support for AE/BE learners; enrichment prompt for EE learners.",
                    documentStatus = "Draft"
                )
            )
        }
        fetchSchemesForSubject(scheme.subject)
    }

    fun preparePlanFromCarryOver(record: RecordOfWorkEntry) {
        val scheme = _uiState.value.schemes.firstOrNull {
            it.id == record.schemeId ||
                (it.className == record.className && it.subject == record.subject && it.weekNum == record.weekNum && it.lesson == record.lesson)
        }
        if (scheme != null) {
            preparePlanFromScheme(scheme)
            _uiState.update { current ->
                current.copy(
                    planForm = current.planForm.copy(
                        previousKnowledge = "Carry-over from ${record.week}${if (record.lesson.isNotBlank()) " L${record.lesson}" else ""} (${record.status}): ${record.reason.ifBlank { record.work }}",
                        intro = "Revisit pending work: ${record.nextAction.ifBlank { record.work }} (5 min).",
                        documentStatus = "Draft"
                    )
                )
            }
            return
        }
        val autoTime = timetableTimeForSubject(record.className, record.subject)
        _uiState.update {
            it.copy(
                planForm = PlanFormState(
                    subj = record.subject,
                    date = ElimuUtils.todayIso(),
                    time = autoTime,
                    schemeId = record.schemeId,
                    term = it.activeTerm,
                    weekNum = record.weekNum,
                    lessonNum = (record.lesson.toIntOrNull() ?: 1),
                    strand = record.strand.substringBefore(" \u203A ").trim(),
                    sub = record.subStrand.ifBlank { record.topic },
                    previousKnowledge = "Carry-over from ${record.week}${if (record.lesson.isNotBlank()) " L${record.lesson}" else ""} (${record.status}): ${record.reason.ifBlank { record.work }}",
                    intro = "Continue pending lesson work: ${record.nextAction.ifBlank { record.work }} (5 min).",
                    documentStatus = "Draft"
                )
            )
        }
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
        val autoTime = timetableTimeForSubject(_uiState.value.selectedClass, subj)
        _uiState.update {
            it.copy(
                planForm = PlanFormState(
                    subj = subj,
                    date = it.planForm.date.ifBlank { ElimuUtils.todayIso() },
                    time = it.planForm.time.ifBlank { autoTime },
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

    fun editLessonPlan(plan: LessonPlanEntry) {
        _uiState.update {
            it.copy(
                planForm = PlanFormState(
                    subj = plan.subject,
                    from = plan.schemeId,
                    date = plan.date.ifBlank { ElimuUtils.todayIso() },
                    time = plan.time,
                    boys = plan.boys,
                    girls = plan.girls,
                    strand = plan.strand,
                    sub = plan.subStrand,
                    outcomes = plan.outcomes,
                    kiq = plan.kiq,
                    comps = plan.competencies,
                    values = plan.values,
                    pcis = plan.pcis,
                    resources = plan.resources,
                    org = plan.organisation,
                    intro = plan.introduction,
                    dev = plan.development,
                    concl = plan.conclusion,
                    summary = plan.summary,
                    ext = plan.extendedActivities,
                    assess = plan.assessment,
                    reflect = plan.reflection,
                    schemeId = plan.schemeId,
                    term = plan.term,
                    weekNum = plan.weekNum,
                    lessonNum = plan.lessonNum,
                    previousKnowledge = plan.previousKnowledge,
                    differentiation = plan.differentiation,
                    documentStatus = plan.documentStatus,
                    editingId = plan.id
                )
            )
        }
    }

    fun cancelPlanEdit() {
        val current = _uiState.value
        val subj = current.planForm.subj.ifBlank { defaultCurriculumSubject(current.selectedClass) }
        _uiState.update {
            it.copy(planForm = PlanFormState(subj = subj, date = ElimuUtils.todayIso(), term = current.activeTerm))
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
        val resolvedSchemeId = f.schemeId.ifBlank { f.from }
        val isEdit = f.editingId.isNotBlank()
        val entry = LessonPlanEntry(
            id = if (isEdit) f.editingId else UUID.randomUUID().toString(),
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
            schemeId = resolvedSchemeId,
            term = f.term.ifBlank { s.activeTerm },
            weekNum = f.weekNum,
            lessonNum = f.lessonNum,
            syncStatus = "local",
            previousKnowledge = f.previousKnowledge.trim(),
            differentiation = f.differentiation.trim(),
            documentStatus = f.documentStatus.ifBlank { "Draft" }
        )
        _uiState.update { current ->
            val updatedList = if (isEdit) {
                current.lessonPlans.map { if (it.id == entry.id) entry else it }
            } else {
                listOf(entry) + current.lessonPlans
            }
            current.copy(
                lessonPlans = updatedList,
                planForm = PlanFormState(subj = subj, date = ElimuUtils.todayIso(), term = current.activeTerm)
            )
        }
        persistCurrentState()
        val client = backend
        if (client != null && s.backendConnected) {
            viewModelScope.launch {
                runCatching { client.syncLessonPlans(listOf(entry)) }
                    .onSuccess { res ->
                        if (!res.unsupported && entry.id in res.syncedIds) {
                            _uiState.update { cur ->
                                cur.copy(lessonPlans = cur.lessonPlans.map { if (it.id == entry.id) it.copy(syncStatus = "synced") else it })
                            }
                            persistCurrentState()
                            fetchSchemesForSubject(subj)
                            showToast(if (isEdit) "Lesson plan updated & synced" else "Lesson plan saved & synced")
                        } else {
                            showToast(if (isEdit) "Lesson plan updated locally" else "Lesson plan saved; queued for sync")
                        }
                    }
                    .onFailure {
                        showToast("Lesson plan saved locally; will sync when online")
                    }
            }
        } else {
            showToast(if (isEdit) "Lesson plan updated locally" else "Lesson plan saved offline")
        }
    }

    fun confirmLessonPlan(id: String) {
        var updatedEntry: LessonPlanEntry? = null
        _uiState.update { current ->
            current.copy(
                lessonPlans = current.lessonPlans.map { plan ->
                    if (plan.id == id) {
                        val nextStatus = if (plan.documentStatus == "Draft") "Confirmed" else "Endorsed"
                        plan.copy(documentStatus = nextStatus, syncStatus = "local").also { updatedEntry = it }
                    } else plan
                }
            )
        }
        persistCurrentState()
        val target = updatedEntry
        val client = backend
        if (target != null && client != null && _uiState.value.backendConnected) {
            viewModelScope.launch {
                runCatching { client.syncLessonPlans(listOf(target)) }
                    .onSuccess { res ->
                        if (!res.unsupported && target.id in res.syncedIds) {
                            _uiState.update { cur ->
                                cur.copy(lessonPlans = cur.lessonPlans.map { if (it.id == target.id) it.copy(syncStatus = "synced") else it })
                            }
                            persistCurrentState()
                        }
                    }
            }
        }
        showToast("Lesson plan status updated")
    }

    fun markLessonPlanTaught(plan: LessonPlanEntry, @Suppress("UNUSED_PARAMETER") onFallbackToEditor: (() -> Unit)? = null) {
        val current = _uiState.value
        val linkedScheme = current.schemes.firstOrNull { sc ->
            (plan.schemeId.isNotBlank() && sc.id == plan.schemeId) ||
                (sc.className == plan.className &&
                    sc.subject == plan.subject &&
                    plan.weekNum > 0 &&
                    sc.weekNum == plan.weekNum &&
                    sc.lesson.trim() == plan.lessonNum.toString())
        }
        val alreadyLogged = current.records.any { r ->
            (r.lessonPlanId.isNotBlank() && r.lessonPlanId == plan.id) ||
                (plan.schemeId.isNotBlank() && r.schemeId == plan.schemeId) ||
                (r.className == plan.className &&
                    r.subject == plan.subject &&
                    plan.weekNum > 0 &&
                    r.weekNum == plan.weekNum &&
                    r.lesson.trim() == plan.lessonNum.toString())
        }
        if (alreadyLogged) {
            showToast("Already logged in Record of Work")
            return
        }
        val today = ElimuUtils.todayIso()
        val counts = countsFor(today, plan.className)
        val classTotal = current.learnersForClass(plan.className).size
        val entry = ElimuUtils.createOfflineRecordOfWork(
            scheme = linkedScheme,
            plan = plan,
            dateIso = today,
            classSize = classTotal,
            absences = counts.absent.takeIf { counts.present + counts.absent > 0 }
        )
        val remarkText = "Fully covered on $today \u2014 ${entry.reflect}"
        _uiState.update { cur ->
            cur.copy(
                records = cur.records + entry,
                schemes = if (linkedScheme != null) {
                    cur.schemes.map { sc -> if (sc.id == linkedScheme.id) sc.copy(remarks = remarkText) else sc }
                } else cur.schemes
            )
        }
        persistCurrentState()

        val client = backend
        if (client != null && current.backendConnected) {
            val subjectId = CurriculumData.subjectsForClass(plan.className).firstOrNull { it.name == plan.subject }?.code
            viewModelScope.launch {
                val syncRes = runCatching { client.syncRecords(listOf(entry)) }
                syncRes.onSuccess { res ->
                    if (!res.unsupported && entry.id in res.syncedIds) {
                        _uiState.update { cur ->
                            cur.copy(records = cur.records.map { if (it.id == entry.id) it.copy(syncStatus = "synced") else it })
                        }
                        persistCurrentState()
                    }
                }
                if (linkedScheme != null && !subjectId.isNullOrBlank() &&
                    !linkedScheme.id.startsWith("local_") && !linkedScheme.id.startsWith("seed_")
                ) {
                    runCatching { client.saveScheme(linkedScheme.className, subjectId, linkedScheme.term, linkedScheme.copy(remarks = remarkText)) }
                }
                if (syncRes.isSuccess && syncRes.getOrNull()?.unsupported == false) {
                    fetchSchemesForSubject(plan.subject)
                    showToast("Marked taught & synced to Record of Work")
                } else {
                    showToast("Marked taught on device (queued for sync)")
                }
            }
        } else {
            showToast("Marked taught on device (will sync when online)")
        }
    }

    fun deleteLessonPlan(id: String) {
        _uiState.update { it.copy(lessonPlans = it.lessonPlans.filterNot { item -> item.id == id }) }
        persistCurrentState()
    }

    fun prepareRecordFromPlan(plan: LessonPlanEntry) {
        val strandJoined = if (plan.strand.isNotBlank()) "${plan.strand} \u203A ${plan.subStrand}" else plan.subStrand
        val wkNum = plan.weekNum.coerceAtLeast(1)
        val today = ElimuUtils.todayIso()
        val counts = countsFor(today, plan.className)
        val classTotal = _uiState.value.learnersForClass(plan.className).size
        _uiState.update {
            it.copy(
                recordForm = RecordFormState(
                    subj = plan.subject,
                    from = plan.id,
                    week = "Week $wkNum",
                    date = today,
                    status = "Fully covered",
                    schemeId = plan.schemeId,
                    lessonPlanId = plan.id,
                    topic = plan.subStrand.ifBlank { plan.strand },
                    subStrand = plan.subStrand,
                    weekNum = wkNum,
                    lesson = if (plan.lessonNum > 0) plan.lessonNum.toString() else "",
                    strand = strandJoined,
                    work = if (plan.subStrand.isNotBlank()) "Covered ${plan.subStrand}." else "",
                    reflect = plan.reflection,
                    classSize = classTotal.takeIf { it > 0 }?.toString().orEmpty(),
                    absences = counts.absent.takeIf { counts.present + counts.absent > 0 }?.toString().orEmpty(),
                    homework = plan.extendedActivities,
                    documentStatus = "Draft"
                )
            )
        }
        fetchSchemesForSubject(plan.subject)
    }

    fun prepareRecordFromScheme(scheme: SchemeEntry) {
        val strandJoined = if (scheme.strand.isNotBlank()) "${scheme.strand} \u203A ${scheme.subStrand}" else scheme.subStrand
        val wkNum = scheme.weekNum.coerceAtLeast(1)
        val today = ElimuUtils.todayIso()
        val counts = countsFor(today, scheme.className)
        val classTotal = _uiState.value.learnersForClass(scheme.className).size
        _uiState.update {
            it.copy(
                recordForm = RecordFormState(
                    subj = scheme.subject,
                    from = "",
                    week = "Week $wkNum",
                    date = today,
                    status = "Fully covered",
                    schemeId = scheme.id,
                    lessonPlanId = "",
                    topic = scheme.subStrand.ifBlank { scheme.strand },
                    subStrand = scheme.subStrand,
                    weekNum = wkNum,
                    lesson = scheme.lesson,
                    strand = strandJoined,
                    work = if (scheme.subStrand.isNotBlank()) "Covered ${scheme.subStrand}." else "",
                    reflect = scheme.remarks,
                    classSize = classTotal.takeIf { it > 0 }?.toString().orEmpty(),
                    absences = counts.absent.takeIf { counts.present + counts.absent > 0 }?.toString().orEmpty(),
                    documentStatus = "Draft"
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
        val cls = _uiState.value.selectedClass
        val today = ElimuUtils.todayIso()
        val counts = countsFor(today, cls)
        val classTotal = _uiState.value.learnersForClass(cls).size
        _uiState.update {
            it.copy(
                recordForm = RecordFormState(
                    subj = subj,
                    date = it.recordForm.date.ifBlank { today },
                    status = "Fully covered",
                    classSize = it.recordForm.classSize.ifBlank { classTotal.takeIf { n -> n > 0 }?.toString().orEmpty() },
                    absences = it.recordForm.absences.ifBlank { counts.absent.takeIf { counts.present + counts.absent > 0 }?.toString().orEmpty() }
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

    fun editRecord(record: RecordOfWorkEntry) {
        _uiState.update {
            it.copy(
                recordForm = RecordFormState(
                    subj = record.subject,
                    from = record.lessonPlanId,
                    week = record.week.ifBlank { "Week ${record.weekNum.coerceAtLeast(1)}" },
                    weekNum = record.weekNum,
                    date = record.date.ifBlank { ElimuUtils.todayIso() },
                    lesson = record.lesson,
                    status = record.status.ifBlank { "Fully covered" },
                    strand = record.strand,
                    work = record.work,
                    reflect = record.reflect,
                    schemeId = record.schemeId,
                    lessonPlanId = record.lessonPlanId,
                    topic = record.topic,
                    subStrand = record.subStrand,
                    classSize = record.classSize,
                    absences = record.absences,
                    homework = record.homework,
                    reason = record.reason,
                    nextAction = record.nextAction,
                    documentStatus = record.documentStatus,
                    editingId = record.id
                )
            )
        }
    }

    fun cancelRecordEdit() {
        val s = _uiState.value
        val subj = s.recordForm.subj.ifBlank { defaultCurriculumSubject(s.selectedClass) }
        _uiState.update {
            it.copy(recordForm = RecordFormState(subj = subj, date = ElimuUtils.todayIso(), status = "Fully covered"))
        }
    }

    fun addRecord() {
        val s = _uiState.value
        val f = s.recordForm
        if (f.work.isBlank() && f.reflect.isBlank() && f.reason.isBlank()) {
            showToast("Write the work covered or reason first")
            return
        }
        val subj = f.subj.ifBlank { defaultCurriculumSubject(s.selectedClass) }
        val wk = f.week.ifBlank { "Week 1" }
        val wn = wk.removePrefix("Week ").toIntOrNull() ?: f.weekNum.coerceAtLeast(1)
        val resolvedStatus = f.status.ifBlank { "Fully covered" }
        val isEdit = f.editingId.isNotBlank()
        val existing = if (isEdit) s.records.firstOrNull { it.id == f.editingId } else null
        val entry = RecordOfWorkEntry(
            id = if (isEdit) f.editingId else UUID.randomUUID().toString(),
            className = s.selectedClass,
            subject = subj,
            week = wk,
            weekNum = wn,
            date = f.date.ifBlank { ElimuUtils.todayIso() },
            lesson = f.lesson.trim(),
            status = resolvedStatus,
            strand = f.strand.trim(),
            work = f.work.trim(),
            reflect = f.reflect.trim(),
            signed = existing?.signed.orEmpty(),
            schemeId = f.schemeId,
            lessonPlanId = f.lessonPlanId,
            topic = f.topic.ifBlank { f.subStrand.ifBlank { f.work } },
            subStrand = f.subStrand,
            classSize = f.classSize,
            absences = f.absences,
            homework = f.homework,
            syncStatus = "local",
            reason = f.reason.trim(),
            nextAction = f.nextAction.trim(),
            documentStatus = f.documentStatus.ifBlank { "Draft" },
            reviewStatus = if (existing?.reviewStatus.orEmpty().isNotBlank()) "pending" else "",
            reviewComment = if (existing?.reviewStatus.equals("returned", ignoreCase = true)) "" else existing?.reviewComment.orEmpty()
        )
        val remarkText = buildString {
            append("${entry.status} on ${entry.date}")
            if (entry.reason.isNotBlank()) append(" (${entry.reason})")
            if (entry.nextAction.isNotBlank()) append(" \u00B7 Next: ${entry.nextAction}")
            else if (entry.reflect.isNotBlank()) append(" \u2014 ${entry.reflect}")
        }
        val linkedScheme = f.schemeId.takeIf { it.isNotBlank() }?.let { sid -> s.schemes.firstOrNull { it.id == sid } }
        _uiState.update { current ->
            val updatedSchemes = if (linkedScheme != null) {
                current.schemes.map { sc -> if (sc.id == linkedScheme.id) sc.copy(remarks = remarkText) else sc }
            } else {
                current.schemes
            }
            val updatedRecords = if (isEdit) {
                current.records.map { if (it.id == entry.id) entry else it }
            } else {
                current.records + entry
            }
            current.copy(
                records = updatedRecords,
                schemes = updatedSchemes,
                recordForm = RecordFormState(subj = subj, date = ElimuUtils.todayIso(), status = "Fully covered")
            )
        }
        persistCurrentState()
        val client = backend
        if (client != null && s.backendConnected) {
            val subjectId = CurriculumData.subjectsForClass(s.selectedClass).firstOrNull { it.name == subj }?.code
            viewModelScope.launch {
                val syncRes = runCatching { client.syncRecords(listOf(entry)) }
                syncRes.onSuccess { res ->
                    if (!res.unsupported && entry.id in res.syncedIds) {
                        _uiState.update { cur ->
                            cur.copy(records = cur.records.map { if (it.id == entry.id) it.copy(syncStatus = "synced") else it })
                        }
                        persistCurrentState()
                    }
                }
                if (linkedScheme != null && !subjectId.isNullOrBlank() &&
                    !linkedScheme.id.startsWith("local_") && !linkedScheme.id.startsWith("seed_")
                ) {
                    runCatching {
                        client.saveScheme(s.selectedClass, subjectId, linkedScheme.term, linkedScheme.copy(remarks = remarkText))
                    }.onFailure { err ->
                        showToast("Record saved locally; scheme remark sync failed (${err.message ?: "check connection"})")
                    }
                }
                if (syncRes.isSuccess && syncRes.getOrNull()?.unsupported == false) {
                    fetchSchemesForSubject(subj)
                }
            }
        }
        showToast(
            when {
                ElimuUtils.needsCarryOverStatus(entry.status) -> "Saved (${entry.status}). Carry remaining work into your next lesson plan."
                linkedScheme != null -> "Record saved & scheme coverage updated"
                else -> if (isEdit) "Record updated" else "Record saved on this device"
            }
        )
    }

    fun signRecord(id: String) {
        val user = _uiState.value.user ?: "Teacher"
        val stamp = "$user, ${ElimuUtils.todayDisplay()}"
        var signedEntry: RecordOfWorkEntry? = null
        _uiState.update { state ->
            state.copy(
                records = state.records.map { item ->
                    if (item.id == id) {
                        item.copy(signed = stamp, documentStatus = "Confirmed", syncStatus = "local").also { signedEntry = it }
                    } else item
                }
            )
        }
        persistCurrentState()
        val target = signedEntry
        val client = backend
        if (target != null && client != null && _uiState.value.backendConnected) {
            viewModelScope.launch {
                runCatching { client.syncRecords(listOf(target)) }
                    .onSuccess { res ->
                        if (!res.unsupported && target.id in res.syncedIds) {
                            _uiState.update { cur ->
                                cur.copy(records = cur.records.map { if (it.id == target.id) it.copy(syncStatus = "synced") else it })
                            }
                            persistCurrentState()
                        }
                    }
            }
        }
        showToast("Record confirmed & signed")
    }

    fun reviewRecordOfWork(record: RecordOfWorkEntry, decision: String, comment: String) {
        val cleanComment = comment.trim()
        if (decision == "returned" && cleanComment.isBlank()) {
            showToast("Add a comment explaining what needs correction before returning")
            return
        }
        val client = backend
        if (client == null || !_uiState.value.backendConnected) {
            showToast("Connect to the school backend to submit HOD review")
            return
        }
        viewModelScope.launch {
            runCatching { client.reviewRecordOfWork(record.id, decision, cleanComment) }
                .onSuccess { res ->
                    if (res.unsupported) {
                        showToast("Backend HOD review endpoint is not published yet")
                    } else {
                        _uiState.update { cur ->
                            cur.copy(
                                records = cur.records.map { item ->
                                    if (item.id == record.id) {
                                        item.copy(
                                            reviewStatus = decision,
                                            reviewComment = cleanComment,
                                            documentStatus = if (decision == "approved") "Endorsed" else "Draft"
                                        )
                                    } else item
                                }
                            )
                        }
                        persistCurrentState()
                        fetchSchemesForSubject(record.subject)
                        showToast(if (decision == "approved") "Record approved" else "Record returned for revision")
                    }
                }
                .onFailure { err ->
                    showToast(err.message ?: "HOD review failed")
                }
        }
    }

    fun deleteRecord(id: String) {
        _uiState.update { it.copy(records = it.records.filterNot { item -> item.id == id }) }
        persistCurrentState()
    }

    // --- Report Cards, Pathway Readiness & Remediation Support ---
    fun reportCardSummary(learnerIndex: Int): ReportCardSummary {
        val s = _uiState.value
        val cls = s.selectedClass
        val grade = ElimuUtils.gradeOf(cls)
        val learner = s.learnersForClass(cls).getOrNull(learnerIndex)
            ?: return ReportCardSummary(emptyList(), null, "", 0, 0, 0)
        var total = 0
        var count = 0
        var sbaTotal = 0
        var sbaCount = 0
        val sbaRows = mutableListOf<Pair<String, Int?>>()
        val weakAreas = mutableListOf<String>()

        val rows = CurriculumData.subjectsForClass(cls).map { sj ->
            val score = s.marks[ElimuUtils.markKey(cls, learner.id, sj.code)]
            val sba = s.sbaMarks[ElimuUtils.markKey(cls, learner.id, sj.code)]
            if (score != null) {
                total += score
                count++
                if (ElimuUtils.performanceLevel(score) in setOf("AE", "BE")) {
                    weakAreas.add(sj.name)
                }
            }
            if (sba != null) {
                sbaTotal += sba
                sbaCount++
            }
            sbaRows.add(sj.name to sba)
            sj.name to score
        }

        val avg = if (count > 0) (total.toFloat() / count).roundToInt() else null
        val sbaAvg = if (sbaCount > 0) (sbaTotal.toFloat() / sbaCount).roundToInt() else null
        val suffix = "|$cls|${learner.id}"
        var presentDays = 0
        var recordedDays = 0
        s.attendance.forEach { (k, v) ->
            if (k.endsWith(suffix)) {
                recordedDays++
                if (v == AttendanceStatus.PRESENT) presentDays++
            }
        }
        val pct = if (recordedDays > 0) (presentDays.toFloat() / recordedDays * 100f).roundToInt() else 0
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
        learnerEvidence.forEach { ev ->
            if (ev.level.startsWith("AE") || ev.level.startsWith("BE")) {
                val area = ev.learningArea.ifBlank { "Learning skills" }
                if (area !in weakAreas) weakAreas.add(area)
            }
        }
        val comps = learnerEvidence.map { it.competency.trim() }.filter { it.isNotBlank() }.distinct()
        val vals = learnerEvidence.map { it.value.trim() }.filter { it.isNotBlank() }.distinct()

        val isJuniorSchool = grade in setOf("Grade 7", "Grade 8", "Grade 9")
        val pathwaySummary = if (isJuniorSchool) {
            val stemScores = rows.filter { (name, score) -> score != null && CurriculumData.pathwayCategoryFor(name) == "STEM" }.mapNotNull { it.second }
            val socialScores = rows.filter { (name, score) -> score != null && CurriculumData.pathwayCategoryFor(name) == "Social Sciences" }.mapNotNull { it.second }
            val artsScores = rows.filter { (name, score) -> score != null && CurriculumData.pathwayCategoryFor(name) == "Arts & Sports Science" }.mapNotNull { it.second }
            val stemAvg = if (stemScores.isNotEmpty()) stemScores.average().roundToInt() else null
            val socialAvg = if (socialScores.isNotEmpty()) socialScores.average().roundToInt() else null
            val artsAvg = if (artsScores.isNotEmpty()) artsScores.average().roundToInt() else null
            val candidates = listOfNotNull(
                stemAvg?.let { "STEM" to it },
                socialAvg?.let { "Social Sciences" to it },
                artsAvg?.let { "Arts & Sports Science" to it }
            )
            val best = candidates.maxByOrNull { it.second }?.first ?: "Explore across pathways"
            val projected = if (avg != null && sbaAvg != null) (avg * 0.8f + sbaAvg * 0.2f).roundToInt() else avg
            CbePathwaySummary(
                stemAvg = stemAvg,
                socialAvg = socialAvg,
                artsAvg = artsAvg,
                recommendedPathway = best,
                cslCount = learnerEvidence.count { it.isCsl },
                sbaAvg = sbaAvg,
                kjseaProjectedAvg = projected
            )
        } else null

        val tips = weakAreas.flatMap { area ->
            CurriculumData.remediationSuggestionsFor(grade, area).take(2)
        }.distinct().take(4)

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
            demonstratedValues = vals,
            subBand = ElimuUtils.subBandLevel(avg),
            sbaRows = sbaRows,
            pathwaySummary = pathwaySummary,
            weakAreas = weakAreas,
            remediationTips = tips
        )
    }

    fun learnersNeedingSupport(className: String = _uiState.value.selectedClass): List<SupportLearnerSummary> {
        val learners = _uiState.value.learnersForClass(className)
        val grade = ElimuUtils.gradeOf(className)
        return learners.mapIndexedNotNull { idx, learner ->
            val summary = reportCardSummaryForClass(className, idx, learner)
            val needsHelp = summary.overallLevel in setOf("AE", "BE") || summary.weakAreas.isNotEmpty()
            if (!needsHelp) return@mapIndexedNotNull null
            val tips = summary.remediationTips.ifEmpty {
                summary.weakAreas.flatMap { area -> CurriculumData.remediationSuggestionsFor(grade, area) }.distinct().take(3)
            }
            SupportLearnerSummary(
                learnerIndex = idx,
                learnerId = learner.id,
                learnerName = learner.name,
                average = summary.average,
                overallLevel = summary.overallLevel,
                subBand = summary.subBand,
                weakAreas = summary.weakAreas,
                suggestedActivities = tips,
                attendancePercent = summary.attendancePercent
            )
        }.sortedWith(
            compareBy<SupportLearnerSummary> {
                when (it.overallLevel) {
                    "BE" -> 0
                    "AE" -> 1
                    else -> 2
                }
            }.thenBy { it.average ?: 100 }
        )
    }

    private fun reportCardSummaryForClass(className: String, learnerIndex: Int, learner: BackendLearner): ReportCardSummary {
        val s = _uiState.value
        var total = 0
        var count = 0
        val weakAreas = mutableListOf<String>()
        val rows = CurriculumData.subjectsForClass(className).map { sj ->
            val score = s.marks[ElimuUtils.markKey(className, learner.id, sj.code)]
            if (score != null) {
                total += score
                count++
                if (ElimuUtils.performanceLevel(score) in setOf("AE", "BE")) weakAreas.add(sj.name)
            }
            sj.name to score
        }
        val avg = if (count > 0) (total.toFloat() / count).roundToInt() else null
        val suffix = "|$className|${learner.id}"
        var presentDays = 0
        var recordedDays = 0
        s.attendance.forEach { (k, v) ->
            if (k.endsWith(suffix)) {
                recordedDays++
                if (v == AttendanceStatus.PRESENT) presentDays++
            }
        }
        val pct = if (recordedDays > 0) (presentDays.toFloat() / recordedDays * 100f).roundToInt() else 0
        val learnerEvidence = s.evidence.filter { ev ->
            ev.className == className && ((ev.learnerId.isNotBlank() && ev.learnerId == learner.id) || (ev.learnerId.isBlank() && ev.learnerName == learner.name))
        }
        learnerEvidence.forEach { ev ->
            if ((ev.level.startsWith("AE") || ev.level.startsWith("BE")) && ev.learningArea.isNotBlank() && ev.learningArea !in weakAreas) {
                weakAreas.add(ev.learningArea)
            }
        }
        val grade = ElimuUtils.gradeOf(className)
        val tips = weakAreas.flatMap { CurriculumData.remediationSuggestionsFor(grade, it).take(2) }.distinct().take(3)
        return ReportCardSummary(
            subjectRows = rows,
            average = avg,
            overallLevel = ElimuUtils.performanceLevel(avg),
            presentDays = presentDays,
            recordedDays = recordedDays,
            attendancePercent = pct,
            weakAreas = weakAreas,
            remediationTips = tips,
            subBand = ElimuUtils.subBandLevel(avg)
        )
    }

    fun syncPendingClassroomWork(quiet: Boolean = false) {
        val client = backend
        if (client == null || !_uiState.value.backendConnected) {
            if (!quiet) showToast("Sign in to the school server to synchronize classroom records")
            return
        }
        val s = _uiState.value
        val plansToSync = s.lessonPlans.filter { it.syncStatus != "synced" }
        val recordsToSync = s.records.filter { it.syncStatus != "synced" }
        val evidenceToSync = s.evidence.filter { it.syncStatus != "synced" }
        val evidenceWithLocalPhotos = evidenceToSync.filter { it.photoPath.isNotBlank() }
        val evidenceWithoutPhotos = evidenceToSync.filter { it.photoPath.isBlank() }
        val obsToSync = s.observations.filter { it.syncStatus != "synced" }
        if (plansToSync.isEmpty() && recordsToSync.isEmpty() && evidenceWithoutPhotos.isEmpty() && obsToSync.isEmpty()) {
            if (!quiet) {
                if (evidenceWithLocalPhotos.isNotEmpty()) {
                    showToast("Evidence text is ready, but photo attachments remain on this device")
                } else {
                    showToast("All classroom records are up to date")
                }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingWork = true) }
            runCatching {
                val pRes = client.syncLessonPlans(plansToSync)
                val rRes = client.syncRecords(recordsToSync)
                val eRes = client.syncEvidence(evidenceToSync)
                val oRes = client.syncObservations(obsToSync)
                _uiState.update { cur ->
                    cur.copy(
                        isSyncingWork = false,
                        lessonPlans = if (!pRes.unsupported) cur.lessonPlans.map { if (it.id in pRes.syncedIds) it.copy(syncStatus = "synced") else it } else cur.lessonPlans,
                        records = if (!rRes.unsupported) cur.records.map { if (it.id in rRes.syncedIds) it.copy(syncStatus = "synced") else it } else cur.records,
                        evidence = if (!eRes.unsupported) cur.evidence.map { if (it.id in eRes.syncedIds) it.copy(syncStatus = "synced") else it } else cur.evidence,
                        observations = if (!oRes.unsupported) cur.observations.map { if (it.id in oRes.syncedIds) it.copy(syncStatus = "synced") else it } else cur.observations
                    )
                }
                persistCurrentState()
                val syncedTotal = pRes.syncedCount + rRes.syncedCount + eRes.syncedCount + oRes.syncedCount
                val anyUnsupported = pRes.unsupported || rRes.unsupported || eRes.unsupported || oRes.unsupported
                if (!quiet || syncedTotal > 0) {
                    when {
                        syncedTotal > 0 && evidenceWithLocalPhotos.isNotEmpty() -> showToast("Synced $syncedTotal items; evidence photos remain on this device")
                        syncedTotal > 0 && !anyUnsupported -> showToast("Synchronized $syncedTotal classroom items to school server")
                        syncedTotal > 0 -> showToast("Synced $syncedTotal items; some record types kept safely on device")
                        evidenceWithLocalPhotos.isNotEmpty() -> showToast("Evidence photos remain on this device; no photo upload is available yet")
                        else -> showToast("School server does not yet support offline plan/portfolio sync; kept safely on device")
                    }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isSyncingWork = false) }
                if (!quiet) showToast("Sync paused: ${err.message ?: "check your connection"}")
            }
        }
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
