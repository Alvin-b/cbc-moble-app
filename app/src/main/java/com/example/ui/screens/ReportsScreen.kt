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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CurriculumData
import com.example.data.ElimuUtils
import com.example.ui.ElimuUiState
import com.example.ui.ReportCardSummary
import com.example.ui.components.ElimuAvatar
import com.example.ui.components.ElimuBackLink
import com.example.ui.components.ElimuCard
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
                                            text = if (summary.average == null) "No marks yet" else "Average ${summary.average}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.mute
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ElimuLevelBadge(level = summary.overallLevel)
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

                    // Gradient report card banner (.rch)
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
                                text = "ElimuTrack School \u00B7 ${state.activeTerm}",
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

                    ElimuSummaryRow(
                        items = listOf(
                            (summary.average?.toString() ?: "\u2013") to "Average",
                            summary.overallLevel.ifEmpty { "\u2013" } to "Overall level",
                            "${summary.attendancePercent}%" to "Attendance"
                        )
                    )

                    ElimuCard {
                        summary.subjectRows.forEachIndexed { idx, (subjectName, score) ->
                            if (idx > 0) {
                                HorizontalDivider(color = c.line, thickness = 1.dp)
                            }
                            val level = ElimuUtils.performanceLevel(score)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = subjectName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = c.ink,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = score?.toString() ?: "\u2013",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                    color = c.ink
                                )
                                ElimuLevelBadge(level = level)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val levelSuffix = ElimuUtils.levelFullName(summary.overallLevel)
                        .takeIf { it.isNotEmpty() }
                        ?.let { ". Overall: $it" }
                        .orEmpty()
                    Text(
                        text = "EE Exceeding \u00B7 ME Meeting \u00B7 AE Approaching \u00B7 BE Below expectations$levelSuffix",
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
                                        text = "${ev.learningArea.ifBlank { "Learning area" }} \u00B7 ${ev.tool}",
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

                    Spacer(modifier = Modifier.height(18.dp))
                }
            }
        }
    }
}
