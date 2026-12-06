package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurriculumData
import com.example.data.CurriculumData.TimetableTier
import com.example.data.ElimuUtils
import com.example.data.TimetableEntry
import com.example.ui.ElimuUiState
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuSegmentedTabs
import com.example.ui.theme.ElimuTheme
import java.util.Calendar

private data class EditingTarget(
    val day: String,
    val period: Int,
    val time: String,
    val currentSubject: String
)

@Composable
fun TimetableScreen(
    state: ElimuUiState,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onBack: () -> Unit,
    onUpdateEntry: (String, Int, String) -> Unit,
    onSaveTimetable: () -> Unit,
    onResetTimetable: () -> Unit
) {
    val c = ElimuTheme.colors
    var editing by remember { mutableStateOf(false) }
    var viewMode by remember { mutableStateOf("grid") } // "grid" | "day"
    var selectedDay by remember { mutableStateOf(defaultTodayCode()) }
    var editTarget by remember { mutableStateOf<EditingTarget?>(null) }

    val tier = CurriculumData.timetableTierFor(state.selectedClass)
    val grade = ElimuUtils.gradeOf(state.selectedClass)
    val columns = CurriculumData.timetableColumnsFor(state.selectedClass)
    val classEntries = state.timetable.filter { it.className == state.selectedClass }

    val tierSubtitle = when (tier) {
        TimetableTier.LOWER -> if (grade.startsWith("PP")) "CBE Pre-Primary Timetable" else "CBE Lower Primary Timetable"
        TimetableTier.UPPER_PRIMARY -> "CBE Upper Primary Timetable"
        TimetableTier.JUNIOR_SCHOOL -> "CBE Junior School Timetable"
    }

    val bannerTitle = when (tier) {
        TimetableTier.LOWER -> "LOWER CLASS TIMETABLE"
        TimetableTier.UPPER_PRIMARY -> "CBC UPPER PRIMARY TIMETABLE"
        TimetableTier.JUNIOR_SCHOOL -> "CBC JUNIOR SCHOOL TIMETABLE"
    }

    val bannerBg = when (tier) {
        TimetableTier.LOWER -> if (c.isDark) Color(0xFF4A2C12) else Color(0xFFFAD7A0)
        TimetableTier.UPPER_PRIMARY, TimetableTier.JUNIOR_SCHOOL -> Color(0xFF0F766E)
    }
    val bannerFg = when (tier) {
        TimetableTier.LOWER -> if (c.isDark) Color(0xFFFDBA74) else Color(0xFF9A3412)
        TimetableTier.UPPER_PRIMARY, TimetableTier.JUNIOR_SCHOOL -> Color.White
    }

    val headerTint = if (c.isDark) c.surf2 else Color(0xFFDCE7F0)
    val breakTint = if (c.isDark) Color(0xFF1A2A3B) else Color(0xFFE1E8EE)
    val lessonCellTint = when (tier) {
        TimetableTier.LOWER -> if (c.isDark) Color(0xFF132235) else Color(0xFFFEF9E7)
        TimetableTier.UPPER_PRIMARY, TimetableTier.JUNIOR_SCHOOL -> if (c.isDark) Color(0xFF102438) else Color(0xFFF0F9FA)
    }
    val dayLabelColor = if (c.isDark) c.bad else Color(0xFFB91C1C)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            ElimuPageHeader(
                title = "Timetable",
                subtitle = tierSubtitle,
                selectedClass = state.selectedClass,
                userName = state.user.orEmpty(),
                onSelectClass = onSelectClass,
                onProfileClick = onProfileClick,
                backLabel = "Services",
                onBackClick = onBack,
                classOptions = state.availableClasses()
            )

            Spacer(modifier = Modifier.height(10.dp))

            ElimuSegmentedTabs(
                options = listOf("grid" to "Week grid", "day" to "Day view"),
                selectedKey = viewMode,
                onSelect = { viewMode = it }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (editing) {
                    OutlinedButton(
                        onClick = onResetTimetable,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, c.line),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Reset",
                            tint = c.mute,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset", color = c.ink, fontSize = 13.sp)
                    }
                }

                Button(
                    onClick = {
                        if (editing) {
                            editing = false
                            onSaveTimetable()
                        } else {
                            editing = true
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (editing) Color(0xFF6366F1) else c.teal,
                        contentColor = if (editing) Color.White else c.tealInk
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("timetable_edit_button")
                ) {
                    Icon(
                        imageVector = if (editing) Icons.Outlined.Save else Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = if (editing) "Save Timetable" else "Edit Timetable",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }

            Text(
                text = if (editing) {
                    "Tap any lesson cell below to pick a CBE learning area."
                } else if (viewMode == "grid") {
                    if (tier == TimetableTier.LOWER) {
                        "Lower classes run 8:20 AM – 1:00 PM (6 periods). Swipe horizontally to view all."
                    } else {
                        "Upper & Junior classes run 8:20 AM – 4:00 PM (8 periods + lunch). Swipe to view all."
                    }
                } else {
                    "Viewing $selectedDay schedule for ${state.selectedClass}."
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.mute,
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
            )

            AnimatedContent(
                targetState = viewMode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "timetable_view_anim"
            ) { mode ->
                if (mode == "grid") {
                    // Official printable-style CBE Timetable Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = c.surf,
                        border = BorderStroke(1.dp, c.line),
                        shadowElevation = if (c.isDark) 2.dp else 4.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Top Banner (LOWER CLASS TIMETABLE vs CBC UPPER PRIMARY TIMETABLE)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bannerBg)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = bannerTitle,
                                    color = bannerFg,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    letterSpacing = 0.5.sp,
                                    textAlign = TextAlign.Center
                                )
                            }

                            // School / Grade / Term / Year or Teacher Strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(c.surf)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (tier == TimetableTier.LOWER) {
                                    MetadataItem("SCHOOL:", "ElimuTrack School", Modifier.weight(1.3f))
                                    MetadataItem("GRADE:", state.selectedClass, Modifier.weight(1f))
                                    MetadataItem("TERM:", state.activeTerm.substringBeforeLast(" "), Modifier.weight(0.75f))
                                    MetadataItem("YEAR:", ElimuUtils.currentYear().toString(), Modifier.weight(0.65f))
                                } else {
                                    MetadataItem("SCHOOL:", "ElimuTrack School", Modifier.weight(1.25f))
                                    MetadataItem("CLASS:", state.selectedClass, Modifier.weight(1f))
                                    MetadataItem("TEACHER:", state.user.orEmpty(), Modifier.weight(0.95f))
                                }
                            }

                            HorizontalDivider(color = c.line, thickness = 1.dp)

                            // Scrollable Grid with column-based layout so BREAK/LUNCH span all 5 days cleanly
                            val dayColWidth = 54.dp
                            val headerHeight = 46.dp
                            val rowHeight = 60.dp
                            val totalBodyHeight = rowHeight * CurriculumData.timetableDays.size

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                // Day column
                                Column(modifier = Modifier.width(dayColWidth)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(headerHeight)
                                            .background(headerTint)
                                            .border(0.5.dp, c.line)
                                    )
                                    CurriculumData.timetableDays.forEach { day ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(rowHeight)
                                                .background(c.surf)
                                                .border(0.5.dp, c.line),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = day,
                                                color = dayLabelColor,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }

                                // Period & Break/Lunch columns
                                columns.forEach { col ->
                                    val isSpecial = col.special != null
                                    val colWidth: Dp = if (isSpecial) 56.dp else 108.dp

                                    Column(modifier = Modifier.width(colWidth)) {
                                        // Time header cell
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(headerHeight)
                                                .background(headerTint)
                                                .border(0.5.dp, c.line)
                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = col.headerLabel,
                                                color = c.ink,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                textAlign = TextAlign.Center,
                                                lineHeight = 12.sp
                                            )
                                        }

                                        if (isSpecial) {
                                            // Merged vertical BREAK / LUNCH column across all 5 days
                                            val stackedLetters = col.special.orEmpty().toCharArray().joinToString("\n")
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(totalBodyHeight)
                                                    .background(breakTint)
                                                    .border(0.5.dp, c.line),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = stackedLetters,
                                                    color = c.ink.copy(alpha = 0.8f),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    lineHeight = 20.sp,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        } else {
                                            val periodNum = col.period!!
                                            CurriculumData.timetableDays.forEach { day ->
                                                val entry = classEntries.firstOrNull {
                                                    it.day == day && it.period == periodNum
                                                }
                                                val subjectText = entry?.subject.orEmpty()
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(rowHeight)
                                                        .background(
                                                            if (subjectText.isNotBlank()) lessonCellTint else c.surf
                                                        )
                                                        .border(0.5.dp, c.line)
                                                        .clickable(enabled = editing) {
                                                            editTarget = EditingTarget(
                                                                day = day,
                                                                period = periodNum,
                                                                time = col.timeRange,
                                                                currentSubject = subjectText
                                                            )
                                                        }
                                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center
                                                    ) {
                                                        Text(
                                                            text = subjectText.ifBlank { if (editing) "Select" else "\u2014" },
                                                            color = if (subjectText.isBlank()) c.mute else c.ink,
                                                            fontSize = 10.sp,
                                                            fontWeight = if (subjectText.isBlank()) FontWeight.Normal else FontWeight.SemiBold,
                                                            textAlign = TextAlign.Center,
                                                            lineHeight = 12.sp,
                                                            maxLines = 3,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        if (editing) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                                contentDescription = "Choose subject",
                                                                tint = c.mute,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Mobile-friendly Day-by-Day View
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CurriculumData.timetableDays.forEach { day ->
                                val active = day == selectedDay
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { selectedDay = day },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (active) c.teal else c.surf,
                                    border = BorderStroke(1.dp, if (active) c.teal else c.line)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = day,
                                            color = if (active) c.tealInk else c.ink,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }

                        columns.forEach { col ->
                            if (col.special != null) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = breakTint
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = col.special,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = c.mute
                                        )
                                        Text(
                                            text = col.timeRange,
                                            fontSize = 12.sp,
                                            color = c.mute
                                        )
                                    }
                                }
                            } else {
                                val periodNum = col.period!!
                                val entry = classEntries.firstOrNull { it.day == selectedDay && it.period == periodNum }
                                val subjectText = entry?.subject.orEmpty()
                                ElimuCard(
                                    modifier = Modifier.padding(bottom = 8.dp),
                                    onClick = if (editing) {
                                        {
                                            editTarget = EditingTarget(
                                                day = selectedDay,
                                                period = periodNum,
                                                time = col.timeRange,
                                                currentSubject = subjectText
                                            )
                                        }
                                    } else null
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Lesson $periodNum \u00B7 ${col.timeRange}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.teal,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = subjectText.ifBlank { "No subject assigned" },
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = if (subjectText.isBlank()) FontWeight.Normal else FontWeight.Bold
                                                ),
                                                color = if (subjectText.isBlank()) c.mute else c.ink
                                            )
                                        }
                                        if (editing) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Edit slot",
                                                tint = c.teal
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = c.mute,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (tier == TimetableTier.LOWER) {
                        "Lower classes (PP1\u2013Grade 3): 6 periods, two breaks, closes at 1:00 PM."
                    } else {
                        "Upper & Junior classes (Grade 4\u20139): 8 periods, two breaks, lunch 12:35\u20132:00 PM."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = c.mute
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    editTarget?.let { target ->
        LearningAreaPickerDialog(
            className = state.selectedClass,
            target = target,
            onDismiss = { editTarget = null },
            onSelectSubject = { chosen ->
                onUpdateEntry(target.day, target.period, chosen)
                editTarget = null
            }
        )
    }
}

@Composable
private fun MetadataItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    Row(
        modifier = modifier.padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label ",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = c.mute
        )
        Text(
            text = value,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LearningAreaPickerDialog(
    className: String,
    target: EditingTarget,
    onDismiss: () -> Unit,
    onSelectSubject: (String) -> Unit
) {
    val c = ElimuTheme.colors
    val learningAreas = CurriculumData.learningAreasFor(className)
    var customText by remember(target) {
        mutableStateOf(
            if (target.currentSubject !in learningAreas) target.currentSubject else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surf,
        title = {
            Column {
                Text(
                    text = "${target.day} \u00B7 Lesson ${target.period}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = c.ink
                )
                Text(
                    text = "${target.time} \u00B7 $className",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                learningAreas.forEach { area ->
                    val selected = area.equals(target.currentSubject, ignoreCase = true)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectSubject(area) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) c.teal.copy(alpha = 0.16f) else c.surf2
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = area,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) c.teal else c.ink,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected",
                                    tint = c.teal,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = customText,
                    onValueChange = { customText = it },
                    label = { Text("Or enter custom activity") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onSelectSubject("") }) {
                    Text("Clear", color = c.bad)
                }
                if (customText.isNotBlank()) {
                    TextButton(onClick = { onSelectSubject(customText) }) {
                        Text("Use custom", color = c.teal, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.mute)
            }
        }
    )
}

private fun defaultTodayCode(): String {
    return when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
        Calendar.TUESDAY -> "TUE"
        Calendar.WEDNESDAY -> "WED"
        Calendar.THURSDAY -> "THU"
        Calendar.FRIDAY -> "FRI"
        else -> "MON"
    }
}
