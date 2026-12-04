package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/** Thin client for the existing ElimuTrack web API. It deliberately uses the
 * same server validation and curriculum generation logic rather than copying it
 * into Android. */
class ElimuBackendClient(
    private val baseUrl: String,
    private var token: String?
) {
    private val http = OkHttpClient()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    fun setToken(value: String?) { token = value }

    suspend fun login(username: String, password: String): BackendSession = withContext(Dispatchers.IO) {
        val body = JSONObject().put("username", username).put("password", password)
        val response = request("/api/auth/login", "POST", body.toString())
        BackendSession(
            token = response.optString("token"),
            userName = response.optJSONObject("user")?.optString("name").orEmpty(),
            streams = response.optJSONArray("streams").toStringList()
        )
    }

    suspend fun listSchemes(stream: String, subjectId: String, term: String): List<SchemeEntry> = withContext(Dispatchers.IO) {
        val query = "?stream=${enc(stream)}&subject=${enc(subjectId)}&term=${enc(term)}"
        val response = request("/api/schemes$query", "GET", null)
        val rows = response.optJSONArray("rows") ?: JSONArray()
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
                curriculumId = null
            )
        }
    }

    suspend fun saveScheme(stream: String, subjectId: String, term: String, entry: SchemeEntry): SchemeSaveResult = withContext(Dispatchers.IO) {
        val body = JSONObject()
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
        val serverRow = entry.id.startsWith("sch_")
        val response = request("/api/schemes", if (serverRow) "PUT" else "POST", body.putIfNotBlank("id", entry.id.takeIf { serverRow }.orEmpty()).toString())
        SchemeSaveResult(response.optInt("created", 1), response.optInt("skipped", 0), response.optInt("repaired", 0))
    }

    private fun request(path: String, method: String, payload: String?): JSONObject {
        val url = baseUrl.trimEnd('/') + path
        val builder = Request.Builder().url(url).header("Accept", "application/json")
        token?.takeIf { it.isNotBlank() }?.let { builder.header("Authorization", "Bearer $it") }
        if (method != "GET") builder.method(method, (payload ?: "{}").toRequestBody(jsonType))
        else builder.get()
        http.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val parsed = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) {
                val message = parsed.optString("message").ifBlank { parsed.optString("error") }.ifBlank { "Backend request failed (${response.code})" }
                throw IllegalStateException(message)
            }
            return parsed
        }
    }

    private fun enc(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun JSONArray?.toStringList(): List<String> = if (this == null) emptyList() else (0 until length()).map { getString(it) }

    private fun JSONObject.putIfNotBlank(key: String, value: String): JSONObject = apply {
        if (value.isNotBlank()) put(key, value)
    }
}

data class BackendSession(val token: String, val userName: String, val streams: List<String>)
data class SchemeSaveResult(val created: Int, val skipped: Int, val repaired: Int)
