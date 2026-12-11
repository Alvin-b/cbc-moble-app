package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.elimuDataStore: DataStore<Preferences> by preferencesDataStore(name = "elimutrack_prefs")

data class SyncOutboxItem(val kind: String, val key: String, val learnerId: String, val day: String = "", val subjectId: String = "", val value: Int = 0, val status: String = "pending", val error: String = "", val payload: String = "")

data class PersistedAppState(
    val user: String? = null,
    val accountId: String? = null,
    val backendUrl: String = "",
    val serverStreams: List<String> = emptyList(),
    val teacherServices: Set<String> = emptySet(),
    val serverLearners: List<BackendLearner> = emptyList(),
    val selectedClass: String = "Grade 7 Eta",
    val selectedSubjectCode: String = CurriculumData.subjects.first().code,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val attendance: Map<String, AttendanceStatus> = if (BuildConfig.DEBUG) CurriculumData.seedAttendance() else emptyMap(),
    val marks: Map<String, Int?> = if (BuildConfig.DEBUG) CurriculumData.seedMarks() else emptyMap(),
    val sbaMarks: Map<String, Int?> = emptyMap(),
    val observations: List<ObservationItem> = emptyList(),
    val evidence: List<EvidenceItem> = emptyList(),
    val schemes: List<SchemeEntry> = emptyList(),
    val lessonPlans: List<LessonPlanEntry> = emptyList(),
    val records: List<RecordOfWorkEntry> = emptyList(),
    val timetable: List<TimetableEntry> = if (BuildConfig.DEBUG) CurriculumData.seedEditableTimetable() else emptyList(),
    val reportComments: Map<String, String> = emptyMap(),
    val activeTerm: String = ElimuUtils.currentTermLabel(),
    val syncOutbox: List<SyncOutboxItem> = emptyList()
)

class ElimuRepository(private val context: Context) {
    private val stateCodec = EncryptedStateCodec(context)
    private val saveMutex = Mutex()

    private object Keys {
        val STATE_JSON = stringPreferencesKey("elimu_state_v1")
    }

    suspend fun loadState(): PersistedAppState {
        val prefs = context.elimuDataStore.data.first()
        val raw = prefs[Keys.STATE_JSON] ?: return PersistedAppState()
        return if (raw.startsWith(EncryptedStateCodec.PREFIX)) {
            runCatching { decodeState(withContext(Dispatchers.IO) { stateCodec.decrypt(raw) }) }
                .getOrElse {
                    withContext(Dispatchers.IO) { stateCodec.deleteKey() }
                    context.elimuDataStore.edit { it.remove(Keys.STATE_JSON) }
                    PersistedAppState()
                }
        } else {
            // Migrate pre-encryption app state before exposing it to the UI. If migration fails,
            // discard the legacy cleartext value rather than continuing to store/read it.
            val legacy = runCatching { decodeState(raw) }.getOrNull()
            if (legacy == null) {
                context.elimuDataStore.edit { it.remove(Keys.STATE_JSON) }
                PersistedAppState()
            } else {
                runCatching { saveState(legacy) }.fold(
                    onSuccess = { legacy },
                    onFailure = {
                        context.elimuDataStore.edit { it.remove(Keys.STATE_JSON) }
                        PersistedAppState()
                    }
                )
            }
        }
    }

    suspend fun saveState(state: PersistedAppState) {
        saveMutex.withLock {
            val serialized = encodeState(state)
            val encoded = withContext(Dispatchers.IO) { stateCodec.encrypt(serialized) }
            context.elimuDataStore.edit { prefs ->
                prefs[Keys.STATE_JSON] = encoded
            }
        }
    }

