package com.example.data

import android.net.Uri
import kotlinx.coroutines.CancellationException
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

    private val http = sharedHttp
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
        val now = System.currentTimeMillis()
        val rawExpiry = response.optLong("expiresAtMillis", 0L)
        val expiresAtMillis = when {
            rawExpiry > now -> rawExpiry
            rawExpiry in 1L..now -> throw IllegalStateException("The school server returned an expired session.")
            else -> {
                val expiresInSeconds = response.optLong("expiresInSeconds", 0L)
                if (expiresInSeconds > 0L) now + expiresInSeconds * 1000L else now + DEFAULT_SESSION_TTL_MILLIS
            }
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
        calendar: SchemeCalendar,
        fitToTerm: Boolean = false
    ): SchemeSaveResult = withContext(Dispatchers.IO) {
        val selJson = JSONArray().apply { selections.forEach { put(it.toJson()) } }
        val genBody = JSONObject()
            .put("stream", stream)
            .put("subjectId", subjectId)
            .put("term", term)
            .put("selections", selJson)
            .put("calendar", calendar.toJson())
            .put("fitToTerm", fitToTerm)
            .put("save", true)
        val bodyText = genBody.toString()
        val paths = listOf("/api/schemes/generate", "/api/public/v1/schemes/generate")
        for (path in paths) {
            try {
                val response = request(path, "POST", bodyText)
                return@withContext parseSchemeSaveResult(response, stream, subjectId, term)
            } catch (err: BackendHttpException) {
                if (err.statusCode !in setOf(404, 405, 501)) throw err
            }
        }
        saveSchemeBulk(stream, subjectId, term, rows, repairRows, calendar)
    }

    suspend fun saveSchemeBulk(
        stream: String,
        subjectId: String,
        term: String,
        rows: List<GeneratedSchemeRow>,
        repairRows: List<GeneratedSchemeRow>,
        calendar: SchemeCalendar
    ): SchemeSaveResult = withContext(Dispatchers.IO) {
        val generated = JSONArray().apply { rows.forEach { put(it.toJson()) } }
        val repairs = JSONArray().apply { repairRows.forEach { put(it.toJson()) } }
        val body = JSONObject()
            .put("stream", stream)
            .put("subjectId", subjectId)
            .put("term", term)
            .put("rows", generated)
            .put("repairRows", repairs)
            .put("calendar", calendar.toJson())
        val response = request("/api/schemes/bulk", "POST", body.toString())
        parseSchemeSaveResult(response, stream, subjectId, term)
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

    suspend fun listLessonPlans(
        stream: String,
        subjectId: String,
        defaultSubjectName: String
    ): List<LessonPlanEntry> = withContext(Dispatchers.IO) {
        val query = "?stream=${enc(stream)}&subject=${enc(subjectId)}"
        try {
            val response = request("/api/lesson-plans$query", "GET", null)
            val arr = response.optJSONArray("plans")
                ?: response.optJSONArray("rows")
                ?: response.optJSONArray("items")
                ?: response.optJSONArray("lessonPlans")
                ?: response.optJSONArray("data")
                ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { p -> parseLessonPlanEntry(p, stream, defaultSubjectName) }
            }
        } catch (err: BackendHttpException) {
            if (err.statusCode in setOf(404, 405, 501)) emptyList() else throw err
        }
    }

    suspend fun listRecordsOfWork(
        stream: String,
        subjectId: String,
        defaultSubjectName: String
    ): List<RecordOfWorkEntry> = withContext(Dispatchers.IO) {
        val query = "?stream=${enc(stream)}&subject=${enc(subjectId)}"
        try {
            val response = request("/api/records-of-work$query", "GET", null)
            val arr = response.optJSONArray("records")
                ?: response.optJSONArray("rows")
                ?: response.optJSONArray("items")
                ?: response.optJSONArray("recordsOfWork")
                ?: response.optJSONArray("data")
                ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val r = arr.optJSONObject(i) ?: return@mapNotNull null
                val id = r.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
                val rawWeekNum = r.optInt("weekNum", 0).takeIf { it > 0 }
                    ?: r.optString("week").removePrefix("Week ").trim().toIntOrNull()
                    ?: r.optInt("week", 1).coerceAtLeast(1)
                val weekLabel = r.optString("week").takeIf { it.isNotBlank() && it.any(Char::isLetter) }
                    ?: "Week $rawWeekNum"
                val lessonText = r.optString("lesson").takeIf { it.isNotBlank() }
                    ?: r.optInt("lessonNum", 0).takeIf { it > 0 }?.toString().orEmpty()
                val reviewStatus = r.optString("reviewStatus").ifBlank { r.optString("hodStatus") }
                val reviewComment = r.optString("reviewComment")
                    .ifBlank { r.optString("reviewerComment") }
                    .ifBlank { r.optString("returnComment") }
                RecordOfWorkEntry(
                    id = id,
                    className = r.optString("stream").ifBlank { r.optString("className").ifBlank { stream } },
                    subject = defaultSubjectName,
                    week = weekLabel,
                    weekNum = rawWeekNum,
                    date = r.optString("date").ifBlank { r.optString("day") },
                    lesson = lessonText,
                    status = r.optString("status").ifBlank { r.optString("coverageStatus").ifBlank { "Fully covered" } },
                    strand = r.optString("strand"),
                    work = r.optString("work").ifBlank { r.optString("workCovered") },
                    reflect = r.optString("reflect").ifBlank { r.optString("remarks").ifBlank { r.optString("reflection") } },
                    signed = r.optString("signed").ifBlank { r.optString("teacherSigned") },
                    schemeId = r.optString("schemeId"),
                    lessonPlanId = r.optString("lessonPlanId"),
                    topic = r.optString("topic").ifBlank { r.optString("subStrand") },
                    subStrand = r.optString("subStrand"),
                    classSize = r.optString("classSize"),
                    absences = r.optString("absences"),
                    homework = r.optString("homework"),
                    syncStatus = "synced",
                    reason = r.optString("reason"),
                    nextAction = r.optString("nextAction"),
                    documentStatus = r.optString("documentStatus").ifBlank {
                        when (reviewStatus.lowercase()) {
                            "approved" -> "Endorsed"
                            "returned" -> "Draft"
                            else -> "Confirmed"
                        }
                    },
                    reviewStatus = reviewStatus,
                    reviewComment = reviewComment
                )
            }
        } catch (err: BackendHttpException) {
            if (err.statusCode in setOf(404, 405, 501)) emptyList() else throw err
        }
    }

    suspend fun autoPlanLesson(schemeId: String, lessonDate: String = ""): PipelineActionResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("schemeId", schemeId)
        if (lessonDate.isNotBlank()) payload.put("lessonDate", lessonDate)
        try {
            val response = request("/api/pipeline/plan", "POST", payload.toString())
            val planId = response.optString("planId").ifBlank { response.optString("id") }
            val created = response.optBoolean("created", planId.isNotBlank())
            val duplicate = response.optBoolean("duplicate", false)
            PipelineActionResult(
                id = planId,
                created = created,
                duplicate = duplicate,
                unsupported = false,
                message = response.optString("message")
            )
        } catch (err: BackendHttpException) {
            if (err.statusCode in setOf(404, 405, 501)) {
                PipelineActionResult(id = "", created = false, duplicate = false, unsupported = true, message = err.message.orEmpty())
            } else {
                throw err
            }
        }
    }

    suspend fun markLessonTaught(
        schemeId: String,
        day: String = "",
        workCovered: String = "",
        remarks: String = "Taught as planned"
    ): PipelineActionResult = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("schemeId", schemeId)
            .put("remarks", remarks)
        if (day.isNotBlank()) payload.put("day", day)
        if (workCovered.isNotBlank()) payload.put("workCovered", workCovered)
        try {
            val response = request("/api/pipeline/taught", "POST", payload.toString())
            val recordId = response.optString("recordId").ifBlank { response.optString("id") }
            val created = response.optBoolean("created", recordId.isNotBlank())
            val duplicate = response.optBoolean("duplicate", false)
            PipelineActionResult(
                id = recordId,
                created = created,
                duplicate = duplicate,
                unsupported = false,
                message = response.optString("message")
            )
        } catch (err: BackendHttpException) {
            if (err.statusCode in setOf(404, 405, 501)) {
                PipelineActionResult(id = "", created = false, duplicate = false, unsupported = true, message = err.message.orEmpty())
            } else {
                throw err
            }
        }
    }

    suspend fun fetchPipelineStatus(stream: String, subjectId: String, term: String): PipelineStatus? = withContext(Dispatchers.IO) {
        val query = "?stream=${enc(stream)}&subject=${enc(subjectId)}&term=${enc(term)}"
        try {
            val response = request("/api/pipeline/status$query", "GET", null)
            PipelineStatus(
                total = response.optInt("total", 0),
                planned = response.optInt("planned", 0),
                taught = response.optInt("taught", 0),
                approved = response.optInt("approved", 0),
                returned = response.optInt("returned", 0)
            )
        } catch (err: BackendHttpException) {
            if (err.statusCode in setOf(404, 405, 501)) null else throw err
        }
    }

    suspend fun reviewRecordOfWork(
        recordId: String,
        decision: String,
        comment: String = ""
    ): PipelineActionResult = withContext(Dispatchers.IO) {
        val payload = reviewRecordPayload(recordId, decision, comment)
        try {
            val response = request("/api/pipeline/review", "POST", payload.toString())
            reviewRecordResult(recordId, response)
        } catch (err: BackendHttpException) {
            if (err.statusCode in setOf(405, 501)) {
                PipelineActionResult(id = recordId, created = false, unsupported = true, message = err.message.orEmpty())
            } else {
                throw err
            }
        }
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
                .put("previousKnowledge", p.previousKnowledge)
                .put("differentiation", p.differentiation)
                .put("documentStatus", p.documentStatus)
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
                .put("reason", r.reason)
                .put("nextAction", r.nextAction)
                .put("documentStatus", r.documentStatus)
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
                .put("day", o.day)
        })

    private suspend fun syncBatch(path: String, jsonItems: List<JSONObject>): SyncBatchOutcome = withContext(Dispatchers.IO) {
        if (jsonItems.isEmpty()) return@withContext SyncBatchOutcome(syncedCount = 0, unsupported = false)
        val acknowledged = linkedSetOf<String>()
        for (chunk in syncItemChunks(jsonItems)) {
            val requestedIds = chunk.mapNotNull { it.optString("id").takeIf(String::isNotBlank) }.toSet()
            try {
                val response = request(path, "POST", JSONObject().put("items", JSONArray(chunk)).toString())
                val serverIds = response.optJSONArray("syncedIds")?.toStringList()?.toSet()
                val chunkAcknowledged = serverIds?.intersect(requestedIds)
                    ?: if (response.optInt("saved", -1) == chunk.size) requestedIds else emptySet()
                acknowledged.addAll(chunkAcknowledged)
            } catch (err: BackendHttpException) {
                if (err.statusCode in setOf(404, 405, 501)) {
                    return@withContext SyncBatchOutcome(
                        syncedCount = acknowledged.size,
                        unsupported = true,
                        syncedIds = acknowledged,
                        error = err.message.orEmpty()
                    )
                }
                return@withContext SyncBatchOutcome(
                    syncedCount = acknowledged.size,
                    unsupported = false,
                    syncedIds = acknowledged,
                    error = err.message ?: "Sync request failed"
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (err: Exception) {
                return@withContext SyncBatchOutcome(
                    syncedCount = acknowledged.size,
                    unsupported = false,
                    syncedIds = acknowledged,
                    error = err.message ?: "Sync request failed"
                )
            }
        }
        SyncBatchOutcome(syncedCount = acknowledged.size, unsupported = false, syncedIds = acknowledged)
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
    private fun parseSession(response: JSONObject, sessionToken: String, expiresAtMillis: Long): BackendSession {
        val staffObj = response.optJSONObject("staff")
        val userObj = response.optJSONObject("user")
        val staffId = staffObj?.optString("id")?.takeIf { it.isNotBlank() }
            ?: userObj?.optString("id")?.takeIf { it.isNotBlank() }
            ?: userObj?.optString("sub")?.takeIf { it.isNotBlank() }
            ?: response.optString("staffId").orEmpty()
        val userName = staffObj?.optString("name")?.takeIf { it.isNotBlank() }
            ?: userObj?.optString("name")?.takeIf { it.isNotBlank() }
            ?: response.optString("userName").orEmpty()
        return BackendSession(
            token = sessionToken,
            role = response.optString("role"),
            staffId = staffId,
            userName = userName,
            streams = response.optJSONArray("streams").toStringList(),
            services = response.optJSONArray("services").toStringList(),
            expiresAtMillis = expiresAtMillis,
            mustChangeLogin = staffObj?.optBoolean("mustChangeLogin")
                ?: response.optBoolean("mustChangeLogin", false),
            tenantName = response.optJSONObject("tenant")?.optString("name").orEmpty()
        )
    }

    private fun parseSchemeSaveResult(
        response: JSONObject,
        defaultStream: String,
        defaultSubjectId: String,
        defaultTerm: String
    ): SchemeSaveResult {
        val arr = response.optJSONArray("generatedRows")
            ?: response.optJSONArray("rows")
            ?: response.optJSONArray("entries")
            ?: response.optJSONArray("schemes")
            ?: response.optJSONArray("data")
        val parsedRows = if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { idx ->
            val row = arr.optJSONObject(idx) ?: return@mapNotNull null
            val weekNum = row.optInt("week", row.optInt("weekNum", 1)).coerceAtLeast(1)
            val lessonNum = row.optInt("lesson", row.optInt("lessonNum", 1)).coerceAtLeast(1)
            SchemeEntry(
                id = row.optString("id").ifBlank { "gen_${weekNum}_${lessonNum}_$idx" },
                className = row.optString("stream").ifBlank { defaultStream },
                subject = row.optString("subjectId").ifBlank { defaultSubjectId },
                week = "Week $weekNum",
                weekNum = weekNum,
                lesson = lessonNum.toString(),
                strand = row.optString("strand"),
                subStrand = row.optString("subStrand"),
                outcomes = row.optString("outcomes"),
                experiences = row.optString("experiences"),
                kiq = row.optString("inquiry").ifBlank { row.optString("kiq") },
                resources = row.optString("resources"),
                assessment = row.optString("assessment"),
                curriculumId = null,
                term = row.optString("term", defaultTerm).ifBlank { defaultTerm },
                remarks = row.optString("remarks")
            )
        }
        return SchemeSaveResult(
            created = response.optInt("created", parsedRows.size),
            skipped = response.optInt("skipped"),
            repaired = response.optInt("repaired"),
            generatedRows = parsedRows
        )
    }

    private fun JSONArray?.toStringList(): List<String> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }

    companion object {
        private const val DEFAULT_SESSION_TTL_MILLIS = 24L * 60L * 60L * 1000L

        private val sharedHttp: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build()
        }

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

data class SchemeSaveResult(
    val created: Int,
    val skipped: Int,
    val repaired: Int,
    val generatedRows: List<SchemeEntry> = emptyList()
)
data class SyncBatchOutcome(
    val syncedCount: Int,
    val unsupported: Boolean,
    val syncedIds: Set<String> = emptySet(),
    val error: String = ""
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

data class PipelineActionResult(
    val id: String,
    val created: Boolean,
    val duplicate: Boolean = false,
    val unsupported: Boolean = false,
    val message: String = ""
)

internal fun reviewRecordPayload(recordId: String, decision: String, comment: String): JSONObject =
    JSONObject()
        .put("ids", JSONArray().put(recordId))
        .put("status", decision)
        .put("comment", comment)

internal fun reviewRecordResult(recordId: String, response: JSONObject): PipelineActionResult {
    val updated = response.optInt("updated", 0)
    return PipelineActionResult(
        id = recordId,
        created = updated > 0,
        message = response.optString("message").ifBlank {
            if (updated > 0) "Review saved" else "No records were updated"
        }
    )
}

internal fun isSameTeacherAccount(
    previousStaffId: String?,
    previousBackendUrl: String,
    newStaffId: String,
    newBackendUrl: String
): Boolean = previousStaffId?.isNotBlank() == true &&
    previousStaffId == newStaffId &&
    previousBackendUrl.trimEnd('/') == newBackendUrl.trimEnd('/')

internal fun syncItemChunks(items: List<JSONObject>): List<List<JSONObject>> = items.chunked(200)

internal fun parseLessonPlanEntry(
    plan: JSONObject,
    requestedStream: String,
    subjectName: String
): LessonPlanEntry? {
    val content = plan.optJSONObject("content")
        ?: plan.optString("content").takeIf { it.isNotBlank() && it != "null" }
            ?.let { runCatching { JSONObject(it) }.getOrNull() }
        ?: JSONObject()
    fun field(vararg names: String): String {
        for (name in names) {
            val direct = plan.optString(name, "").takeIf { it.isNotBlank() && it != "null" }
            if (direct != null) return direct
            val nested = content.optString(name, "").takeIf { it.isNotBlank() && it != "null" }
            if (nested != null) return nested
        }
        return ""
    }
    val rawId = field("id")
    if (rawId.isBlank()) return null
    val week = plan.optInt("weekNum", plan.optInt("week", 0)).coerceAtLeast(0)
    val lesson = plan.optInt("lessonNum", plan.optInt("lesson", 0)).coerceAtLeast(0)
    return LessonPlanEntry(
        id = rawId.removePrefix("lp_sync_"),
        className = field("stream", "className").ifBlank { requestedStream },
        subject = subjectName,
        date = field("lessonDate", "date"),
        time = field("time", "metaTime"),
        boys = field("boys", "metaBoys"),
        girls = field("girls", "metaGirls"),
        strand = field("strand"),
        subStrand = field("subStrand", "topic"),
        outcomes = field("outcomes", "sec1"),
        kiq = field("kiq", "inquiry", "sec2"),
        competencies = field("competencies", "coreCompetencies", "sec3"),
        values = field("values", "sec4"),
        pcis = field("pcis", "sec5"),
        resources = field("resources", "sec6"),
        organisation = field("organisation", "organization", "sec13"),
        introduction = field("introduction", "sec7"),
        development = field("development", "steps", "lessonSteps", "sec8"),
        conclusion = field("conclusion", "sec9"),
        summary = field("summary", "sec11"),
        extendedActivities = field("extendedActivities", "sec10"),
        assessment = field("assessment", "sec14"),
        reflection = field("reflection", "sec12"),
        schemeId = field("schemeId"),
        term = field("term").ifBlank { ElimuUtils.currentTermLabel() },
        weekNum = week,
        lessonNum = lesson,
        syncStatus = "synced",
        previousKnowledge = field("previousKnowledge"),
        differentiation = field("differentiation"),
        documentStatus = field("documentStatus", "status").ifBlank { "Confirmed" }
    )
}
