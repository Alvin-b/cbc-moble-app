package com.example.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** Client for the same authenticated API used by the ElimuTrack website. */
class ElimuBackendClient(
    private val baseUrl: String,
    private var token: String?
) {
    var onUnauthorized: (() -> Unit)? = null

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    fun setToken(value: String?) { token = value }

    suspend fun login(schoolCode: String, username: String, password: String): BackendSession = withContext(Dispatchers.IO) {
        val response = request("/api/auth/login", "POST", JSONObject()
            .put("schoolCode", schoolCode)
            .put("username", username)
            .put("password", password)
            .toString(), authenticated = false)
        acceptSession(response)
    }

    suspend fun acceptInvite(inviteCode: String, password: String): BackendSession = withContext(Dispatchers.IO) {
        val response = request("/api/auth/accept-invite", "POST", JSONObject()
            .put("inviteCode", inviteCode)
            .put("password", password)
            .toString(), authenticated = false)
        acceptSession(response)
    }

    private fun acceptSession(response: JSONObject): BackendSession {
        if (!response.optBoolean("authenticated")) {
            throw IllegalStateException("The school server did not authenticate this account.")
        }
        val sessionToken = response.optString("token")
        if (sessionToken.isBlank()) throw IllegalStateException("The school server did not return a session token.")
        val expiresAtMillis = response.optLong("expiresAtMillis")
        if (expiresAtMillis <= System.currentTimeMillis()) {
            throw IllegalStateException("The school server returned an invalid session expiry.")
        }
        token = sessionToken
        return parseSession(response, sessionToken, expiresAtMillis)
    }

    /** Validates a restored bearer token and refreshes the server-authorized grants. */
    suspend fun validateSession(): BackendSession = withContext(Dispatchers.IO) {
        val activeToken = token?.takeIf { it.isNotBlank() }
            ?: throw BackendHttpException(401, "Sign in to the school website again.")
        val response = request("/api/session", "GET", null)
        if (!response.optBoolean("authenticated")) {
            throw BackendHttpException(401, "Your saved school session has expired. Sign in again.")
        }
        parseSession(response, activeToken, 0L)
    }

    suspend fun listSchemes(stream: String, subjectId: String): List<SchemeEntry> = withContext(Dispatchers.IO) {
        val query = "?stream=${enc(stream)}&subject=${enc(subjectId)}"
        val rows = request("/api/schemes$query", "GET", null).optJSONArray("rows") ?: JSONArray()
        (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            SchemeEntry(
                id = row.optString("id"),
                className = row.optString("stream"),
                subject = row.optString("subjectId"),
                week = "Week ${row.optInt("week", 1)}",
                weekNum = row.optInt("week", 1),
                lesson = row.optInt("lesson", 1).toString(),
                strand = row.optString("strand"),
                subStrand = row.optString("subStrand"),
                outcomes = row.optString("outcomes"),
                experiences = row.optString("experiences"),
                kiq = row.optString("inquiry"),
                resources = row.optString("resources"),
                assessment = row.optString("assessment"),
                curriculumId = null,
                term = row.optString("term", "Term 3"),
                remarks = row.optString("remarks")
            )
        }
    }

    suspend fun listCurriculum(grade: String, subjectId: String): List<SchemeCurriculumDesign> = withContext(Dispatchers.IO) {
        val query = "?grade=${enc(grade)}&subject=${enc(subjectId)}"
        val designs = request("/api/kicd$query", "GET", null).optJSONArray("designs") ?: JSONArray()
        (0 until designs.length()).map { i ->
            val item = designs.getJSONObject(i)
            SchemeCurriculumDesign(
                id = item.optString("id"),
                grade = item.optString("grade"),
                subjectId = item.optString("subjectId"),
                strand = item.optString("strand"),
                subStrand = item.optString("subStrand"),
                suggestedLessons = item.optInt("suggestedLessons", 1).coerceAtLeast(1),
                outcomes = item.optJSONArray("outcomes").toStringList(),
                experiences = item.optJSONArray("experiences").toStringList(),
                inquiry = item.optJSONArray("inquiry").toStringList(),
                resources = item.optJSONArray("resources").toStringList(),
                assessment = item.optJSONArray("assessment").toStringList(),
                status = item.optString("status", "active")
            )
        }.filter { it.status != "disabled" && it.strand.isNotBlank() && it.subStrand.isNotBlank() }
    }

    suspend fun listLearners(): List<BackendLearner> = withContext(Dispatchers.IO) {
        val rows = request("/api/learners", "GET", null).optJSONArray("learners") ?: JSONArray()
        (0 until rows.length()).mapNotNull { i ->
            val row = rows.optJSONObject(i) ?: return@mapNotNull null
            val id = row.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val name = row.optString("name").takeIf(String::isNotBlank) ?: return@mapNotNull null
            BackendLearner(id, name, row.optString("stream"), row.optString("gradeLevel"))
        }
    }

    suspend fun listAttendance(): List<BackendAttendance> = withContext(Dispatchers.IO) {
        val rows = request("/api/attendance", "GET", null).optJSONArray("records") ?: JSONArray()
        (0 until rows.length()).mapNotNull { i ->
            val row = rows.optJSONObject(i) ?: return@mapNotNull null
            val status = when (row.optString("status")) {
                "present" -> AttendanceStatus.PRESENT
                "absent" -> AttendanceStatus.ABSENT
                else -> null
            } ?: return@mapNotNull null
            BackendAttendance(row.optString("learnerId"), row.optString("day"), status)
        }
    }

    suspend fun saveAttendance(records: List<BackendAttendance>) = withContext(Dispatchers.IO) {
        require(records.isNotEmpty()) { "No attendance records to save." }
        val items = JSONArray().apply { records.forEach { row ->
            put(JSONObject().put("learnerId", row.learnerId).put("day", row.day)
                .put("status", if (row.status == AttendanceStatus.ABSENT) "absent" else "present"))
        } }
        request("/api/attendance", "POST", JSONObject().put("items", items).toString())
    }

    /** Saves one observation with a stable client ID; backend retries are idempotent. */
    suspend fun saveObservation(payload: String) = withContext(Dispatchers.IO) {
        val item = JSONObject(payload)
        request("/api/observations", "POST", JSONObject().put("items", JSONArray().put(item)).toString())
    }

    suspend fun listObservations(): List<ObservationItem> = withContext(Dispatchers.IO) {
        val rows = request("/api/observations", "GET", null).optJSONArray("observations") ?: JSONArray()
        (0 until rows.length()).mapNotNull { i ->
            val row = rows.optJSONObject(i) ?: return@mapNotNull null
            val id = row.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            ObservationItem(
                id = id,
                className = row.optString("stream"),
                learnerName = row.optString("learnerName"),
                note = row.optString("note"),
                dateDisplay = row.optString("day"),
                learnerId = row.optString("learnerId"),
                day = row.optString("day")
            )
        }
    }

    suspend fun listMarks(): List<BackendMark> = withContext(Dispatchers.IO) {
        val rows = request("/api/marks", "GET", null).optJSONArray("marks") ?: JSONArray()
        (0 until rows.length()).mapNotNull { i ->
            val row = rows.optJSONObject(i) ?: return@mapNotNull null
            if (row.isNull("score")) return@mapNotNull null
            BackendMark(row.optString("learnerId"), row.optString("subjectId"), row.optInt("score"))
        }
    }

    suspend fun saveMarks(records: List<BackendMark>) = withContext(Dispatchers.IO) {
        require(records.isNotEmpty()) { "Enter at least one mark before saving." }
        require(records.all { it.score in 0..100 && it.learnerId.isNotBlank() && it.subjectId.isNotBlank() }) {
            "Marks must be whole numbers between 0 and 100."
        }
        val items = JSONArray().apply { records.forEach { row ->
            put(JSONObject().put("learnerId", row.learnerId).put("subjectId", row.subjectId).put("score", row.score))
        } }
        request("/api/marks", "PUT", JSONObject().put("items", items).toString())
    }

    suspend fun generateSchemes(
        stream: String,
        subjectId: String,
        term: String,
        selections: List<SchemeDesignSelection>,
        rows: List<GeneratedSchemeRow>,
        repairRows: List<GeneratedSchemeRow>,
        calendar: SchemeCalendar
    ): SchemeSaveResult = withContext(Dispatchers.IO) {
        val selJson = JSONArray().apply { selections.forEach { put(it.toJson()) } }
        val genBody = JSONObject()
            .put("stream", stream)
            .put("subjectId", subjectId)
            .put("term", term)
            .put("selections", selJson)
            .put("calendar", calendar.toJson())
            .put("fitToTerm", false)
            .put("save", true)
        try {
            val response = request("/api/schemes/generate", "POST", genBody.toString())
            SchemeSaveResult(response.optInt("created"), response.optInt("skipped"), response.optInt("repaired"))
        } catch (err: BackendHttpException) {
            if (err.statusCode in setOf(404, 405, 501)) {
                saveSchemeBulk(stream, subjectId, term, rows, repairRows, calendar)
            } else {
                throw err
            }
        }
    }

    suspend fun saveSchemeBulk(
        stream: String,
        subjectId: String,
        term: String,
        rows: List<GeneratedSchemeRow>,
        repairRows: List<GeneratedSchemeRow>,
        calendar: SchemeCalendar
    ): SchemeSaveResult = withContext(Dispatchers.IO) {
        val selections = JSONArray()
        (rows + repairRows).groupBy { "${it.strand.trim().lowercase()}::${it.subStrand.trim().lowercase()}" }
            .forEach { (_, lessons) ->
                val first = lessons.first()
                selections.put(JSONObject()
                    .put("strand", first.strand)
                    .put("subStrand", first.subStrand)
                    .put("lessons", lessons.size.coerceIn(1, 100)))
            }
        val body = JSONObject()
            .put("stream", stream)
            .put("subjectId", subjectId)
            .put("term", term)
            .put("selections", selections)
            .put("calendar", calendar.toJson())
            .put("fitToTerm", false)
            .put("save", true)
        val response = request("/api/schemes/generate", "POST", body.toString())
        SchemeSaveResult(response.optInt("created"), response.optInt("skipped"), response.optInt("repaired"))
    }

    suspend fun saveScheme(stream: String, subjectId: String, term: String, entry: SchemeEntry) = withContext(Dispatchers.IO) {
        request("/api/schemes", "POST", JSONObject()
            .put("stream", stream)
            .put("subjectId", subjectId)
            .put("term", term)
            .put("week", entry.weekNum)
            .put("lesson", entry.lesson.toIntOrNull() ?: 1)
            .put("strand", entry.strand)
            .put("subStrand", entry.subStrand)
            .put("outcomes", entry.outcomes)
            .put("experiences", entry.experiences)
            .put("inquiry", entry.kiq)
            .put("resources", entry.resources)
            .put("assessment", entry.assessment)
            .put("remarks", entry.remarks)
            .toString())
    }

    suspend fun deleteScheme(id: String): Unit = withContext(Dispatchers.IO) {
        request("/api/schemes", "DELETE", JSONObject().put("id", id).toString())
    }

    suspend fun syncLessonPlans(items: List<LessonPlanEntry>): SyncBatchOutcome =
        syncBatch("/api/lesson-plans/sync", items.map { p ->
            JSONObject()
                .put("id", p.id)
                .put("stream", p.className)
                .put("subject", p.subject)
                .put("date", p.date)
                .put("time", p.time)
                .put("boys", p.boys)
                .put("girls", p.girls)
                .put("strand", p.strand)
                .put("subStrand", p.subStrand)
                .put("outcomes", p.outcomes)
                .put("kiq", p.kiq)
                .put("competencies", p.competencies)
                .put("values", p.values)
                .put("pcis", p.pcis)
                .put("resources", p.resources)
                .put("organisation", p.organisation)
                .put("introduction", p.introduction)
                .put("development", p.development)
                .put("conclusion", p.conclusion)
                .put("summary", p.summary)
                .put("extendedActivities", p.extendedActivities)
                .put("assessment", p.assessment)
                .put("reflection", p.reflection)
                .put("schemeId", p.schemeId)
                .put("term", p.term)
                .put("weekNum", p.weekNum)
                .put("lessonNum", p.lessonNum)
        })

    suspend fun syncRecords(items: List<RecordOfWorkEntry>): SyncBatchOutcome =
        syncBatch("/api/records-of-work/sync", items.map { r ->
            JSONObject()
                .put("id", r.id)
                .put("stream", r.className)
                .put("subject", r.subject)
                .put("week", r.week)
                .put("weekNum", r.weekNum)
                .put("date", r.date)
                .put("lesson", r.lesson)
                .put("status", r.status)
                .put("strand", r.strand)
                .put("subStrand", r.subStrand)
                .put("topic", r.topic)
                .put("work", r.work)
                .put("reflect", r.reflect)
                .put("signed", r.signed)
                .put("classSize", r.classSize)
                .put("absences", r.absences)
                .put("schemeId", r.schemeId)
                .put("lessonPlanId", r.lessonPlanId)
                .put("homework", r.homework)
        })

    suspend fun syncEvidence(items: List<EvidenceItem>): SyncBatchOutcome =
        syncBatch("/api/evidence/sync", items.filter { it.photoPath.isBlank() }.map { ev ->
            JSONObject()
                .put("id", ev.id)
                .put("stream", ev.className)
                .put("learnerId", ev.learnerId)
                .put("learnerName", ev.learnerName)
                .put("learningArea", ev.learningArea)
                .put("activity", ev.activity)
                .put("tool", ev.tool)
                .put("competency", ev.competency)
                .put("value", ev.value)
                .put("criteriaSummary", ev.criteriaSummary)
                .put("isCsl", ev.isCsl)
                .put("level", ev.level)
                .put("evidence", ev.evidence)
                .put("feedback", ev.feedback)
                .put("reflection", ev.reflection)
                .put("nextStep", ev.nextStep)
                .put("isCsl", ev.isCsl)
                .put("date", ev.date)
        })

    suspend fun syncObservations(items: List<ObservationItem>): SyncBatchOutcome =
        syncBatch("/api/observations/sync", items.map { o ->
            JSONObject()
                .put("id", o.id)
                .put("stream", o.className)
                .put("learnerId", o.learnerId)
                .put("learnerName", o.learnerName)
                .put("note", o.note)
                .put("category", o.category)
                .put("dateDisplay", o.dateDisplay)
        })

    private suspend fun syncBatch(path: String, jsonItems: List<JSONObject>): SyncBatchOutcome = withContext(Dispatchers.IO) {
        if (jsonItems.isEmpty()) return@withContext SyncBatchOutcome(syncedCount = 0, unsupported = false)
        try {
            request(path, "POST", JSONObject().put("items", JSONArray(jsonItems)).toString())
            SyncBatchOutcome(
                syncedCount = jsonItems.size,
                unsupported = false,
                syncedIds = jsonItems.mapNotNull { it.optString("id").takeIf(String::isNotBlank) }.toSet()
            )
        } catch (err: BackendHttpException) {
            if (err.statusCode in setOf(404, 405, 501)) {
                SyncBatchOutcome(syncedCount = 0, unsupported = true)
            } else {
                throw err
            }
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        try {
            if (!token.isNullOrBlank()) request("/api/auth/logout", "POST", "{}")
        } finally {
            token = null
        }
    }

    private fun request(path: String, method: String, payload: String?, authenticated: Boolean = true): JSONObject {
        val builder = Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .header("Accept", "application/json")
        if (authenticated) {
            val activeToken = token?.takeIf { it.isNotBlank() }
                ?: throw BackendHttpException(401, "Sign in to the school website again.")
            builder.header("Authorization", "Bearer $activeToken")
        }
        if (method == "GET") builder.get()
        else builder.method(method, (payload ?: "{}").toRequestBody(jsonType))
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val parsed = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) {
                val message = parsed.optString("message").ifBlank { parsed.optString("error") }
                    .ifBlank { "School server request failed (${response.code})" }
                if (authenticated && response.code == 401) onUnauthorized?.invoke()
                throw BackendHttpException(response.code, message)
            }
            return parsed
        }
    }

    private fun enc(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())
    private fun parseSession(response: JSONObject, sessionToken: String, expiresAtMillis: Long) = BackendSession(
        token = sessionToken,
        role = response.optString("role"),
        staffId = response.optJSONObject("staff")?.optString("id").orEmpty(),
        userName = response.optJSONObject("staff")?.optString("name")
            ?.takeIf { it.isNotBlank() }
            ?: response.optJSONObject("user")?.optString("name").orEmpty(),
        streams = response.optJSONArray("streams").toStringList(),
        services = response.optJSONArray("services").toStringList(),
        expiresAtMillis = expiresAtMillis,
        mustChangeLogin = response.optJSONObject("staff")?.optBoolean("mustChangeLogin") ?: false,
        tenantName = response.optJSONObject("tenant")?.optString("name").orEmpty()
    )

    private fun JSONArray?.toStringList(): List<String> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }

    companion object {
        fun validateBaseUrl(raw: String, debugBuild: Boolean): String {
            var normalized = raw.trim().trimEnd('/')
            val uiSuffixes = listOf("/schemes", "/timetable", "/login", "/dashboard", "/marksbook")
            uiSuffixes.firstOrNull { normalized.endsWith(it, ignoreCase = true) }?.let { suffix ->
                normalized = normalized.dropLast(suffix.length).trimEnd('/')
            }
            val uri = Uri.parse(normalized)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host?.lowercase()
            val loopback = host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2"
            require(!host.isNullOrBlank() && (scheme == "https" || (debugBuild && loopback && scheme == "http"))) {
                "Enter a valid HTTPS school website address. HTTP is allowed only for a local debug server."
            }
            require(uri.userInfo == null && uri.query == null && uri.fragment == null) {
                "Enter only the school website address, without credentials, query parameters or fragments."
            }
            return normalized
        }
    }
}

