package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurriculumData
import com.example.data.ElimuUtils
import com.example.data.TimetableEntry
import com.example.ui.AttendanceCounts
import com.example.ui.components.ElimuCard
import com.example.ui.components.ElimuIconBadge
import com.example.ui.components.ElimuSectionTitle
import com.example.ui.components.ElimuTopBar
import com.example.ui.components.HeaderGradientBrush
import com.example.ui.theme.AccentMarks
import com.example.ui.theme.AccentObserve
import com.example.ui.theme.AccentPlans
import com.example.ui.theme.AccentRecords
import com.example.ui.theme.AccentRegister
import com.example.ui.theme.AccentSchemes
import com.example.ui.theme.ElimuTheme
import java.util.Calendar
import kotlin.math.roundToInt

private data class QuickActionItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun TodayScreen(
    userName: String,
    selectedClass: String,
    activeTerm: String,
    classOptions: List<String>,
    learnersCount: Int,
    todayCounts: AttendanceCounts,
    timetable: List<TimetableEntry>,
    supportCount: Int = 0,
    onSelectClass: (String) -> Unit,
    onNavigate: (String) -> Unit,
    onPlanLesson: (String) -> Unit,
    onRecordLesson: (String) -> Unit,
    onProfileClick: () -> Unit
) {
    val c = ElimuTheme.colors
    val done = todayCounts.present + todayCounts.absent
    val pct = if (learnersCount > 0) ((todayCounts.present.toFloat() / learnersCount) * 100f).roundToInt().coerceIn(0, 100) else 0

    val quickActions = listOf(
        QuickActionItem("register", "Register", Icons.Outlined.Check, AccentRegister),
        QuickActionItem("marks", "Marks", Icons.Outlined.Edit, AccentMarks),
        QuickActionItem("plans", "Plan", Icons.Outlined.Description, AccentPlans),
        QuickActionItem("obs", "Observe", Icons.Outlined.Visibility, AccentObserve),
        QuickActionItem("records", "Records", Icons.Outlined.Assignment, AccentRecords),
        QuickActionItem("schemes", "Schemes", Icons.Outlined.FormatListBulleted, AccentSchemes)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header + overlapping register card using dynamic Layout measurement
        val overlapPx = 48.dp
        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                // Child 0: Full-bleed gradient header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                        .background(HeaderGradientBrush)
                        .statusBarsPadding()
                        .padding(top = 14.dp, bottom = 68.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                    ) {
                        ElimuTopBar(
                            selectedClass = selectedClass,
                            userName = userName,
                            onLightHeader = true,
                            onSelectClass = onSelectClass,
                            onProfileClick = onProfileClick,
                            classOptions = classOptions
                        )
                        Text(
                            text = ElimuUtils.todayDisplay(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Habari, $userName",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = activeTerm,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }

                // Child 1: Overlapping Today's Register card
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = c.surf,
                        border = BorderStroke(1.dp, c.line),
                        shadowElevation = if (c.isDark) 6.dp else 10.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Today\u2019s register",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = c.ink
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (done > 0) {
                                        "${todayCounts.present} present, ${todayCounts.absent} absent"
                                    } else {
                                        "Not taken yet for $selectedClass"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.mute
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { onNavigate("register") },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = c.teal,
                                        contentColor = c.tealInk
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
                                    modifier = Modifier.testTag("today_register_button")
                                ) {
                                    Text(
                                        text = if (done > 0) "Review" else "Take register",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            AttendanceRing(percentage = pct)
                        }
                    }
                }
            }
        ) { measurables, constraints ->
            val headerPlaceable = measurables[0].measure(constraints)
            val cardPlaceable = measurables[1].measure(constraints)
            val overlap = overlapPx.roundToPx()
            val cardTop = (headerPlaceable.height - overlap).coerceAtLeast(0)
            val totalHeight = maxOf(headerPlaceable.height, cardTop + cardPlaceable.height)
            layout(constraints.maxWidth, totalHeight) {
                headerPlaceable.placeRelative(0, 0)
                cardPlaceable.placeRelative(0, cardTop)
            }
        }

        // Body content
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Spacer(modifier = Modifier.height(18.dp))

            // Quick actions 3x2 grid
            quickActions.chunked(3).forEachIndexed { rowIdx, rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowItems.forEach { item ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(role = Role.Button) { onNavigate(item.route) }
                                .padding(vertical = 6.dp)
                                .testTag("quick_${item.route}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ElimuIconBadge(
                                icon = item.icon,
                                accent = item.accent,
                                contentDescription = item.label
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = item.label,
                                fontSize = 12.sp,
                                color = c.ink,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                if (rowIdx == 0) Spacer(modifier = Modifier.height(6.dp))
            }

            if (supportCount > 0) {
                Spacer(modifier = Modifier.height(12.dp))
                ElimuCard(
                    onClick = { onNavigate("support") },
                    borderColor = c.warn.copy(alpha = 0.45f),
                    modifier = Modifier.testTag("today_support_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$supportCount learner${if (supportCount > 1) "s" else ""} need support (AE/BE)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.warn
                            )
                            Text(
                                text = "Tap for KICD remediation activities & parent briefs",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.mute
                            )
                        }
                        Text(
                            text = "Open",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.teal
                        )
                    }
                }
            }

            val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
            val isWeekend = dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
            val dayCode = when (dow) {
                Calendar.TUESDAY -> "TUE"
                Calendar.WEDNESDAY -> "WED"
                Calendar.THURSDAY -> "THU"
                Calendar.FRIDAY -> "FRI"
                else -> "MON"
            }
            val periodCols = CurriculumData.timetableColumnsFor(selectedClass).filter { it.period != null }
            val classDayEntries = timetable.filter { it.className == selectedClass && it.day == dayCode }
            val todaySlots = periodCols.mapNotNull { col ->
                val p = col.period ?: return@mapNotNull null
                val entry = classDayEntries.firstOrNull { it.period == p }
                val subj = entry?.subject.orEmpty().trim()
                if (subj.isBlank()) null else Triple(col.timeRange.substringBefore(" /"), subj, "Lesson $p")
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isWeekend) "Monday\u2019s lessons" else "Today\u2019s lessons",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink
                )
                Text(
                    text = "Full timetable",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = c.teal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button) { onNavigate("timetable") }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("today_full_timetable_link")
                )
            }

            // Vertical Timeline
            if (todaySlots.isEmpty()) {
                ElimuCard(onClick = { onNavigate("timetable") }) {
                    Text(
                        text = "No lessons scheduled yet for $selectedClass ($dayCode). Tap to edit timetable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mute
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    todaySlots.forEachIndexed { index, (startTime, subject, lessonLabel) ->
                        val isFirst = index == 0
                        val isLast = index == todaySlots.lastIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            // Timeline rail + dot
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .fillMaxHeight()
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val centerX = 6.dp.toPx()
                                    val topY = if (isFirst) 12.dp.toPx() else 0f
                                    val bottomY = if (isLast) size.height - 12.dp.toPx() else size.height
                                    drawLine(
                                        color = c.line,
                                        start = Offset(centerX, topY),
                                        end = Offset(centerX, bottomY),
                                        strokeWidth = 2.dp.toPx()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .padding(top = 20.dp)
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(c.teal)
                                        .border(3.dp, c.bg, CircleShape)
                                )
                            }

                            ElimuCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(bottom = 8.dp),
                                onClick = { onNavigate("timetable") }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = startTime,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = c.teal,
                                        modifier = Modifier.width(70.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = subject,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = c.ink
                                        )
                                        Text(
                                            text = "$selectedClass \u00B7 $lessonLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.mute
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(role = Role.Button) { onPlanLesson(subject) }
                                                .testTag("today_plan_lesson_$index"),
                                            shape = RoundedCornerShape(10.dp),
                                            color = c.surf2
                                        ) {
                                            Text(
                                                text = "Plan",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = c.teal,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                            )
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(role = Role.Button) { onRecordLesson(subject) }
                                                .testTag("today_record_lesson_$index"),
                                            shape = RoundedCornerShape(10.dp),
                                            color = c.teal.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "Record",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = c.teal,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun AttendanceRing(percentage: Int) {
    val c = ElimuTheme.colors
    val animatedSweep by animateFloatAsState(
        targetValue = (percentage.coerceIn(0, 100) / 100f) * 360f,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "att_ring_sweep"
    )

    Box(
        modifier = Modifier
            .size(84.dp)
            .semantics { contentDescription = "$percentage percent in class" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 9.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = c.surf2,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx)
            )
            drawArc(
                color = c.teal,
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "$percentage%",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.ink
        )
    }
}
