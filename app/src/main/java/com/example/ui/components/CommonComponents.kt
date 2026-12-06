package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurriculumData
import com.example.data.ElimuUtils
import com.example.ui.theme.ElimuTheme
import com.example.ui.theme.HeaderGradEnd
import com.example.ui.theme.HeaderGradStart
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

val HeaderGradientBrush: Brush
    get() = Brush.linearGradient(
        colors = listOf(HeaderGradStart, HeaderGradEnd)
    )

@Composable
fun ElimuTopBar(
    selectedClass: String,
    userName: String,
    onLightHeader: Boolean = false,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
    classOptions: List<String> = CurriculumData.classNames
) {
    val c = ElimuTheme.colors
    var expanded by remember { mutableStateOf(false) }

    val pillBg = if (onLightHeader) Color.White.copy(alpha = 0.16f) else c.surf2
    val pillTextColor = if (onLightHeader) Color.White else c.ink

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(modifier = Modifier.weight(1f)) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(role = Role.DropdownList) { expanded = true }
                    .testTag("class_selector"),
                shape = RoundedCornerShape(999.dp),
                color = pillBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = selectedClass,
                        color = pillTextColor,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Select class",
                        tint = pillTextColor
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = c.surf
            ) {
                classOptions.forEach { cls ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = cls,
                                color = if (cls == selectedClass) c.teal else c.ink,
                                fontWeight = if (cls == selectedClass) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelectClass(cls)
                        }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onProfileClick)
                .testTag("profile_avatar_button"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(c.teal),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ElimuUtils.initials(userName),
                    color = c.tealInk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
fun ElimuPageHeader(
    title: String,
    subtitle: String,
    selectedClass: String,
    userName: String,
    onSelectClass: (String) -> Unit,
    onProfileClick: () -> Unit,
    backLabel: String? = null,
    onBackClick: (() -> Unit)? = null,
    classOptions: List<String> = CurriculumData.classNames
) {
    val c = ElimuTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        if (backLabel != null && onBackClick != null) {
            ElimuBackLink(label = backLabel, onClick = onBackClick)
        }
        ElimuTopBar(
            selectedClass = selectedClass,
            userName = userName,
            onLightHeader = false,
            onSelectClass = onSelectClass,
            onProfileClick = onProfileClick,
            classOptions = classOptions
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = c.ink
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = c.mute
        )
    }
}

@Composable
fun ElimuBackLink(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(end = 12.dp, top = 4.dp, bottom = 4.dp)
            .testTag("back_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = label,
            tint = c.teal,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            color = c.teal,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

@Composable
fun ElimuCard(
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = ElimuTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(shape)
                        .clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = c.surf,
        border = BorderStroke(1.dp, borderColor ?: c.line),
        shadowElevation = if (c.isDark) 2.dp else 3.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun ElimuPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    enabled: Boolean = true
) {
    val c = ElimuTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "btn_scale"
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = c.teal,
            contentColor = c.tealInk
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 4.dp,
            pressedElevation = 1.dp
        ),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ElimuGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    testTag: String? = null
) {
    val c = ElimuTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "ghost_scale"
    )
    val bg by animateColorAsState(
        targetValue = if (isActive) c.teal else c.surf2,
        animationSpec = tween(180),
        label = "ghost_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (isActive) c.tealInk else c.ink,
        animationSpec = tween(180),
        label = "ghost_fg"
    )
    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = fg
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ElimuSectionTitle(
    title: String,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = c.ink,
        modifier = modifier.padding(top = 18.dp, bottom = 8.dp)
    )
}

@Composable
fun ElimuFieldLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = c.mute,
        modifier = modifier.padding(top = 10.dp, bottom = 4.dp)
    )
}

@Composable
fun ElimuTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    testTag: String? = null,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            ElimuFieldLabel(text = label)
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (placeholder.isNotEmpty()) {
                { Text(placeholder, color = c.mute.copy(alpha = 0.7f)) }
            } else null,
            singleLine = singleLine,
            minLines = minLines,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.surf,
                unfocusedContainerColor = c.surf,
                focusedBorderColor = c.teal,
                unfocusedBorderColor = c.line,
                focusedTextColor = c.ink,
                unfocusedTextColor = c.ink,
                cursorColor = c.teal
            ),
            textStyle = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        )
    }
}

data class DropdownOption(
    val value: String,
    val label: String
)

