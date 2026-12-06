package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ElimuPrintUtils
import com.example.data.SupportLearnerSummary
import com.example.ui.ElimuUiState
import com.example.ui.components.ElimuAvatar
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuGhostButton
import com.example.ui.components.ElimuLevelBadge
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.theme.ElimuTheme

@Composable
fun SupportScreen(
    state: ElimuUiState,
    supportLearners: List<SupportLearnerSummary>,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onLogObservation: () -> Unit
) {
    val c = ElimuTheme.colors
    val context = LocalContext.current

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
                title = "Learner support",
                subtitle = "AE/BE remediation & Parental Empowerment (PE&E) \u00B7 ${state.selectedClass}",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                backLabel = "Services",
                onBackClick = onBack,
                classOptions = state.availableClasses()
            )

            ElimuSectionTitle(title = "Flagged for targeted help (${supportLearners.size})")

            if (supportLearners.isEmpty()) {
                ElimuCard {
                    Text(
                        text = "No learners in ${state.selectedClass} are currently flagged at AE or BE.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.ink
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Learners with scores below 50% or AE/BE evidence appear here automatically with KICD remedial activities.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mute
                    )
                }
            } else {
                supportLearners.forEachIndexed { idx, item ->
                    val badge = item.subBand.ifBlank { item.overallLevel }
                    ElimuCard(
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .testTag("support_learner_card_$idx"),
                        borderColor = if (item.overallLevel == "BE") c.bad.copy(alpha = 0.45f) else c.warn.copy(alpha = 0.45f)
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
                                ElimuAvatar(name = item.learnerName)
                                Column {
                                    Text(
                                        text = item.learnerName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = c.ink
                                    )
                                    Text(
                                        text = buildString {
                                            item.average?.let { append("Avg $it% \u00B7 ") }
                                            append("Attendance ${item.attendancePercent}%")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.mute
                                    )
                                }
                            }
                            ElimuLevelBadge(level = badge.ifBlank { "AE" })
                        }

                        if (item.weakAreas.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Focus areas: ${item.weakAreas.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.warn
                            )
                        }

                        if (item.suggestedActivities.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Suggested KICD remedial activities:",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink
                            )
                            item.suggestedActivities.forEach { tip ->
                                Text(
                                    text = "\u2022 $tip",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.mute,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ElimuGhostButton(
                                text = "Log observation",
                                onClick = onLogObservation,
                                modifier = Modifier.weight(1f)
                            )
                            ElimuGhostButton(
                                text = "Share parent brief",
                                onClick = {
                                    val brief = ElimuPrintUtils.parentProgressBriefText(
                                        school = state.schoolName,
                                        className = state.selectedClass,
                                        learnerName = item.learnerName,
                                        term = state.activeTerm,
                                        average = item.average,
                                        overallLevel = item.overallLevel,
                                        subBand = item.subBand,
                                        attendancePct = item.attendancePercent,
                                        weakAreas = item.weakAreas,
                                        tips = item.suggestedActivities,
                                        teacherComment = ""
                                    )
                                    ElimuPrintUtils.shareText(
                                        context = context,
                                        title = "Parent Progress Brief - ${item.learnerName}",
                                        text = brief
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "support_share_brief_$idx"
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
