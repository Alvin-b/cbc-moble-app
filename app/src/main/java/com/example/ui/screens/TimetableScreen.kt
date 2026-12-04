package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurriculumData
import com.example.data.TimetableEntry
import com.example.ui.ElimuUiState
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.theme.ElimuTheme

data class TimetableGridColumn(val label: String, val period: Int? = null, val special: String? = null)

@Composable
fun TimetableScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onUpdateEntry: (String, Int, String) -> Unit
) {
    val c = ElimuTheme.colors
    var editing by remember { mutableStateOf(false) }
    var selectedCell by remember { mutableStateOf<TimetableEntry?>(null) }
    var draftSubject by remember { mutableStateOf("") }
    val horizontal = rememberScrollState()
    val vertical = rememberScrollState()
    val classEntries = state.timetable.filter { it.className == state.selectedClass }
    val columns = listOf(
        TimetableGridColumn("8:20\n9:00", 1),
        TimetableGridColumn("9:00\n9:40", 2),
        TimetableGridColumn("BREAK", special = "BREAK"),
        TimetableGridColumn("10:00\n10:40", 3),
        TimetableGridColumn("10:40\n11:20", 4),
        TimetableGridColumn("BREAK", special = "BREAK"),
        TimetableGridColumn("11:40\n12:20", 5),
        TimetableGridColumn("12:20\n1:00", 6),
        TimetableGridColumn("LUNCH", special = "LUNCH"),
        TimetableGridColumn("2:00\n2:35", 7),
        TimetableGridColumn("2:35\n4:00", 8)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize()
                .verticalScroll(vertical)
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            ElimuPageHeader(
                title = "Timetable",
                subtitle = "CBE weekly class timetable",
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                backLabel = "Services",
                onBackClick = onBack
            )

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = { editing = !editing },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (editing) c.ink else c.teal,
                        contentColor = if (editing) c.bg else c.tealInk
                    )
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null)
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(if (editing) "Done editing" else "Edit timetable")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            ElimuSectionTitle(title = "${state.selectedClass} timetable")
            Text(
                text = if (editing) "Swipe across the timetable, then tap a lesson cell to edit it." else "Swipe horizontally to view all periods.",
                style = MaterialTheme.typography.bodySmall,
                color = c.mute,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = c.surf,
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 3.dp
            ) {
                Column(modifier = Modifier.horizontalScroll(horizontal)) {
                    Row(modifier = Modifier.width((54 + columns.size * 88).dp)) {
                        GridCell(text = "", width = 54.dp, header = true)
                        columns.forEach { column ->
                            GridCell(
                                text = column.label,
                                width = if (column.special == null) 88.dp else 66.dp,
                                header = true,
                                special = column.special != null
                            )
                        }
                    }
                    CurriculumData.timetableDays.forEach { day ->
                        Row(modifier = Modifier.width((54 + columns.size * 88).dp)) {
                            GridCell(text = day, width = 54.dp, day = true)
                            columns.forEach { column ->
                                val columnWidth = if (column.special == null) 88.dp else 66.dp
                                if (column.special != null) {
                                    GridCell(text = column.special, width = columnWidth, special = true)
                                } else {
                                    val entry = classEntries.firstOrNull { it.day == day && it.period == column.period }
                                    GridLessonCell(
                                        entry = entry,
                                        width = columnWidth,
                                        editing = editing,
                                        onClick = {
                                            if (entry != null) {
                                                selectedCell = entry
                                                draftSubject = entry.subject
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = c.mute)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Breaks and lunch follow the school timetable template.",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.mute
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    selectedCell?.let { entry ->
        AlertDialog(
            onDismissRequest = { selectedCell = null },
            title = { Text("Edit ${entry.day} · ${entry.time}") },
            text = {
                OutlinedTextField(
                    value = draftSubject,
                    onValueChange = { draftSubject = it },
                    label = { Text("Subject or activity") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateEntry(entry.day, entry.period, draftSubject)
                    selectedCell = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { selectedCell = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GridCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    header: Boolean = false,
    day: Boolean = false,
    special: Boolean = false
) {
    val c = ElimuTheme.colors
    Surface(
        modifier = Modifier
            .width(width)
            .height(if (header) 48.dp else 58.dp),
        color = when {
            special -> c.surf2
            header || day -> c.teal.copy(alpha = 0.13f)
            else -> c.bg
        },
        shape = RoundedCornerShape(0.dp)
    ) {
        Box(
            modifier = Modifier.padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = if (special) c.mute else if (header || day) c.teal else c.ink,
                fontSize = if (special) 9.sp else 10.sp,
                fontWeight = if (header || day || special) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                lineHeight = 11.sp
            )
        }
    }
}

@Composable
private fun GridLessonCell(
    entry: TimetableEntry?,
    width: androidx.compose.ui.unit.Dp,
    editing: Boolean,
    onClick: () -> Unit
) {
    val c = ElimuTheme.colors
    Surface(
        modifier = Modifier
            .width(width)
            .height(58.dp)
            .clickable(enabled = editing, onClick = onClick),
        color = if (entry?.subject.isNullOrBlank()) c.bg else c.teal.copy(alpha = 0.08f),
        shape = RoundedCornerShape(0.dp)
    ) {
        Box(
            modifier = Modifier.padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = entry?.subject?.ifBlank { "—" } ?: "—",
                color = if (entry?.subject.isNullOrBlank()) c.mute else c.ink,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