@Composable
fun ElimuDropdownField(
    label: String,
    selectedValue: String,
    options: List<DropdownOption>,
    onSelect: (String) -> Unit,
    testTag: String? = null,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.value == selectedValue }?.label ?: selectedValue

    Column(modifier = modifier.fillMaxWidth()) {
        ElimuFieldLabel(text = label)
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.DropdownList) { expanded = true }
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
                shape = RoundedCornerShape(14.dp),
                color = c.surf,
                border = BorderStroke(1.dp, if (expanded) c.teal else c.line)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = selectedLabel,
                        color = c.ink,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = label,
                        tint = c.mute
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = c.surf
            ) {
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = opt.label,
                                color = if (opt.value == selectedValue) c.teal else c.ink,
                                fontWeight = if (opt.value == selectedValue) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelect(opt.value)
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElimuDateField(
    label: String,
    isoDate: String,
    onDateSelected: (String) -> Unit,
    maxToday: Boolean = false,
    testTag: String? = null,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    var showPicker by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        ElimuFieldLabel(text = label)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { showPicker = true }
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
            shape = RoundedCornerShape(14.dp),
            color = c.surf,
            border = BorderStroke(1.dp, c.line)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = isoDate.ifBlank { ElimuUtils.todayIso() },
                    color = c.ink,
                    style = MaterialTheme.typography.bodyLarge
                )
                Icon(
                    imageVector = Icons.Rounded.CalendarToday,
                    contentDescription = "Choose $label",
                    tint = c.teal,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    if (showPicker) {
        val initialMillis = remember(isoDate) {
            val utcCal = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            val parsed = ElimuUtils.parseIso(isoDate.ifBlank { ElimuUtils.todayIso() })
            utcCal.set(
                parsed.get(java.util.Calendar.YEAR),
                parsed.get(java.util.Calendar.MONTH),
                parsed.get(java.util.Calendar.DAY_OF_MONTH),
                0, 0, 0
            )
            utcCal.set(java.util.Calendar.MILLISECOND, 0)
            utcCal.timeInMillis
        }
        val todayEndMillis = remember {
            val now = java.util.Calendar.getInstance()
            val utcCal = java.util.Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            utcCal.set(
                now.get(java.util.Calendar.YEAR),
                now.get(java.util.Calendar.MONTH),
                now.get(java.util.Calendar.DAY_OF_MONTH),
                23, 59, 59
            )
            utcCal.timeInMillis
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = if (maxToday) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        utcTimeMillis <= todayEndMillis
                }
            } else {
                object : SelectableDates {}
            }
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onDateSelected(fmt.format(Date(millis)))
                        }
                        showPicker = false
                    }
                ) {
                    Text("OK", color = c.teal, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("Cancel", color = c.mute)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
fun ElimuSegmentedTabs(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(14.dp),
        color = c.surf2
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (key, label) ->
                val selected = key == selectedKey
                val bgColor by animateColorAsState(
                    targetValue = if (selected) c.surf else Color.Transparent,
                    animationSpec = tween(180),
                    label = "seg_bg"
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) c.ink else c.mute,
                    animationSpec = tween(180),
                    label = "seg_fg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .then(
                            if (selected) Modifier.shadow(1.dp, RoundedCornerShape(10.dp)) else Modifier
                        )
                        .clip(RoundedCornerShape(10.dp))
                        .background(bgColor)
                        .clickable(role = Role.Tab) { onSelect(key) }
                        .padding(vertical = 9.dp)
                        .testTag("tab_$key"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ElimuSummaryRow(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (value, label) ->
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = c.surf,
                border = BorderStroke(1.dp, c.line)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = value,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.ink
                    )
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        color = c.mute,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun ElimuAvatar(
    name: String,
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(c.surf2),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = ElimuUtils.initials(name),
            color = c.teal,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
    }
}

@Composable
fun ElimuLevelBadge(
    level: String,
    modifier: Modifier = Modifier
) {
    val c = ElimuTheme.colors
    val (bg, fg) = when {
        level.startsWith("EE") -> c.ok.copy(alpha = 0.18f) to c.ok
        level.startsWith("ME") -> c.teal.copy(alpha = 0.16f) to c.teal
        level.startsWith("AE") -> c.warn.copy(alpha = 0.18f) to c.warn
        level.startsWith("BE") -> c.bad.copy(alpha = 0.16f) to c.bad
        else -> c.surf2 to c.mute
    }
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = level.ifEmpty { "\u2013" },
            color = fg,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ElimuIconBadge(
    icon: ImageVector,
    accent: Color,
    contentDescription: String? = null,
    size: Dp = 50.dp,
    cornerRadius: Dp = 17.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(accent.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = accent,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun ElimuAccordionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = ElimuTheme.colors
    var expanded by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "acc_rot"
    )

    ElimuCard(
        modifier = modifier
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        onClick = { expanded = !expanded }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.ink
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.mute
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = c.mute,
                modifier = Modifier.rotate(rotation)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                content = content
            )
        }
    }
}

@Composable
fun ElimuDetailLine(
    label: String,
    value: String
) {
    if (value.isBlank()) return
    val c = ElimuTheme.colors
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = c.mute
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = c.ink
        )
    }
}

@Composable
fun ElimuSchoolHeaderCard(
    title: String,
    className: String,
    subject: String,
    teacherName: String,
    term: String = ElimuUtils.currentTermLabel()
) {
    val c = ElimuTheme.colors
    ElimuCard {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = c.ink
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "ElimuTrack School \u00B7 ${ElimuUtils.gradeOf(className)} \u00B7 $subject \u00B7 $term",
            style = MaterialTheme.typography.bodySmall,
            color = c.mute
        )
        Text(
            text = "Teacher: $teacherName",
            style = MaterialTheme.typography.bodySmall,
            color = c.mute
        )
    }
}
