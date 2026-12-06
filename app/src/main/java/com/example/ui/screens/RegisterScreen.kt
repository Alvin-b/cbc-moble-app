package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.AttendanceStatus
import com.example.data.CurriculumData
import com.example.data.ElimuUtils
import com.example.ui.AttendanceCounts
import com.example.ui.ElimuUiState
import com.example.ui.components.DropdownOption
import com.example.ui.components.ElimuAvatar
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuDateField
import com.example.ui.components.ElimuDropdownField
import com.example.ui.components.ElimuGhostButton
import com.example.ui.components.ElimuPageHeader
import com.example.ui.components.ElimuPrimaryButton
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.components.ElimuSegmentedTabs
import com.example.ui.components.ElimuSummaryRow
import com.example.ui.theme.ElimuTheme
import java.util.Calendar

@Composable
fun RegisterScreen(
    state: ElimuUiState,
    countsForDate: (String) -> AttendanceCounts,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    onRegisterModeChange: (String) -> Unit,
    onViewModeChange: (String) -> Unit,
    onViewDateChange: (String) -> Unit,
    onViewWeekChange: (String) -> Unit,
    onMarkAttendance: (Int, AttendanceStatus) -> Unit,
    onAllPresent: () -> Unit,
    onSaveAttendance: () -> Unit
) {
    val c = ElimuTheme.colors
    val canEditAttendance = BuildConfig.DEBUG || ((state.backendConnected || state.offlineMode) && "attendance" in state.teacherServices)
    val scrollState = rememberScrollState()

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
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                ElimuPageHeader(
                    title = "Register",
                    subtitle = ElimuUtils.todayDisplay(),
                    selectedClass = state.selectedClass,
                    userName = state.user.orEmpty(),
                    onSelectClass = onSelectClass,
                    onProfileClick = onProfileClick,
                    classOptions = state.availableClasses()
                )

                ElimuSegmentedTabs(
                    options = listOf("take" to "Take register", "view" to "View register"),
                    selectedKey = state.registerMode,
                    onSelect = onRegisterModeChange
                )

                AnimatedContent(
                    targetState = state.registerMode,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                    label = "register_mode_anim"
                ) { mode ->
                    if (mode == "take" && !canEditAttendance) {
                        Text("Attendance access is not enabled for this teacher account.", style = MaterialTheme.typography.bodySmall, color = c.mute)
                    } else if (mode == "take") {
                        TakeRegisterSection(
                            state = state,
                            todayCounts = countsForDate(ElimuUtils.todayIso()),
                            onMarkAttendance = onMarkAttendance
                        )
                    } else {
                        ViewRegisterSection(
                            state = state,
                            countsForDate = countsForDate,
                            onViewModeChange = onViewModeChange,
                            onViewDateChange = onViewDateChange,
                            onViewWeekChange = onViewWeekChange
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            if (state.registerMode == "take" && canEditAttendance) {
                val todayCounts = countsForDate(ElimuUtils.todayIso())
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(c.bg.copy(alpha = 0f), c.bg.copy(alpha = 0.96f), c.bg)
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ElimuGhostButton(
                        text = "All present",
                        onClick = onAllPresent,
                        modifier = Modifier.weight(1f),
                        testTag = "all_present_button"
                    )
                    ElimuPrimaryButton(
                        text = if (todayCounts.unmarked > 0) "Save register" else "Save and view",
                        onClick = onSaveAttendance,
                        modifier = Modifier.weight(1.3f),
                        testTag = "save_register_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun TakeRegisterSection(
    state: ElimuUiState,
    todayCounts: AttendanceCounts,
    onMarkAttendance: (Int, AttendanceStatus) -> Unit
) {
    val c = ElimuTheme.colors
    val today = ElimuUtils.todayIso()
    val learners = state.learnersForClass(state.selectedClass)
    val pending = learners.indices.filter {
        state.attendance[ElimuUtils.attKey(today, state.selectedClass, learners[it].id)] == null
    }
    val marked = learners.indices.filter {
        state.attendance[ElimuUtils.attKey(today, state.selectedClass, learners[it].id)] != null
    }

    Column {
        if (state.rosterLoading) Text("Loading the school roster…", style = MaterialTheme.typography.bodySmall, color = c.mute)
        else if (state.rosterError.isNotBlank()) Text(state.rosterError, style = MaterialTheme.typography.bodySmall, color = c.bad)
        else if (learners.isEmpty()) Text("No roster is available for this class. Check the teacher’s server access and class assignment.", style = MaterialTheme.typography.bodySmall, color = c.mute)
        ElimuSummaryRow(
            items = listOf(
                todayCounts.present.toString() to "Present",
                todayCounts.absent.toString() to "Absent",
                todayCounts.unmarked.toString() to "To mark"
            )
        )

        ElimuSectionTitle(title = "To mark (${pending.size})")

        if (pending.isEmpty()) {
            ElimuCard {
                Text(
                    text = "Everyone is marked. Tap Save and view.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.mute,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            pending.forEach { idx ->
                LearnerAttendanceRow(
                    name = learners[idx].name,
                    status = state.attendance[ElimuUtils.attKey(today, state.selectedClass, learners[idx].id)],
                    onMark = { status -> onMarkAttendance(idx, status) }
                )
            }
        }

        if (marked.isNotEmpty()) {
            ElimuSectionTitle(title = "Marked (${marked.size})")
            marked.forEach { idx ->
                LearnerAttendanceRow(
                    name = learners[idx].name,
                    status = state.attendance[ElimuUtils.attKey(today, state.selectedClass, learners[idx].id)],
                    onMark = { status -> onMarkAttendance(idx, status) }
                )
            }
        }
    }
}

@Composable
private fun LearnerAttendanceRow(
    name: String,
    status: AttendanceStatus?,
    onMark: (AttendanceStatus) -> Unit
) {
    val c = ElimuTheme.colors
    ElimuCard(modifier = Modifier.padding(bottom = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ElimuAvatar(name = name)
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AttendanceToggleButton(
                    icon = Icons.Rounded.Check,
                    active = status == AttendanceStatus.PRESENT,
                    activeBg = c.teal,
                    activeFg = c.tealInk,
                    description = "Present: $name",
                    onClick = { onMark(AttendanceStatus.PRESENT) }
                )
                AttendanceToggleButton(
                    icon = Icons.Rounded.Close,
                    active = status == AttendanceStatus.ABSENT,
                    activeBg = c.bad,
                    activeFg = Color.White,
                    description = "Absent: $name",
                    onClick = { onMark(AttendanceStatus.ABSENT) }
                )
            }
        }
    }
}

@Composable
private fun AttendanceToggleButton(
    icon: ImageVector,
    active: Boolean,
    activeBg: Color,
    activeFg: Color,
    description: String,
    onClick: () -> Unit
) {
    val c = ElimuTheme.colors
    val bg by animateColorAsState(
        targetValue = if (active) activeBg else c.surf2,
        animationSpec = tween(160),
        label = "att_btn_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (active) activeFg else c.mute,
        animationSpec = tween(160),
        label = "att_btn_fg"
    )
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun ViewRegisterSection(
    state: ElimuUiState,
    countsForDate: (String) -> AttendanceCounts,
    onViewModeChange: (String) -> Unit,
    onViewDateChange: (String) -> Unit,
    onViewWeekChange: (String) -> Unit
) {
    val c = ElimuTheme.colors
    val learners = state.learnersForClass(state.selectedClass)

    Column {
        ElimuSegmentedTabs(
            options = listOf("day" to "By date", "week" to "By week"),
            selectedKey = state.viewMode,
            onSelect = onViewModeChange
        )

        if (state.viewMode == "day") {
            ElimuDateField(
                label = "Choose a date",
                isoDate = state.viewDateIso,
                onDateSelected = onViewDateChange,
                maxToday = true,
                testTag = "view_date_field"
            )
            Spacer(modifier = Modifier.height(6.dp))
            val cDay = countsForDate(state.viewDateIso)
            ElimuSummaryRow(
                items = listOf(
                    cDay.present.toString() to "Present",
                    cDay.absent.toString() to "Absent",
                    cDay.unmarked.toString() to "Not marked"
                )
            )
            learners.forEach { learner ->
                val status = state.attendance[ElimuUtils.attKey(state.viewDateIso, state.selectedClass, learner.id)]
                ElimuCard(modifier = Modifier.padding(bottom = 8.dp)) {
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
                            ElimuAvatar(name = learner.name)
                            Text(
                                text = learner.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = c.ink
                            )
                        }
                        AttendanceMarkGlyph(status = status)
                    }
                }
            }
        } else {
            val weekOptions = remember {
                val cm = ElimuUtils.mondayOf(Calendar.getInstance())
                (0 until 40).map { k ->
                    val m = ElimuUtils.addDays(cm, -7 * k)
                    val fri = ElimuUtils.addDays(m, 4)
                    val prefix = when (k) {
                        0 -> "This week"
                        1 -> "Last week"
                        else -> "Week ${k + 1} back · ${ElimuUtils.shortDate(m)}"
                    }
                    DropdownOption(
                        value = ElimuUtils.isoDate(m.time),
                        label = "$prefix (${ElimuUtils.shortDate(m)} \u2013 ${ElimuUtils.shortDate(fri)})"
                    )
                }
            }
            val selectedWeek = state.viewWeekIso.ifBlank { weekOptions.first().value }

            ElimuDropdownField(
                label = "Choose a week",
                selectedValue = selectedWeek,
                options = weekOptions,
                onSelect = onViewWeekChange,
                testTag = "view_week_dropdown"
            )

            Spacer(modifier = Modifier.height(10.dp))

            val monday = ElimuUtils.parseIso(selectedWeek)
            val days = (0..4).map { ElimuUtils.addDays(monday, it) }
            val dayLabels = listOf("M", "T", "W", "T", "F")

            ElimuCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) {
                // Header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.weight(1.9f))
                    days.forEachIndexed { idx, cal ->
                        Column(
                            modifier = Modifier.weight(0.6f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = dayLabels[idx],
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = c.mute
                            )
                            Text(
                                text = cal.get(Calendar.DAY_OF_MONTH).toString(),
                                fontSize = 11.sp,
                                color = c.mute
                            )
                        }
                    }
                    Text(
                        text = "Days in",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = c.mute,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.9f)
                    )
                }

                learners.forEach { learner ->
                    HorizontalDivider(color = c.line, thickness = 1.dp)
                    var presentCount = 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = learner.name,
                            fontSize = 13.sp,
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1.9f)
                                .padding(end = 6.dp)
                        )
                        days.forEach { cal ->
                            val status = state.attendance[
                                ElimuUtils.attKey(ElimuUtils.isoDate(cal.time), state.selectedClass, learner.id)
                            ]
                            if (status == AttendanceStatus.PRESENT) presentCount++
                            Box(
                                modifier = Modifier.weight(0.6f),
                                contentAlignment = Alignment.Center
                            ) {
                                AttendanceMarkGlyph(status = status)
                            }
                        }
                        Text(
                            text = "$presentCount/5",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceMarkGlyph(status: AttendanceStatus?) {
    val c = ElimuTheme.colors
    when (status) {
        AttendanceStatus.PRESENT -> Text(
            text = "\u2713",
            color = c.ok,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        AttendanceStatus.ABSENT -> Text(
            text = "\u2717",
            color = c.bad,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        null -> Text(
            text = "\u2013",
            color = c.mute,
            fontSize = 16.sp
        )
    }
}
