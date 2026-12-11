package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ReportCardPrintData(
    val schoolName: String,
    val teacherName: String,
    val className: String,
    val learnerName: String,
    val term: String,
    val average: Int?,
    val overallLevel: String,
    val subBand: String,
    val attendancePercent: Int,
    val presentDays: Int,
    val recordedDays: Int,
    val subjectRows: List<Triple<String, Int?, Int?>>, // Subject, Score, SBA Score
    val competencies: List<String>,
    val values: List<String>,
    val evidenceItems: List<EvidenceItem>,
    val pathway: CbePathwaySummary?,
    val supportTips: List<String>,
    val teacherComment: String
)

object ElimuPrintUtils {
    fun htmlEscape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    fun printHtmlDocument(
        context: Context,
        html: String,
        documentName: String,
        landscape: Boolean = false
    ) {
        val webView = WebView(context)
        webView.settings.javaScriptEnabled = false
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val safeName = documentName.replace(Regex("[^A-Za-z0-9_-]"), "_")
                val adapter = view.createPrintDocumentAdapter(safeName)
                val attributes = PrintAttributes.Builder()
                    .setMediaSize(
                        if (landscape) PrintAttributes.MediaSize.UNKNOWN_LANDSCAPE
                        else PrintAttributes.MediaSize.ISO_A4
                    )
                    .setResolution(PrintAttributes.Resolution("elimu_print", "ElimuTrack Print", 300, 300))
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                printManager.print(documentName, adapter, attributes)
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }

    fun lessonPlanPrintHtml(school: String, teacher: String, plan: LessonPlanEntry): String {
        fun row(label: String, value: String): String {
            if (value.isBlank()) return ""
            return "<tr><th>${htmlEscape(label)}</th><td>${htmlEscape(value).replace("\n", "<br>")}</td></tr>"
        }
        val roll = listOfNotNull(
            plan.boys.takeIf { it.isNotBlank() }?.let { "Boys: $it" },
            plan.girls.takeIf { it.isNotBlank() }?.let { "Girls: $it" }
        ).joinToString(" | ")
        return """<!doctype html><html><head><meta charset="utf-8"><style>
            @page{size:portrait;margin:12mm}*{box-sizing:border-box}body{font-family:Arial,sans-serif;color:#0b2230;margin:0;font-size:11px}
            h2{text-align:center;font-size:15px;text-transform:uppercase;margin:0 0 6px}
            .meta{display:flex;justify-content:space-between;flex-wrap:wrap;gap:6px;padding:6px 8px;background:#f1f6f8;border:1px solid #cbd5e1;margin-bottom:8px}
            table{width:100%;border-collapse:collapse}th,td{border:1px solid #334155;padding:6px 8px;vertical-align:top;text-align:left}
            th{width:28%;background:#e6eef1;font-weight:bold}
            </style></head><body>
            <h2>CBC / CBE OFFICIAL LESSON PLAN</h2>
            <div class="meta">
                <span><strong>SCHOOL:</strong> ${htmlEscape(school.ifBlank { "ElimuTrack School" })}</span>
                <span><strong>CLASS:</strong> ${htmlEscape(plan.className)}</span>
                <span><strong>LEARNING AREA:</strong> ${htmlEscape(plan.subject)}</span>
                <span><strong>TERM:</strong> ${htmlEscape(plan.term)}</span>
                <span><strong>DATE:</strong> ${htmlEscape(plan.date)}</span>
                <span><strong>TIME:</strong> ${htmlEscape(plan.time.ifBlank { "-" })}</span>
                <span><strong>ROLL:</strong> ${htmlEscape(roll.ifBlank { "-" })}</span>
                <span><strong>TEACHER:</strong> ${htmlEscape(teacher)}</span>
                <span><strong>STATUS:</strong> ${htmlEscape(plan.documentStatus)}</span>
            </div>
            <table>
                ${row("Strand", plan.strand)}
                ${row("Sub-strand", plan.subStrand)}
                ${row("Previous knowledge", plan.previousKnowledge)}
                ${row("Specific learning outcomes", plan.outcomes)}
                ${row("Key inquiry question(s)", plan.kiq)}
                ${row("Core competencies", plan.competencies)}
                ${row("Values", plan.values)}
                ${row("Pertinent & contemporary issues (PCIs)", plan.pcis)}
                ${row("Learning resources", plan.resources)}
                ${row("Organisation of learning", plan.organisation)}
                ${row("Introduction", plan.introduction)}
                ${row("Lesson development", plan.development)}
                ${row("Conclusion", plan.conclusion)}
                ${row("Summary", plan.summary)}
                ${row("Extended activities", plan.extendedActivities)}
                ${row("Assessment", plan.assessment)}
                ${row("Differentiation & support", plan.differentiation)}
                ${row("Reflection", plan.reflection)}
            </table>
            </body></html>"""
    }

