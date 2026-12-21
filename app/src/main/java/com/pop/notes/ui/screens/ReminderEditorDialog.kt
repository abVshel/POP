package com.pop.notes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pop.notes.R
import com.pop.notes.data.local.NoteWithReminders
import com.pop.notes.data.model.NoteLineParser
import com.pop.notes.data.model.RepeatRule
import com.pop.notes.ui.components.PopBadge
import com.pop.notes.ui.components.PopButton
import com.pop.notes.ui.components.PopButtonVariant
import com.pop.notes.ui.components.PopDivider
import com.pop.notes.ui.components.PopIconButton
import com.pop.notes.ui.components.PopTextField
import com.pop.notes.ui.components.popErrorShake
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
    val initialRepeatRule: RepeatRule = RepeatRule.NONE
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
        repeatRule: RepeatRule
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val colors = PopTheme.colors
    val zone = ZoneId.systemDefault()

    val defaultDateTime = remember(target.initialTriggerAtMillis) {
        if (target.initialTriggerAtMillis != null && target.initialTriggerAtMillis > System.currentTimeMillis()) {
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

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf<String?>(null) }
    var timeError by remember { mutableStateOf<String?>(null) }
    var shakeTrigger by remember { mutableIntStateOf(0) }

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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PopTheme.spacing.lg)
                .popErrorShake(shakeTrigger)
                .background(colors.surfaceElevated, RoundedCornerShape(PopTheme.radii.sharp))
                .border(PopTheme.radii.borderWidth, colors.borderStrong, RoundedCornerShape(PopTheme.radii.sharp))
                .verticalScroll(rememberScrollState())
                .padding(PopTheme.spacing.lg)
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
                    text = if (target.reminderId == null) "ATUR PENGINGAT" else "EDIT PENGINGAT",
                    style = PopTheme.typography.sectionHeader.copy(color = colors.textPrimary),
                    modifier = Modifier.weight(1f)
                )
                PopIconButton(
                    iconRes = R.drawable.ic_pop_close,
                    contentDescription = "Tutup",
                    onClick = onDismiss,
                    bordered = false
                )
            }

            Spacer(modifier = Modifier.height(PopTheme.spacing.sm))
            PopDivider()
            Spacer(modifier = Modifier.height(PopTheme.spacing.md))

            // Linked Note / Line Context
            if (selectedNoteTitle != null || target.lineIndex != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface, RoundedCornerShape(PopTheme.radii.sharp))
                        .border(PopTheme.radii.borderWidth, colors.borderHairline, RoundedCornerShape(PopTheme.radii.sharp))
                        .padding(PopTheme.spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_pop_line_link),
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
                    if (target.lineIndex != null) {
                        PopBadge(text = NoteLineParser.formatLineBadge(target.lineIndex))
                        Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
                    }
                    Text(
                        text = selectedNoteTitle ?: "Catatan baru",
                        style = PopTheme.typography.timestamp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(PopTheme.spacing.md))
            }

            // Optional Note Selector when opened from Reminders Tab
            if (allowNoteSelection && availableNotes.isNotEmpty() && target.lineIndex == null) {
                Text(
                    text = "TAUTKAN KE CATATAN",
                    style = PopTheme.typography.sectionHeader,
                    color = colors.textMuted
                )
                Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)
                ) {
                    SelectableChip(
                        label = "+ CATATAN BARU",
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
                label = "Label Pengingat",
                placeholder = "Mis. Kirim revisi laporan...",
                errorText = titleError
            )

            Spacer(modifier = Modifier.height(PopTheme.spacing.md))

            // Quick Presets
            Text(
                text = "PINTASAN WAKTU",
                style = PopTheme.typography.sectionHeader,
                color = colors.textMuted
            )
            Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)
            ) {
                SelectableChip(label = "+15M", selected = false, onClick = {
                    val dt = LocalDateTime.now(zone).plusMinutes(15)
                    selectedDate = dt.toLocalDate()
                    selectedTime = dt.toLocalTime().withSecond(0).withNano(0)
                    timeError = null
                })
                SelectableChip(label = "+1 JAM", selected = false, onClick = {
                    val dt = LocalDateTime.now(zone).plusHours(1)
                    selectedDate = dt.toLocalDate()
                    selectedTime = dt.toLocalTime().withSecond(0).withNano(0)
                    timeError = null
                })
                SelectableChip(label = "18:00", selected = false, onClick = {
                    val now = LocalDateTime.now(zone)
                    val todaySix = LocalDateTime.of(now.toLocalDate(), LocalTime.of(18, 0))
                    val targetDt = if (todaySix.isAfter(now)) todaySix else todaySix.plusDays(1)
                    selectedDate = targetDt.toLocalDate()
                    selectedTime = targetDt.toLocalTime()
                    timeError = null
                })
                SelectableChip(label = "BESOK 09:00", selected = false, onClick = {
                    selectedDate = LocalDate.now(zone).plusDays(1)
                    selectedTime = LocalTime.of(9, 0)
                    timeError = null
                })
            }

            Spacer(modifier = Modifier.height(PopTheme.spacing.md))

            // Date & Time Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.sm)
            ) {
                Column(modifier = Modifier.weight(1.35f)) {
                    Text(
                        text = "TANGGAL",
                        style = PopTheme.typography.sectionHeader,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
                    PopButton(
                        text = PopDateFormatters.formatFullDate(selectedDate),
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true
                    )
                }
                Column(modifier = Modifier.weight(0.9f)) {
                    Text(
                        text = "JAM",
                        style = PopTheme.typography.sectionHeader,
                        color = colors.textMuted
                    )
                    Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
                    PopButton(
                        text = PopDateFormatters.formatTime(selectedTime),
                        onClick = { showTimePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                        compact = true
                    )
                }
            }
            if (timeError != null) {
                Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
                Text(
                    text = "[!] $timeError",
                    style = PopTheme.typography.timestamp,
                    color = colors.statusOverdue
                )
            }

            Spacer(modifier = Modifier.height(PopTheme.spacing.md))

            // Repeat Rule Selector
            Text(
                text = "ULANGI",
                style = PopTheme.typography.sectionHeader,
                color = colors.textMuted
            )
            Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)
            ) {
                RepeatRule.entries.forEach { rule ->
                    SelectableChip(
                        label = rule.displayLabel,
                        selected = selectedRepeat == rule,
                        onClick = { selectedRepeat = rule }
                    )
                }
            }

            Spacer(modifier = Modifier.height(PopTheme.spacing.lg))
            PopDivider()
            Spacer(modifier = Modifier.height(PopTheme.spacing.md))

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (target.reminderId != null && onDelete != null) {
                    PopButton(
                        text = "Hapus",
                        iconRes = R.drawable.ic_pop_delete,
                        variant = PopButtonVariant.Destructive,
                        compact = true,
                        onClick = { onDelete(target.reminderId) }
                    )
                } else {
                    PopButton(
                        text = "Batal",
                        variant = PopButtonVariant.Ghost,
                        compact = true,
                        onClick = onDismiss
                    )
                }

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
                            titleError = "Label pengingat wajib diisi."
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
                                selectedRepeat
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
                        timeError = null
                    }
                    showDatePicker = false
                }) {
                    Text("PILIH", style = PopTheme.typography.buttonLabel, color = colors.textPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("BATAL", style = PopTheme.typography.buttonLabel, color = colors.textMuted)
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
                    .background(colors.surfaceElevated, RoundedCornerShape(PopTheme.radii.sharp))
                    .border(PopTheme.radii.borderWidth, colors.borderStrong, RoundedCornerShape(PopTheme.radii.sharp))
                    .padding(PopTheme.spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "PILIH JAM",
                    style = PopTheme.typography.sectionHeader,
                    color = colors.textMuted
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
    val shape = RoundedCornerShape(PopTheme.radii.sharp)
    val bg = if (selected) colors.accent else colors.surface
    val fg = if (selected) colors.onAccent else colors.textSecondary
    val border = if (selected) colors.accent else colors.borderHairline

    Box(
        modifier = Modifier
            .background(bg, shape)
            .border(PopTheme.radii.borderWidth, border, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = PopTheme.typography.badge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
