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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.ElimuUiState
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuIconBadge
import com.example.ui.components.ElimuPageHeader
import com.example.ui.theme.AccentMarks
import com.example.ui.theme.AccentObserve
import com.example.ui.theme.AccentPlans
import com.example.ui.theme.AccentRecords
import com.example.ui.theme.AccentRegister
import com.example.ui.theme.AccentReports
import com.example.ui.theme.AccentSchemes
import com.example.ui.theme.ElimuTheme

private data class ServiceRowItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val serverGrant: String? = null
)

@Composable
fun ServicesScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val c = ElimuTheme.colors
    val allServices = listOf(
        ServiceRowItem("register", "Register", "Daily attendance", Icons.Outlined.Check, AccentRegister, "attendance"),
        ServiceRowItem("marks", "Marks", "Enter numeric or rubric scores", Icons.Outlined.Edit, AccentMarks, "marks"),
        ServiceRowItem("pipeline", "Teaching pipeline", "Scheme \u2192 Lesson plan \u2192 Record of work", Icons.Outlined.FormatListBulleted, AccentPlans),
        ServiceRowItem("schemes", "Schemes of work", "Weekly breakdown synced to school", Icons.Outlined.FormatListBulleted, AccentSchemes, "schemes"),
        ServiceRowItem("plans", "Lesson plans", "Plan and save lessons from schemes", Icons.Outlined.Description, AccentPlans),
        ServiceRowItem("records", "Records of work", "Record covered scheme lessons", Icons.Outlined.Assignment, AccentRecords),
        ServiceRowItem("obs", "Observations", "Notes on learners", Icons.Outlined.Visibility, AccentObserve, "observations"),
        ServiceRowItem("evidence", "Learning evidence", "Competencies, photos, CSL & checklists", Icons.Outlined.Assignment, AccentObserve),
        ServiceRowItem("support", "Learner support", "AE/BE remediation & parent briefs", Icons.Outlined.FavoriteBorder, AccentReports),
        ServiceRowItem("reports", "Report cards", "8-pt KNEC rubric, pathways & PDF", Icons.Outlined.BarChart, AccentReports, "reportcards"),
        ServiceRowItem("timetable", "Timetable", "View your class schedule", Icons.Outlined.Schedule, AccentSchemes)
    )
    val shouldFilterByGrant = !BuildConfig.DEBUG &&
        (state.backendConnected || state.offlineMode) &&
        state.teacherServices.isNotEmpty()
    val services = if (shouldFilterByGrant) {
        allServices.filter { it.serverGrant == null || it.serverGrant in state.teacherServices }
    } else {
        allServices
    }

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
                title = "Services",
                subtitle = "Modules your administrator turned on",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                classOptions = state.availableClasses()
            )

            Spacer(modifier = Modifier.height(14.dp))

            services.forEach { item ->
                ElimuCard(
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .testTag("service_${item.route}"),
                    onClick = { onNavigate(item.route) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            ElimuIconBadge(
                                icon = item.icon,
                                accent = item.accent,
                                contentDescription = item.title
                            )
                            Column {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = c.ink
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.mute
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = c.mute
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