    fun recordsOfWorkPrintHtml(
        school: String,
        teacher: String,
        className: String,
        subject: String,
        term: String,
        records: List<RecordOfWorkEntry>
    ): String {
        val body = records.joinToString("") { r ->
            val notes = buildList {
                if (r.reflect.isNotBlank()) add(r.reflect)
                if (r.reason.isNotBlank()) add("Reason: ${r.reason}")
                if (r.nextAction.isNotBlank()) add("Next: ${r.nextAction}")
                if (r.reviewComment.isNotBlank()) add("HOD review: ${r.reviewComment}")
            }.joinToString("\n")
            val signCell = buildList {
                if (r.signed.isNotBlank()) add(r.signed)
                if (r.reviewStatus.isNotBlank()) add("HOD: ${r.reviewStatus}")
                else if (r.documentStatus.isNotBlank()) add("[${r.documentStatus}]")
            }.joinToString("\n")
            listOf(
                r.week,
                r.lesson,
                r.date,
                r.status,
                r.strand.ifBlank { r.topic },
                r.work,
                r.homework,
                notes,
                signCell
            ).joinToString("", "<tr>", "</tr>") { "<td>${htmlEscape(it).replace("\n", "<br>")}</td>" }
        }
        return """<!doctype html><html><head><meta charset="utf-8"><style>
            @page{size:landscape;margin:10mm}*{box-sizing:border-box}body{font-family:Arial,sans-serif;color:#000;margin:0}
            h2{text-align:center;font-size:14px;text-transform:uppercase;margin:0 0 8px}
            .meta{display:flex;justify-content:space-between;font-size:10px;margin-bottom:8px}
            table{width:100%;border-collapse:collapse;table-layout:fixed}th,td{border:1px solid #000;padding:4px;font-size:9px;vertical-align:top;overflow-wrap:anywhere}
            th{background:#eee;font-weight:bold;text-align:left}tr{break-inside:avoid}thead{display:table-header-group}
            .endorse{display:flex;justify-content:space-between;margin-top:12px;font-size:10px}
            </style></head><body>
            <h2>${htmlEscape("$className - $subject RECORDS OF WORK COVERED ($term)")}</h2>
            <div class="meta"><span><strong>SCHOOL:</strong> ${htmlEscape(school.ifBlank { "ElimuTrack School" })}</span><span><strong>TEACHER:</strong> ${htmlEscape(teacher)}</span></div>
            <table><thead><tr>
                <th>WEEK</th><th>LSN</th><th>DATE</th><th>COVERAGE</th><th>STRAND / SUB-STRAND</th><th>WORK COVERED</th><th>HOMEWORK</th><th>REFLECTION & FOLLOW-UP</th><th>SIGN / STATUS</th>
            </tr></thead><tbody>$body</tbody></table>
            <div class="endorse"><span><strong>Headteacher / DOS Check:</strong> ___________________________</span><span><strong>Date & Stamp:</strong> _____________________</span></div>
            </body></html>"""
    }

