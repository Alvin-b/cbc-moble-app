package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ElimuPrintUtils
import com.example.data.ElimuUtils
import com.example.data.ReportCardPrintData
import com.example.ui.ElimuUiState
import com.example.ui.ReportCardSummary
import com.example.ui.components.ElimuAvatar
import com.example.ui.components.ElimuBackLink
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuGhostButton
import com.example.ui.components.ElimuLevelBadge
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuPrimaryButton
import com.example.ui.components.ElimuSummaryRow
import com.example.ui.components.ElimuTextField
import com.example.ui.components.ElimuTopBar
import com.example.ui.components.HeaderGradientBrush
import com.example.ui.theme.ElimuTheme

@Composable
fun ReportsScreen(
    state: ElimuUiState,
    reportCardFor: (Int) -> ReportCardSummary,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBackToServices: () -> Unit,
    onSaveComment: (Int, String) -> Unit
) {
    val c = ElimuTheme.colors
    val context = LocalContext.current
    var selectedLearnerIndex by remember(state.selectedClass) { mutableStateOf<Int?>(null) }
    val learners = state.learnersForClass(state.selectedClass)

    if (selectedLearnerIndex != null) {
        BackHandler { selectedLearnerIndex = null }
    }

    AnimatedContent(
        targetState = selectedLearnerIndex,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(200)) { -it / 6 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(tween(240)) { -it / 4 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(200)) { it / 6 } + fadeOut(tween(180)))
            }
        },
        label = "reports_detail_anim"
    ) { learnerIdx ->
        if (learnerIdx == null || learnerIdx !in learners.indices) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.bg),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    ElimuPageHeader(
                        title = "Report cards",
                        subtitle = "Tap a learner \u00B7 ${state.selectedClass}",
                        selectedClass = state.selectedClass,
                        userName = state.user.orEmpty(),
                        onSelectClass = onSelectClass,
                        onProfileClick = onProfileClick,
                        backLabel = "Services",
                        onBackClick = onBackToServices,
                        classOptions = state.availableClasses()
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    learners.forEachIndexed { idx, learner ->
                        val name = learner.name
                        val summary = reportCardFor(idx)
                        ElimuCard(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .testTag("report_card_item_$idx"),
                            onClick = { selectedLearnerIndex = idx }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    ElimuAvatar(name = name)
                                    Column {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = c.ink
                                        )
                                        Text(
                                            text = if (summary.average == null) "No marks yet" else "Avg ${summary.average}% \u00B7 ${summary.subBand}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.mute
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ElimuLevelBadge(level = summary.subBand.ifEmpty { summary.overallLevel })
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = c.mute
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                }
            }
        } else {
            val learnerName = learners[learnerIdx].name
            val summary = reportCardFor(learnerIdx)
            val learnerKey = ElimuUtils.learnerKey(state.selectedClass, learners[learnerIdx].id)
            val savedComment = state.reportComments[learnerKey]
                ?: ElimuUtils.defaultLevelComment(summary.overallLevel)
            var commentText by remember(learnerKey) { mutableStateOf(savedComment) }

            LaunchedEffect(savedComment) {
                commentText = savedComment
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.bg)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    ElimuBackLink(
                        label = "All report cards",
                        onClick = { selectedLearnerIndex = null }
                    )

                    ElimuTopBar(
                        selectedClass = state.selectedClass,
                        userName = state.user.orEmpty(),
                        onLightHeader = false,
                        onSelectClass = onSelectClass,
                        onProfileClick = onProfileClick,
                        classOptions = state.availableClasses()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(HeaderGradientBrush)
                            .padding(16.dp)
                    ) {
                        Column {
                            Text(
                                text = "${state.schoolName.ifBlank { "ElimuTrack School" }} \u00B7 ${state.activeTerm}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = learnerName,
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = state.selectedClass,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }

                    val overallDisplay = when {
                        summary.overallLevel.isEmpty() -> "\u2013"
                        summary.subBand.isNotBlank() -> "${summary.overallLevel} (${summary.subBand})"
                        else -> summary.overallLevel
                    }
                    ElimuSummaryRow(
                        items = listOf(
                            (summary.average?.toString() ?: "\u2013") to "Average",
                            overallDisplay to "KNEC Band",
                            "${summary.attendancePercent}%" to "Attendance"
                        )
                    )

                    ElimuCard {
                        summary.subjectRows.forEachIndexed { idx, (subjectName, score) ->
                            if (idx > 0) {
                                HorizontalDivider(color = c.line, thickness = 1.dp)
                            }
                            val sbaScore = summary.sbaRows.getOrNull(idx)?.second
                            val sub = ElimuUtils.subBandLevel(score)
                            val badge = sub.ifEmpty { ElimuUtils.performanceLevel(score) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = subjectName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = c.ink
                                    )
                                    if (sbaScore != null) {
                                        Text(
                                            text = "SBA Project: $sbaScore%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.teal
                                        )
                                    }
                                }
                                Text(
                                    text = score?.toString() ?: "\u2013",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                    color = c.ink
                                )
                                ElimuLevelBadge(level = badge)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val levelSuffix = ElimuUtils.levelFullName(summary.subBand.ifEmpty { summary.overallLevel })
                        .takeIf { it.isNotEmpty() }
                        ?.let { ". Overall: $it" }
                        .orEmpty()
                    Text(
                        text = "EE1\u2013EE2 Exceeding \u00B7 ME1\u2013ME2 Meeting \u00B7 AE1\u2013AE2 Approaching \u00B7 BE1\u2013BE2 Below$levelSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mute,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                    )
                    Text(
                        text = "Present ${summary.presentDays} of ${summary.recordedDays} school days recorded",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mute,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                    )

                    summary.pathwaySummary?.let { pathway ->
                        Spacer(modifier = Modifier.height(10.dp))
                        ElimuCard {
                            Text(
                                text = "Senior School Pathway Readiness (Grades 7\u20139)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.ink
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Recommended Track: ${pathway.recommendedPathway}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.teal
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "STEM: ${pathway.stemAvg ?: "\u2013"}% \u00B7 Social Sciences: ${pathway.socialAvg ?: "\u2013"}% \u00B7 Arts & Sports: ${pathway.artsAvg ?: "\u2013"}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink
                            )
                            Text(
                                text = "CSL Activities: ${pathway.cslCount}${pathway.kjseaProjectedAvg?.let { " \u00B7 CBA/SBA Readiness Index: $it%" } ?: ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.mute,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }

                    if (summary.weakAreas.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        ElimuCard(borderColor = c.warn.copy(alpha = 0.5f)) {
                            Text(
                                text = "Intervention & Home Practice (PE&E)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.warn
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Areas needing support: ${summary.weakAreas.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink
                            )
                            summary.remediationTips.forEach { tip ->
                                Text(
                                    text = "\u2022 $tip",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.mute,
                                    modifier = Modifier.padding(top = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    ElimuCard(modifier = Modifier.padding(bottom = 10.dp)) {
                        Text(
                            text = "CBC Competencies, Values & Evidence",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.ink
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (summary.demonstratedCompetencies.isNotEmpty()) {
                            Text(
                                text = "Competencies: ${summary.demonstratedCompetencies.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        if (summary.demonstratedValues.isNotEmpty()) {
                            Text(
                                text = "Values: ${summary.demonstratedValues.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        if (summary.evidenceItems.isEmpty() && summary.observations.isEmpty()) {
                            Text(
                                text = "No CBE portfolio evidence or observations recorded for this learner yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.mute
                            )
                        } else {
                            summary.evidenceItems.take(4).forEachIndexed { idx, ev ->
                                if (idx > 0) HorizontalDivider(color = c.line, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${ev.learningArea.ifBlank { "Learning area" }} \u00B7 ${ev.tool}${if (ev.isCsl) " \u00B7 CSL" else ""}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.teal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ElimuLevelBadge(level = ev.level)
                                }
                                Text(
                                    text = ev.evidence.ifBlank { ev.activity },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.ink
                                )
                            }
                            if (summary.observations.isNotEmpty()) {
                                if (summary.evidenceItems.isNotEmpty()) {
                                    HorizontalDivider(color = c.line, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))
                                }
                                Text(
                                    text = "Class observations",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.mute
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                summary.observations.take(3).forEach { obs ->
                                    Text(
                                        text = "\u2022 ${obs.note} (${obs.dateDisplay})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.ink
                                    )
                                }
                            }
                        }
                    }

                    ElimuTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        label = "Class teacher\u2019s comment",
                        singleLine = false,
                        minLines = 3,
                        testTag = "report_comment_input"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ElimuPrimaryButton(
                        text = "Save comment",
                        onClick = { onSaveComment(learnerIdx, commentText) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "save_report_comment_button"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ElimuGhostButton(
                            text = "Print Report PDF",
                            onClick = {
                                val combinedRows = summary.subjectRows.mapIndexed { idx, (sName, score) ->
                                    Triple(sName, score, summary.sbaRows.getOrNull(idx)?.second)
                                }
                                val printData = ReportCardPrintData(
                                    schoolName = state.schoolName,
                                    teacherName = state.user.orEmpty(),
                                    className = state.selectedClass,
                                    learnerName = learnerName,
                                    term = state.activeTerm,
                                    average = summary.average,
                                    overallLevel = summary.overallLevel,
                                    subBand = summary.subBand,
                                    attendancePercent = summary.attendancePercent,
                                    presentDays = summary.presentDays,
                                    recordedDays = summary.recordedDays,
                                    subjectRows = combinedRows,
                                    competencies = summary.demonstratedCompetencies,
                                    values = summary.demonstratedValues,
                                    evidenceItems = summary.evidenceItems,
                                    pathway = summary.pathwaySummary,
                                    supportTips = summary.remediationTips,
                                    teacherComment = commentText
                                )
                                ElimuPrintUtils.printHtmlDocument(
                                    context = context,
                                    html = ElimuPrintUtils.reportCardPrintHtml(printData),
                                    documentName = "${learnerName}-report-card",
                                    landscape = false
                                )
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "print_report_card_button"
                        )
                        ElimuGhostButton(
                            text = "Share Parent Brief",
                            onClick = {
                                val brief = ElimuPrintUtils.parentProgressBriefText(
                                    school = state.schoolName,
                                    className = state.selectedClass,
                                    learnerName = learnerName,
                                    term = state.activeTerm,
                                    average = summary.average,
                                    overallLevel = summary.overallLevel,
                                    subBand = summary.subBand,
                                    attendancePct = summary.attendancePercent,
                                    weakAreas = summary.weakAreas,
                                    tips = summary.remediationTips,
                                    teacherComment = commentText
                                )
                                ElimuPrintUtils.shareText(
                                    context = context,
                                    title = "Parent Progress Brief - $learnerName",
                                    text = brief
                                )
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "share_parent_brief_button"
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                }
            }
        }
    }
}