data class BackendSession(
    val token: String,
    val role: String,
    val staffId: String,
    val userName: String,
    val streams: List<String>,
    val services: List<String>,
    val expiresAtMillis: Long,
    val mustChangeLogin: Boolean = false,
    val tenantName: String = ""
)

data class BackendLearner(val id: String, val name: String, val stream: String, val gradeLevel: String)
data class BackendAttendance(val learnerId: String, val day: String, val status: AttendanceStatus)
data class BackendMark(val learnerId: String, val subjectId: String, val score: Int)

class BackendHttpException(val statusCode: Int, message: String) : IOException(message)

data class SchemeCurriculumDesign(
    val id: String,
    val grade: String,
    val subjectId: String,
    val strand: String,
    val subStrand: String,
    val suggestedLessons: Int,
    val outcomes: List<String>,
    val experiences: List<String>,
    val inquiry: List<String>,
    val resources: List<String>,
    val assessment: List<String>,
    val status: String
)

data class GeneratedSchemeRow(
    val week: Int,
    val lesson: Int,
    val strand: String,
    val subStrand: String,
    val outcomes: String,
    val experiences: String,
    val inquiry: String,
    val resources: String,
    val assessment: String,
    val remarks: String = ""
) {
    fun toJson() = JSONObject()
        .put("week", week)
        .put("lesson", lesson)
        .put("strand", strand)
        .put("subStrand", subStrand)
        .put("outcomes", outcomes)
        .put("experiences", experiences)
        .put("inquiry", inquiry)
        .put("resources", resources)
        .put("assessment", assessment)
        .put("remarks", remarks)
}

data class SchemeCalendar(
    val startWeek: Int,
    val endWeek: Int,
    val firstLesson: Int,
    val lastLesson: Int,
    val lessonsPerWeek: Int,
    val breakWeeks: List<Int>
) {
    fun toJson() = JSONObject()
        .put("startWeek", startWeek)
        .put("endWeek", endWeek)
        .put("firstLesson", firstLesson)
        .put("lastLesson", lastLesson)
        .put("lessonsPerWeek", lessonsPerWeek)
        .put("breakWeeks", JSONArray(breakWeeks))
}

data class SchemeSaveResult(val created: Int, val skipped: Int, val repaired: Int)
data class SyncBatchOutcome(
    val syncedCount: Int,
    val unsupported: Boolean,
    val syncedIds: Set<String> = emptySet()
)

data class SchemeDesignSelection(
    val designId: String,
    val strand: String,
    val subStrand: String,
    val lessons: Int,
    val isRepair: Boolean = false
) {
    fun toJson() = JSONObject()
        .put("designId", designId)
        .put("strand", strand)
        .put("subStrand", subStrand)
        .put("lessons", lessons)
        .put("isRepair", isRepair)
}