    fun reportCardPrintHtml(data: ReportCardPrintData): String {
        val hasSba = data.subjectRows.any { it.third != null }
        val subjectRowsHtml = data.subjectRows.joinToString("") { (subj, score, sba) ->
            val level = ElimuUtils.performanceLevel(score).ifEmpty { "-" }
            val sub = ElimuUtils.subBandLevel(score).ifEmpty { "-" }
            val sbaCell = if (hasSba) "<td>${sba?.toString() ?: "-"}</td>" else ""
            "<tr><td>${htmlEscape(subj)}</td><td>${score?.toString() ?: "-"}</td>$sbaCell<td>$level</td><td>$sub</td></tr>"
        }
        val pathwayHtml = data.pathway?.let { p ->
            """<div class="box"><strong>Senior School Pathway Readiness (CBE Grades 7–9):</strong> ${htmlEscape(p.recommendedPathway)}<br>
               STEM Avg: ${p.stemAvg ?: "-"}% | Social Sciences Avg: ${p.socialAvg ?: "-"}% | Arts & Sports Avg: ${p.artsAvg ?: "-"}% | CSL Activities: ${p.cslCount}${p.kjseaProjectedAvg?.let { " | SBA/KJSEA Readiness Index: $it%" } ?: ""}</div>"""
        }.orEmpty()
        val tipsHtml = if (data.supportTips.isNotEmpty()) {
            "<div class=\"box\"><strong>Target Support & Home Practice:</strong><ul>${
                data.supportTips.joinToString("") { "<li>${htmlEscape(it)}</li>" }
            }</ul></div>"
        } else ""
        return """<!doctype html><html><head><meta charset="utf-8"><style>
            @page{size:portrait;margin:12mm}*{box-sizing:border-box}body{font-family:Arial,sans-serif;color:#0b2230;margin:0;font-size:11px}
            .hdr{background:#0a3d5c;color:#fff;padding:12px 14px;border-radius:8px;margin-bottom:10px}
            .hdr h2{margin:0 0 4px;font-size:16px}
            .grid{display:flex;gap:8px;margin-bottom:10px}.stat{flex:1;border:1px solid #cbd5e1;padding:8px;border-radius:6px;text-align:center}
            .stat b{display:block;font-size:15px}
            table{width:100%;border-collapse:collapse;margin-bottom:10px}th,td{border:1px solid #334155;padding:5px 7px;text-align:left}
            th{background:#e6eef1}
            .box{border:1px solid #cbd5e1;padding:8px;border-radius:6px;margin-bottom:8px;background:#f8fafc}
            </style></head><body>
            <div class="hdr">
                <h2>${htmlEscape(data.schoolName.ifBlank { "ElimuTrack School" })} — CBE LEARNER REPORT CARD</h2>
                <div>${htmlEscape(data.learnerName)} &middot; ${htmlEscape(data.className)} &middot; ${htmlEscape(data.term)}</div>
            </div>
            <div class="grid">
                <div class="stat"><b>${data.average?.toString() ?: "-"}</b>Average</div>
                <div class="stat"><b>${data.overallLevel.ifEmpty { "-" }} (${data.subBand.ifEmpty { "-" }})</b>KNEC Rubric</div>
                <div class="stat"><b>${data.attendancePercent}%</b>Attendance (${data.presentDays}/${data.recordedDays})</div>
            </div>
            <table><thead><tr><th>Learning Area</th><th>Score</th>${if (hasSba) "<th>SBA</th>" else ""}<th>Level</th><th>KNEC Band</th></tr></thead><tbody>$subjectRowsHtml</tbody></table>
            $pathwayHtml
            <div class="box">
                <strong>Competencies Demonstrated:</strong> ${htmlEscape(data.competencies.joinToString(", ").ifBlank { "Not yet recorded" })}<br>
                <strong>Values:</strong> ${htmlEscape(data.values.joinToString(", ").ifBlank { "Not yet recorded" })}
            </div>
            $tipsHtml
            <div class="box"><strong>Class Teacher's Comment (${htmlEscape(data.teacherName)}):</strong><br>${htmlEscape(data.teacherComment)}</div>
            </body></html>"""
    }

    fun parentProgressBriefText(
        school: String,
        className: String,
        learnerName: String,
        term: String,
        average: Int?,
        overallLevel: String,
        subBand: String,
        attendancePct: Int,
        weakAreas: List<String>,
        tips: List<String>,
        teacherComment: String
    ): String = buildString {
        appendLine("${school.ifBlank { "ElimuTrack School" }} — Parent Progress Brief")
        appendLine("Learner: $learnerName ($className · $term)")
        appendLine("Overall Performance: ${overallLevel.ifEmpty { "Not assessed" }}${subBand.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()}${average?.let { " · Avg $it%" }.orEmpty()}")
        appendLine("Attendance: $attendancePct%")
        if (weakAreas.isNotEmpty()) {
            appendLine("Areas needing extra support: ${weakAreas.joinToString(", ")}")
        }
        if (tips.isNotEmpty()) {
            appendLine("Suggested home activities (PE&E):")
            tips.take(3).forEach { appendLine("• $it") }
        }
        if (teacherComment.isNotBlank()) {
            appendLine("Teacher note: $teacherComment")
        }
    }.trim()

    fun shareText(context: Context, title: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(sendIntent, title))
    }

    suspend fun copyEvidencePhotoToInternal(context: Context, sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "evidence_photos")
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, "ev_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
        }.getOrNull()
    }

    suspend fun loadBitmapThumbnail(path: String, maxDim: Int = 512): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isBlank()) return@withContext null
        val file = File(path)
        if (!file.exists()) return@withContext null
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            var sampleSize = 1
            while (opts.outWidth / sampleSize > maxDim || opts.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val loadOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize.coerceAtLeast(1) }
            BitmapFactory.decodeFile(path, loadOpts)
        }.getOrNull()
    }
}
