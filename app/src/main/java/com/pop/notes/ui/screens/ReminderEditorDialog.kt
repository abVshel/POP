package com.pop.notes.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pop.notes.R
import com.pop.notes.data.local.NoteWithReminders
import com.pop.notes.data.model.ReminderPriorityPolicy
import com.pop.notes.data.model.RepeatRule
import com.pop.notes.ui.components.PopBadge
import com.pop.notes.ui.components.PopButton
import com.pop.notes.ui.components.PopButtonVariant
import com.pop.notes.ui.components.PopDivider
import com.pop.notes.ui.components.PopIconButton
import com.pop.notes.ui.components.PopTextField
import com.pop.notes.ui.components.popErrorShake
import com.pop.notes.ui.theme.PopMotion
import com.pop.notes.ui.theme.PopTheme
import com.pop.notes.ui.util.PopDateFormatters
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

data class ReminderDraftTarget(
    val reminderId: Long? = null,
    val noteId: Long? = null,
    val noteTitle: String? = null,
    val lineIndex: Int? = null,
    val lineSnippet: String? = null,
    val initialTitle: String = "",
    val initialTriggerAtMillis: Long? = null,
    val initialRepeatRule: RepeatRule = RepeatRule.NONE,
    val initialNagEvery5Min: Boolean = false,
    val initialIsPriority: Boolean = false,
    val initialPrioritySpamLeadMinutes: Int = ReminderPriorityPolicy.DEFAULT_LEAD_MINUTES,
    val smartSuggestionLabel: String? = null
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderEditorDialog(
    target: ReminderDraftTarget,
    availableNotes: List<NoteWithReminders>,
    allowNoteSelection: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        reminderId: Long?,
        noteId: Long?,
        lineIndex: Int?,
        lineSnippet: String?,
        title: String,
        triggerAtMillis: Long,
        repeatRule: RepeatRule,
        nagEvery5Min: Boolean,
        isPriority: Boolean,
        prioritySpamLeadMinutes: Int
    ) -> Unit,
    onDelete: ((Long, Rect?) -> Unit)? = null
) {
    val colors = PopTheme.colors
    val zone = ZoneId.systemDefault()

    val defaultDateTime = remember(target.initialTriggerAtMillis) {
        if (target.initialTriggerAtMillis != null && target.initialTriggerAtMillis > System.currentTimeMillis() - 60_000L) {
            Instant.ofEpochMilli(target.initialTriggerAtMillis).atZone(zone).toLocalDateTime()
        } else {
            LocalDateTime.now(zone).plusHours(1).withSecond(0).withNano(0)
        }
    }

    var title by remember(target) {
        mutableStateOf(
            target.initialTitle.ifBlank {
                target.lineSnippet ?: target.noteTitle.orEmpty()
            }
        )
    }
    var selectedNoteId by remember(target) { mutableStateOf(target.noteId) }
    var selectedDate by remember(target) { mutableStateOf(defaultDateTime.toLocalDate()) }
    var selectedTime by remember(target) { mutableStateOf(defaultDateTime.toLocalTime().withSecond(0).withNano(0)) }
    var selectedRepeat by remember(target) { mutableStateOf(target.initialRepeatRule) }
    var nagEvery5Min by remember(target) { mutableStateOf(target.initialNagEvery5Min) }
    var isPriority by remember(target) { mutableStateOf(target.initialIsPriority) }
    var priorityLeadMinutes by remember(target) { mutableIntStateOf(target.initialPrioritySpamLeadMinutes) }
    var selectedPresetIndex by remember(target) { mutableStateOf<Int?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf<String?>(null) }
    var timeError by remember { mutableStateOf<String?>(null) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    var dialogBounds by remember { mutableStateOf<Rect?>(null) }

    val selectedNoteTitle = remember(selectedNoteId, availableNotes, target.noteTitle) {
        if (selectedNoteId != null && selectedNoteId!! > 0L) {
            availableNotes.firstOrNull { it.note.id == selectedNoteId }?.note?.title
                ?.ifBlank { "Catatan tanpa judul" }
                ?: target.noteTitle
                ?: "Catatan terhubung"
        } else {
            null
        }
    }

    val dialogShape = RoundedCornerShape(PopTheme.radii.subtle)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PopTheme.spacing.lg)
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        dialogBounds = coords.boundsInRoot()
                    }
                }
                .popErrorShake(shakeTrigger)
                .background(colors.surfaceElevated, dialogShape)
                .border(PopTheme.radii.borderWidth, colors.borderStrong, dialogShape)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_pop_bell),
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(PopTheme.spacing.sm))
                Text(
                    text = if (target.reminderId == null) "Atur Pengingat" else "Edit Pengingat",
                    style = PopTheme.typography.noteTitle,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                PopIconButton(
                    iconRes = R.drawable.ic_pop_close,
                    contentDescription = "Tutup",
                    onClick = onDismiss,
                    bordered = false
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            PopDivider()
            Spacer(modifier = Modifier.height(PopTheme.spacing.md))

            // Linked Note / Line Context
            if (selectedNoteTitle != null || target.lineIndex != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface, RoundedCornerShape(PopTheme.radii.sharp))
                        .border(PopTheme.radii.borderWidth, colors.borderHairline, RoundedCornerShape(PopTheme.radii.sharp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (target.lineIndex != null) "◈" else "·",
                        style = PopTheme.typography.codeLine,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = selectedNoteTitle ?: "Catatan baru",
                        style = PopTheme.typography.caption,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (target.lineIndex != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        PopBadge(text = "Baris catatan")
                    }
                }
                if (!target.smartSuggestionLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "◈ Waktu terdeteksi: ${target.smartSuggestionLabel}",
                        style = PopTheme.typography.timestamp,
                        color = colors.textMuted
                    )
                }
                Spacer(modifier = Modifier.height(PopTheme.spacing.md))
            }

            // Optional Note Selector when opened from Reminders Tab
            if (allowNoteSelection && availableNotes.isNotEmpty() && target.lineIndex == null) {
                Text(
                    text = "Tautkan ke catatan",
                    style = PopTheme.typography.caption,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectableChip(
                        label = "+ Catatan baru",
                        selected = selectedNoteId == null,
                        onClick = { selectedNoteId = null }
                    )
                    availableNotes.take(6).forEach { noteItem ->
                        val chipLabel = noteItem.note.title
                            .ifBlank { "Tanpa judul" }
                            .take(18)
                        SelectableChip(
                            label = chipLabel,
                            selected = selectedNoteId == noteItem.note.id,
                            onClick = {
                                selectedNoteId = noteItem.note.id
                                if (title.isBlank()) {
                                    title = noteItem.note.title
                                }
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(PopTheme.spacing.md))
            }

            // Label Input
            PopTextField(
                value = title,
                onValueChange = {
                    title = it
                    titleError = null
                },
                label = "Apa yang ingin diingatkan?",
                placeholder = "Mis. Kirim revisi laporan…",
                errorText = titleError
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Quick Presets with breathing room and active highlight
            Text(
                text = "Pintasan waktu",
                style = PopTheme.typography.caption,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectableChip(label = "+15m", selected = selectedPresetIndex == 0, onClick = {
                    val dt = LocalDateTime.now(zone).plusMinutes(15)
                    selectedDate = dt.toLocalDate()
                    selectedTime = dt.toLocalTime().withSecond(0).withNano(0)
                    selectedPresetIndex = 0
                    timeError = null
                })
                SelectableChip(label = "+1 jam", selected = selectedPresetIndex == 1, onClick = {
                    val dt = LocalDateTime.now(zone).plusHours(1)
                    selectedDate = dt.toLocalDate()
                    selectedTime = dt.toLocalTime().withSecond(0).withNano(0)
                    selectedPresetIndex = 1
                    timeError = null
                })
                SelectableChip(label = "18:00", selected = selectedPresetIndex == 2, onClick = {
                    val now = LocalDateTime.now(zone)
                    val todaySix = LocalDateTime.of(now.toLocalDate(), LocalTime.of(18, 0))
                    val targetDt = if (todaySix.isAfter(now)) todaySix else todaySix.plusDays(1)
                    selectedDate = targetDt.toLocalDate()
                    selectedTime = targetDt.toLocalTime()
                    selectedPresetIndex = 2
                    timeError = null
                })
                SelectableChip(label = "Besok 09:00", selected = selectedPresetIndex == 3, onClick = {
                    selectedDate = LocalDate.now(zone).plusDays(1)
                    selectedTime = LocalTime.of(9, 0)
                    selectedPresetIndex = 3
                    timeError = null
                })
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Date & Time Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1.35f)) {
                    Text(
                        text = "Tanggal",
                        style = PopTheme.typography.caption,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    PopButton(
                        text = PopDateFormatters.formatFullDate(selectedDate),
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true
                    )
                }
                Column(modifier = Modifier.weight(0.9f)) {
                    Text(
                        text = "Jam",
                        style = PopTheme.typography.caption,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    PopButton(
                        text = PopDateFormatters.formatTime(selectedTime),
                        onClick = { showTimePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true
                    )
                }
            }
            if (timeError != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = timeError!!,
                    style = PopTheme.typography.caption,
                    color = colors.statusOverdue
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Repeat Rule Selector
            Text(
                text = "Ulangi",
                style = PopTheme.typography.caption,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RepeatRule.entries.forEach { rule ->
                    SelectableChip(
                        label = rule.displayLabel,
                        selected = selectedRepeat == rule,
                        onClick = { selectedRepeat = rule }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // High-Priority Toggle (Danger Red Editorial Accent + 1x/min Spam Lead Time)
            val priorityBg by animateColorAsState(
                targetValue = if (isPriority) colors.dangerContainer else colors.surface,
                animationSpec = tween(PopMotion.microMs),
                label = "priority_toggle_bg"
            )
            val priorityBorder by animateColorAsState(
                targetValue = if (isPriority) colors.danger else colors.borderHairline,
                animationSpec = tween(PopMotion.microMs),
                label = "priority_toggle_border"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(priorityBg, RoundedCornerShape(PopTheme.radii.sharp))
                    .border(1.dp, priorityBorder, RoundedCornerShape(PopTheme.radii.sharp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { isPriority = !isPriority }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isPriority) "[!]" else "[ ]",
                        style = PopTheme.typography.codeLine,
                        color = if (isPriority) colors.danger else colors.textMuted
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Prioritas Tinggi",
                            style = PopTheme.typography.buttonLabel,
                            color = if (isPriority) colors.danger else colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Notif tiap 1 menit hingga Selesai",
                            style = PopTheme.typography.caption,
                            color = if (isPriority) colors.textSecondary else colors.textMuted
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isPriority,
                    enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Mulai ingatkan sebelum jadwal:",
                            style = PopTheme.typography.caption,
                            color = colors.textSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReminderPriorityPolicy.LEAD_TIME_OPTIONS_MINUTES.forEach { leadMin ->
                                val selected = priorityLeadMinutes == leadMin
                                val chipBg = if (selected) colors.danger else colors.surface
                                val chipText = if (selected) colors.onAccent else colors.textSecondary
                                val chipBorder = if (selected) colors.danger else colors.borderStrong
                                Box(
                                    modifier = Modifier
                                        .background(chipBg, RoundedCornerShape(PopTheme.radii.sharp))
                                        .border(1.dp, chipBorder, RoundedCornerShape(PopTheme.radii.sharp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { priorityLeadMinutes = leadMin }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = ReminderPriorityPolicy.formatLeadOptionLabel(leadMin),
                                        style = PopTheme.typography.badge,
                                        color = chipText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 5-Minute Nagging Reminder Toggle (Editorial Monochrome ASCII)
            val nagBg by animateColorAsState(
                targetValue = if (nagEvery5Min) colors.surfaceElevated else colors.surface,
                animationSpec = tween(PopMotion.microMs),
                label = "nag_toggle_bg"
            )
            val nagBorder by animateColorAsState(
                targetValue = if (nagEvery5Min) colors.borderStrong else colors.borderHairline,
                animationSpec = tween(PopMotion.microMs),
                label = "nag_toggle_border"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(nagBg, RoundedCornerShape(PopTheme.radii.sharp))
                    .border(1.dp, nagBorder, RoundedCornerShape(PopTheme.radii.sharp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { nagEvery5Min = !nagEvery5Min }
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (nagEvery5Min) "[✓]" else "[ ]",
                    style = PopTheme.typography.codeLine,
                    color = if (nagEvery5Min) colors.textPrimary else colors.textMuted
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ingatkan ulang tiap 5 menit",
                        style = PopTheme.typography.buttonLabel,
                        color = if (nagEvery5Min) colors.textPrimary else colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Berulang hingga Selesai atau pindah hari",
                        style = PopTheme.typography.caption,
                        color = colors.textMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            PopDivider()
            Spacer(modifier = Modifier.height(PopTheme.spacing.lg))

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (target.reminderId != null && onDelete != null) {
                    PopButton(
                        text = "Hapus",
                        iconRes = R.drawable.ic_pop_delete,
                        variant = PopButtonVariant.Destructive,
                        compact = true,
                        onClick = { onDelete(target.reminderId, dialogBounds) }
                    )
                } else {
                    PopButton(
                        text = "Batal",
                        variant = PopButtonVariant.Ghost,
                        onClick = onDismiss
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                PopButton(
                    text = if (target.reminderId == null) "Jadwalkan" else "Simpan",
                    iconRes = R.drawable.ic_pop_check,
                    variant = PopButtonVariant.Primary,
                    onClick = {
                        val trimmedTitle = title.trim()
                        val triggerMillis = LocalDateTime.of(selectedDate, selectedTime)
                            .atZone(zone)
                            .toInstant()
                            .toEpochMilli()

                        var valid = true
                        if (trimmedTitle.isEmpty()) {
                            titleError = "Isi label pengingat terlebih dahulu."
                            valid = false
                        }
                        if (triggerMillis <= System.currentTimeMillis() - 30_000L) {
                            timeError = "Pilih waktu yang berada di masa depan."
                            valid = false
                        }
                        if (!valid) {
                            shakeTrigger++
                        } else {
                            onSave(
                                target.reminderId,
                                selectedNoteId,
                                target.lineIndex,
                                target.lineSnippet,
                                trimmedTitle,
                                triggerMillis,
                                selectedRepeat,
                                nagEvery5Min,
                                isPriority,
                                priorityLeadMinutes
                            )
                        }
                    }
                )
            }
        }
    }

    if (showDatePicker) {
        val initialUtcMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { utcMillis ->
                        selectedDate = Instant.ofEpochMilli(utcMillis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        selectedPresetIndex = null
                        timeError = null
                    }
                    showDatePicker = false
                }) {
                    Text("Pilih", style = PopTheme.typography.buttonLabel, color = colors.textPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal", style = PopTheme.typography.buttonLabel, color = colors.textMuted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedTime.hour,
            initialMinute = selectedTime.minute,
            is24Hour = true
        )
        Dialog(onDismissRequest = { showTimePicker = false }) {
            Column(
                modifier = Modifier
                    .background(colors.surfaceElevated, dialogShape)
                    .border(PopTheme.radii.borderWidth, colors.borderStrong, dialogShape)
                    .padding(PopTheme.spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Pilih Jam",
                    style = PopTheme.typography.noteTitle,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(PopTheme.spacing.md))
                TimePicker(state = timePickerState)
                Spacer(modifier = Modifier.height(PopTheme.spacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    PopButton(
                        text = "Batal",
                        variant = PopButtonVariant.Ghost,
                        compact = true,
                        onClick = { showTimePicker = false }
                    )
                    Spacer(modifier = Modifier.width(PopTheme.spacing.sm))
                    PopButton(
                        text = "Pilih",
                        variant = PopButtonVariant.Primary,
                        compact = true,
                        onClick = {
                            selectedTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                            selectedPresetIndex = null
                            timeError = null
                            showTimePicker = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = PopTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
        label = "chip_scale"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.surface,
        animationSpec = tween(durationMillis = PopMotion.microMs),
        label = "chip_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) colors.onAccent else colors.textSecondary,
        animationSpec = tween(durationMillis = PopMotion.microMs),
        label = "chip_fg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.borderHairline,
        animationSpec = tween(durationMillis = PopMotion.microMs),
        label = "chip_border"
    )
    val shape = RoundedCornerShape(PopTheme.radii.sharp)

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(bg, shape)
            .border(PopTheme.radii.borderWidth, border, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = PopTheme.typography.badge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