    private fun encodeState(state: PersistedAppState): String {
        val root = JSONObject()
        if (state.user != null) root.put("user", state.user)
        if (state.accountId != null) root.put("accountId", state.accountId)
        root.put("backendUrl", state.backendUrl)
        root.put("serverStreams", JSONArray(state.serverStreams))
        root.put("teacherServices", JSONArray(state.teacherServices.toList()))
        root.put("serverLearners", JSONArray().apply { state.serverLearners.forEach { learner ->
            put(JSONObject().put("id", learner.id).put("name", learner.name).put("stream", learner.stream).put("gradeLevel", learner.gradeLevel))
        } })
        root.put("selectedClass", state.selectedClass)
        root.put("selectedSubjectCode", state.selectedSubjectCode)
        root.put("activeTerm", state.activeTerm)
        root.put("syncOutbox", JSONArray().apply { state.syncOutbox.forEach { item -> put(JSONObject().put("kind", item.kind).put("key", item.key).put("learnerId", item.learnerId).put("day", item.day).put("subjectId", item.subjectId).put("value", item.value).put("status", item.status).put("error", item.error).put("payload", item.payload)) } })
        root.put("themeMode", state.themeMode.name)

        val attObj = JSONObject()
        state.attendance.forEach { (k, v) -> attObj.put(k, v.code) }
        root.put("attendance", attObj)

        val marksObj = JSONObject()
        state.marks.forEach { (k, v) ->
            if (v != null) marksObj.put(k, v) else marksObj.put(k, JSONObject.NULL)
        }
        root.put("marks", marksObj)

        val sbaObj = JSONObject()
        state.sbaMarks.forEach { (k, v) ->
            if (v != null) sbaObj.put(k, v) else sbaObj.put(k, JSONObject.NULL)
        }
        root.put("sbaMarks", sbaObj)

        val obsArr = JSONArray()
        state.observations.forEach { o ->
            obsArr.put(
                JSONObject().apply {
                    put("id", o.id)
                    put("className", o.className)
                    put("learnerName", o.learnerName)
                    put("learnerId", o.learnerId)
                    put("note", o.note)
                    put("dateDisplay", o.dateDisplay)
                    put("category", o.category)
                    put("syncStatus", o.syncStatus)
                    put("day", o.day)
                }
            )
        }
        root.put("observations", obsArr)

        val evidenceArr = JSONArray()
        state.evidence.forEach { item ->
            evidenceArr.put(JSONObject().apply {
                put("id", item.id)
                put("className", item.className)
                put("learnerName", item.learnerName)
                put("learnerId", item.learnerId)
                put("learningArea", item.learningArea)
                put("activity", item.activity)
                put("tool", item.tool)
                put("competency", item.competency)
                put("value", item.value)
                put("level", item.level)
                put("evidence", item.evidence)
                put("feedback", item.feedback)
                put("reflection", item.reflection)
                put("nextStep", item.nextStep)
                put("date", item.date)
                put("syncStatus", item.syncStatus)
                put("photoPath", item.photoPath)
                put("isCsl", item.isCsl)
                put("criteriaSummary", item.criteriaSummary)
            })
        }
        root.put("evidence", evidenceArr)

        val schArr = JSONArray()
        state.schemes.forEach { s ->
            schArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("className", s.className)
                    put("subject", s.subject)
                    put("week", s.week)
                    put("weekNum", s.weekNum)
                    put("lesson", s.lesson)
                    put("strand", s.strand)
                    put("subStrand", s.subStrand)
                    put("outcomes", s.outcomes)
                    put("experiences", s.experiences)
                    put("kiq", s.kiq)
                    put("resources", s.resources)
                    put("assessment", s.assessment)
                    if (s.curriculumId != null) put("curriculumId", s.curriculumId)
                    put("term", s.term)
                    put("remarks", s.remarks)
                }
            )
        }
        root.put("schemes", schArr)

        val plArr = JSONArray()
        state.lessonPlans.forEach { p ->
            plArr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("className", p.className)
                    put("subject", p.subject)
                    put("date", p.date)
                    put("time", p.time)
                    put("boys", p.boys)
                    put("girls", p.girls)
                    put("strand", p.strand)
                    put("subStrand", p.subStrand)
                    put("outcomes", p.outcomes)
                    put("kiq", p.kiq)
                    put("competencies", p.competencies)
                    put("values", p.values)
                    put("pcis", p.pcis)
                    put("resources", p.resources)
                    put("organisation", p.organisation)
                    put("introduction", p.introduction)
                    put("development", p.development)
                    put("conclusion", p.conclusion)
                    put("summary", p.summary)
                    put("extendedActivities", p.extendedActivities)
                    put("assessment", p.assessment)
                    put("reflection", p.reflection)
                    put("schemeId", p.schemeId)
                    put("term", p.term)
                    put("weekNum", p.weekNum)
                    put("lessonNum", p.lessonNum)
                    put("syncStatus", p.syncStatus)
                    put("previousKnowledge", p.previousKnowledge)
                    put("differentiation", p.differentiation)
                    put("documentStatus", p.documentStatus)
                }
            )
        }
        root.put("lessonPlans", plArr)

        val recArr = JSONArray()
        state.records.forEach { r ->
            recArr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("className", r.className)
                    put("subject", r.subject)
                    put("week", r.week)
                    put("weekNum", r.weekNum)
                    put("date", r.date)
                    put("lesson", r.lesson)
                    put("status", r.status)
                    put("strand", r.strand)
                    put("work", r.work)
                    put("reflect", r.reflect)
                    put("signed", r.signed)
                    put("schemeId", r.schemeId)
                    put("lessonPlanId", r.lessonPlanId)
                    put("topic", r.topic)
                    put("subStrand", r.subStrand)
                    put("classSize", r.classSize)
                    put("absences", r.absences)
                    put("homework", r.homework)
                    put("syncStatus", r.syncStatus)
                    put("reason", r.reason)
                    put("nextAction", r.nextAction)
                    put("documentStatus", r.documentStatus)
                    put("reviewStatus", r.reviewStatus)
                    put("reviewComment", r.reviewComment)
                }
            )
        }
        root.put("records", recArr)

        val timetableArr = JSONArray()
        state.timetable.forEach { t ->
            timetableArr.put(
                JSONObject().apply {
                    put("className", t.className)
                    put("day", t.day)
                    put("period", t.period)
                    put("time", t.time)
                    put("subject", t.subject)
                }
            )
        }
        root.put("timetable", timetableArr)
        root.put("timetableVersion", 2)

        val rcmObj = JSONObject()
        state.reportComments.forEach { (k, v) -> rcmObj.put(k, v) }
        root.put("reportComments", rcmObj)

        return root.toString()
    }

    private fun decodeState(raw: String): PersistedAppState {
        val root = JSONObject(raw)
        val user = if (root.has("user") && !root.isNull("user")) root.getString("user") else null
        val accountId = if (root.has("accountId") && !root.isNull("accountId")) root.getString("accountId") else null
        val backendUrl = root.optString("backendUrl", "")
        val serverStreams = root.optJSONArray("serverStreams").toStringList()
        val teacherServices = root.optJSONArray("teacherServices").toStringList().toSet()
        val serverLearners = root.optJSONArray("serverLearners").let { arr ->
            if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { i ->
                val learner = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = learner.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
                val name = learner.optString("name").takeIf(String::isNotBlank) ?: return@mapNotNull null
                BackendLearner(id, name, learner.optString("stream"), learner.optString("gradeLevel"))
            }
        }
        val selectedClass = root.optString("selectedClass", "Grade 7 Eta")
            .takeIf { it in CurriculumData.learnersByClass || it in serverStreams } ?: "Grade 7 Eta"
        val selectedSubjectCode = root.optString("selectedSubjectCode", "math")
        val syncOutbox = root.optJSONArray("syncOutbox")?.let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { SyncOutboxItem(it.optString("kind"), it.optString("key"), it.optString("learnerId"), it.optString("day"), it.optString("subjectId"), it.optInt("value"), it.optString("status", "pending"), it.optString("error"), it.optString("payload")) } } } ?: emptyList()
        val activeTerm = root.optString("activeTerm", ElimuUtils.currentTermLabel())
            .ifBlank { ElimuUtils.currentTermLabel() }
        val themeMode = runCatching {
            ThemeMode.valueOf(root.optString("themeMode", ThemeMode.SYSTEM.name))
        }.getOrDefault(ThemeMode.SYSTEM)

        val att = LinkedHashMap<String, AttendanceStatus>()
        if (root.has("attendance")) {
            val attObj = root.getJSONObject("attendance")
            attObj.keys().forEach { k ->
                val code = attObj.optString(k)
                AttendanceStatus.entries.firstOrNull { it.code == code }?.let { att[k] = it }
            }
            if (BuildConfig.DEBUG) {
                val seededAtt = CurriculumData.seedAttendance()
                CurriculumData.classNames.forEach { cls ->
                    val hasAnyForClass = att.keys.any { it.contains("|$cls|") }
                    if (!hasAnyForClass) {
                        seededAtt.forEach { (k, v) ->
                            if (k.contains("|$cls|")) att[k] = v
                        }
                    }
                }
            }
        } else if (BuildConfig.DEBUG) {
            att.putAll(CurriculumData.seedAttendance())
        }

        val marks = LinkedHashMap<String, Int?>()
        if (root.has("marks")) {
            val marksObj = root.getJSONObject("marks")
            marksObj.keys().forEach { k ->
                marks[k] = if (marksObj.isNull(k)) null else marksObj.optInt(k)
            }
            if (BuildConfig.DEBUG) {
                CurriculumData.seedMarks().forEach { (k, v) ->
                    if (!marks.containsKey(k)) {
                        marks[k] = v
                    }
                }
            }
        } else if (BuildConfig.DEBUG) {
            marks.putAll(CurriculumData.seedMarks())
        }

        val sbaMarks = LinkedHashMap<String, Int?>()
        if (root.has("sbaMarks")) {
            val sbaObj = root.getJSONObject("sbaMarks")
            sbaObj.keys().forEach { k ->
                sbaMarks[k] = if (sbaObj.isNull(k)) null else sbaObj.optInt(k)
            }
        }

        val observations = mutableListOf<ObservationItem>()
        if (root.has("observations")) {
            val arr = root.getJSONArray("observations")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                observations.add(
                    ObservationItem(
                        id = o.optString("id"),
                        className = o.optString("className"),
                        learnerName = o.optString("learnerName"),
                        note = o.optString("note"),
                        dateDisplay = o.optString("dateDisplay"),
                        learnerId = o.optString("learnerId"),
                        category = o.optString("category"),
                        syncStatus = o.optString("syncStatus", "local"),
                        day = o.optString("day")
                    )
                )
            }
        }

        val evidence = mutableListOf<EvidenceItem>()
        if (root.has("evidence")) {
            val arr = root.getJSONArray("evidence")
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                evidence.add(EvidenceItem(
                    id = item.optString("id"),
                    className = item.optString("className"),
                    learnerName = item.optString("learnerName"),
                    learningArea = item.optString("learningArea"),
                    activity = item.optString("activity"),
                    tool = item.optString("tool"),
                    competency = item.optString("competency"),
                    value = item.optString("value"),
                    level = item.optString("level"),
                    evidence = item.optString("evidence"),
                    feedback = item.optString("feedback"),
                    reflection = item.optString("reflection"),
                    nextStep = item.optString("nextStep"),
                    date = item.optString("date"),
                    syncStatus = item.optString("syncStatus", "local"),
                    learnerId = item.optString("learnerId"),
                    photoPath = item.optString("photoPath"),
                    isCsl = item.optBoolean("isCsl", false),
                    criteriaSummary = item.optString("criteriaSummary")
                ))
            }
        }

        val schemes = mutableListOf<SchemeEntry>()
        if (root.has("schemes")) {
            val arr = root.getJSONArray("schemes")
            for (i in 0 until arr.length()) {
                val s = arr.getJSONObject(i)
                schemes.add(
                    SchemeEntry(
                        id = s.optString("id"),
                        className = s.optString("className"),
                        subject = s.optString("subject"),
                        week = s.optString("week"),
                        weekNum = s.optInt("weekNum"),
                        lesson = s.optString("lesson"),
                        strand = s.optString("strand"),
                        subStrand = s.optString("subStrand"),
                        outcomes = s.optString("outcomes"),
                        experiences = s.optString("experiences"),
                        kiq = s.optString("kiq"),
                        resources = s.optString("resources"),
                        assessment = s.optString("assessment"),
                        curriculumId = if (s.has("curriculumId") && !s.isNull("curriculumId")) s.optInt("curriculumId") else null,
                        term = s.optString("term", "Term 3"),
                        remarks = s.optString("remarks")
                    )
                )
            }
        } else if (BuildConfig.DEBUG) {
            schemes.addAll(CurriculumData.seedSchemes())
        }

        val lessonPlans = mutableListOf<LessonPlanEntry>()
        if (root.has("lessonPlans")) {
            val arr = root.getJSONArray("lessonPlans")
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                lessonPlans.add(
                    LessonPlanEntry(
                        id = p.optString("id"),
                        className = p.optString("className"),
                        subject = p.optString("subject"),
                        date = p.optString("date"),
                        time = p.optString("time"),
                        boys = p.optString("boys"),
                        girls = p.optString("girls"),
                        strand = p.optString("strand"),
                        subStrand = p.optString("subStrand"),
                        outcomes = p.optString("outcomes"),
                        kiq = p.optString("kiq"),
                        competencies = p.optString("competencies"),
                        values = p.optString("values"),
                        pcis = p.optString("pcis"),
                        resources = p.optString("resources"),
                        organisation = p.optString("organisation"),
                        introduction = p.optString("introduction"),
                        development = p.optString("development"),
                        conclusion = p.optString("conclusion"),
                        summary = p.optString("summary"),
                        extendedActivities = p.optString("extendedActivities"),
                        assessment = p.optString("assessment"),
                        reflection = p.optString("reflection"),
                        schemeId = p.optString("schemeId"),
                        term = p.optString("term", "Term 3"),
                        weekNum = p.optInt("weekNum"),
                        lessonNum = p.optInt("lessonNum"),
                        syncStatus = p.optString("syncStatus", "local"),
                        previousKnowledge = p.optString("previousKnowledge"),
                        differentiation = p.optString("differentiation"),
                        documentStatus = p.optString("documentStatus", "Draft").ifBlank { "Draft" }
                    )
                )
            }
        }

        val records = mutableListOf<RecordOfWorkEntry>()
        if (root.has("records")) {
            val arr = root.getJSONArray("records")
            for (i in 0 until arr.length()) {
                val r = arr.getJSONObject(i)
                records.add(
                    RecordOfWorkEntry(
                        id = r.optString("id"),
                        className = r.optString("className"),
                        subject = r.optString("subject"),
                        week = r.optString("week"),
                        weekNum = r.optInt("weekNum"),
                        date = r.optString("date"),
                        lesson = r.optString("lesson"),
                        status = r.optString("status"),
                        strand = r.optString("strand"),
                        work = r.optString("work"),
                        reflect = r.optString("reflect"),
                        signed = r.optString("signed"),
                        schemeId = r.optString("schemeId"),
                        lessonPlanId = r.optString("lessonPlanId"),
                        topic = r.optString("topic"),
                        subStrand = r.optString("subStrand"),
                        classSize = r.optString("classSize"),
                        absences = r.optString("absences"),
                        homework = r.optString("homework"),
                        syncStatus = r.optString("syncStatus", "local"),
                        reason = r.optString("reason"),
                        nextAction = r.optString("nextAction"),
                        documentStatus = r.optString("documentStatus", "Draft").ifBlank { "Draft" },
                        reviewStatus = r.optString("reviewStatus"),
                        reviewComment = r.optString("reviewComment")
                    )
                )
            }
        }

        val reportComments = LinkedHashMap<String, String>()
        if (root.has("reportComments")) {
            val obj = root.getJSONObject("reportComments")
            obj.keys().forEach { k -> reportComments[k] = obj.optString(k) }
        }

        val timetable = mutableListOf<TimetableEntry>()
        val timetableVersion = root.optInt("timetableVersion", 1)
        if (timetableVersion >= 2 && root.has("timetable")) {
            val arr = root.getJSONArray("timetable")
            for (i in 0 until arr.length()) {
                val t = arr.getJSONObject(i)
                timetable.add(
                    TimetableEntry(
                        className = t.optString("className"),
                        day = t.optString("day"),
                        period = t.optInt("period"),
                        time = t.optString("time"),
                        subject = t.optString("subject")
                    )
                )
            }
            // Backfill sample classes only in the local prototype.
            if (BuildConfig.DEBUG) {
                val seeded = CurriculumData.seedEditableTimetable()
                CurriculumData.classNames.forEach { cls ->
                    if (timetable.none { it.className == cls }) {
                        timetable.addAll(seeded.filter { it.className == cls })
                    }
                }
            }
        } else if (BuildConfig.DEBUG) {
            timetable.addAll(CurriculumData.seedEditableTimetable())
        }

        return PersistedAppState(
            user = user,
            accountId = accountId,
            backendUrl = backendUrl,
            serverStreams = serverStreams,
            teacherServices = teacherServices,
            serverLearners = serverLearners,
            selectedClass = selectedClass,
            selectedSubjectCode = selectedSubjectCode,
            themeMode = themeMode,
            attendance = att,
            marks = marks,
            sbaMarks = sbaMarks,
            observations = observations,
            evidence = evidence,
            schemes = schemes,
            lessonPlans = lessonPlans,
            records = records,
            timetable = timetable,
            reportComments = reportComments,
            activeTerm = activeTerm,
            syncOutbox = syncOutbox
        )
    }

    private fun JSONArray?.toStringList(): List<String> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }
}
