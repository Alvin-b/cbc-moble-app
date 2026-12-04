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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CurriculumData
import com.example.ui.ElimuUiState
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.theme.ElimuTheme

@Composable
fun TimetableScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit
) {
    val c = ElimuTheme.colors
    val lessons = CurriculumData.timetable.filter { it.className == state.selectedClass }
    val visibleLessons = lessons.ifEmpty { CurriculumData.timetable }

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
                title = "Timetable",
                subtitle = "Your class schedule at a glance",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                backLabel = "Services",
                onBackClick = onBack
            )

            Spacer(modifier = Modifier.height(18.dp))
            ElimuSectionTitle(title = "Today's lessons")
            Spacer(modifier = Modifier.height(6.dp))

            if (lessons.isEmpty()) {
                Text(
                    text = "No lessons are listed for ${state.selectedClass} today. Showing the available school timetable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            visibleLessons.forEach { slot ->
                ElimuCard(modifier = Modifier.padding(bottom = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(modifier = Modifier.width(58.dp)) {
                            Text(
                                text = slot.time,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.teal
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = slot.subject,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.ink
                            )
                            Text(
                                text = slot.className,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.mute
                            )
                        }
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = c.mute
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Timetable updates are managed by the school administrator.",
                style = MaterialTheme.typography.labelSmall,
                color = c.mute
            )
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
