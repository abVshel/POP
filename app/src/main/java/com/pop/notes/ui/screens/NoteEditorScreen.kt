package com.pop.notes.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pop.notes.R
import com.pop.notes.data.local.ReminderEntity
import com.pop.notes.data.model.NoteLineParser
import com.pop.notes.data.model.ReminderStatus
import com.pop.notes.data.model.RepeatRule
import com.pop.notes.ui.PopViewModel
import com.pop.notes.ui.components.AsciiDisintegrationController
import com.pop.notes.ui.components.PopBadge
import com.pop.notes.ui.components.PopButton
import com.pop.notes.ui.components.PopButtonVariant
import com.pop.notes.ui.components.PopCard
import com.pop.notes.ui.components.PopDivider
import com.pop.notes.ui.components.PopIconButton
import com.pop.notes.ui.theme.PopTheme
import com.pop.notes.ui.util.PopDateFormatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    initialNoteId: Long,
    highlightLineIndex: Int?,
    viewModel: PopViewModel,
    disintegrationController: AsciiDisintegrationController,
    onBack: () -> Unit,
    onOpenReminderEditor: (ReminderDraftTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    var currentNoteId by remember(initialNoteId) { mutableStateOf(initialNoteId) }
    val observedNoteFlow = remember(currentNoteId) { viewModel.observeNote(currentNoteId) }
    val observedNote by observedNoteFlow.collectAsStateWithLifecycle(initialValue = null)

    var title by remember(initialNoteId) { mutableStateOf("") }
    var content by remember(initialNoteId) { mutableStateOf("") }
    var isPinned by remember(initialNoteId) { mutableStateOf(false) }
    var isArchived by remember(initialNoteId) { mutableStateOf(false) }
    var initializedFromDb by remember(initialNoteId) { mutableStateOf(initialNoteId <= 0L) }
    var showLinePicker by remember(highlightLineIndex) { mutableStateOf(highlightLineIndex != null) }

    LaunchedEffect(observedNote?.note?.id) {
        val loaded = observedNote?.note ?: return@LaunchedEffect
        if (!initializedFromDb) {
            title = loaded.title
            content = loaded.content
            isPinned = loaded.isPinned
            isArchived = loaded.isArchived
            initializedFromDb = true
        }
    }

    val attachedReminders: List<ReminderEntity> = remember(observedNote?.reminders) {
        observedNote?.reminders
            ?.sortedWith(compareBy({ !ReminderStatus.fromName(it.status).isActive() }, { it.triggerAtMillis }))
            ?: emptyList()
    }

    val parsedLines = remember(content) { NoteLineParser.parseNonEmptyLines(content) }

    fun persistAndThen(showToast: Boolean, after: (Long) -> Unit) {
        val hasText = title.isNotBlank() || content.isNotBlank()
        if (!hasText && currentNoteId <= 0L) {
            after(0L)
            return
        }
        viewModel.saveNote(
            noteId = currentNoteId.takeIf { it > 0L },
            title = title,
            content = content,
            isPinned = isPinned,
            showMessage = showToast,
            onSaved = { savedId ->
                currentNoteId = savedId
                after(savedId)
            }
        )
    }

    fun handleBack() {
        persistAndThen(showToast = false) { onBack() }
    }

    BackHandler(onBack = ::handleBack)

    Column(modifier = modifier.fillMaxSize()) {
        // Editor Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PopTheme.spacing.md, vertical = PopTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PopIconButton(
                iconRes = R.drawable.ic_pop_back,
                contentDescription = "Kembali",
                onClick = ::handleBack
            )
            Spacer(modifier = Modifier.width(PopTheme.spacing.sm))
            Text(
                text = if (currentNoteId > 0L) "NOTE #${currentNoteId.toString().padStart(2, '0')}" else "CATATAN BARU",
                style = PopTheme.typography.sectionHeader,
                color = colors.textMuted,
                modifier = Modifier.weight(1f)
            )
            PopIconButton(
                iconRes = R.drawable.ic_pop_pin,
                contentDescription = "Sematkan",
                tint = if (isPinned) colors.textPrimary else colors.textMuted,
                bordered = false,
                onClick = {
                    isPinned = !isPinned
                    if (currentNoteId > 0L) {
                        viewModel.togglePin(currentNoteId, !isPinned)
                    }
                }
            )
            if (currentNoteId > 0L) {
                PopIconButton(
                    iconRes = if (isArchived) R.drawable.ic_pop_unarchive else R.drawable.ic_pop_archive,
                    contentDescription = if (isArchived) "Pulihkan" else "Arsipkan",
                    tint = colors.textMuted,
                    bordered = false,
                    onClick = {
                        viewModel.setArchived(currentNoteId, !isArchived)
                        onBack()
                    }
                )
                PopIconButton(
                    iconRes = R.drawable.ic_pop_delete,
                    contentDescription = "Hapus",
                    tint = colors.statusOverdue,
                    bordered = false,
                    onClick = {
                        viewModel.deleteNote(currentNoteId) { onBack() }
                    }
                )
            }
            Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
            PopButton(
                text = "Simpan",
                variant = PopButtonVariant.Primary,
                compact = true,
                onClick = { persistAndThen(showToast = true) {} }
            )
        }

        PopDivider()

        // Scrollable Editorial Writing Canvas
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PopTheme.spacing.lg, vertical = PopTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.md)
        ) {
            // Title Field
            Box(modifier = Modifier.fillMaxWidth()) {
                if (title.isEmpty()) {
                    Text(
                        text = "Judul catatan...",
                        style = PopTheme.typography.editorTitle,
                        color = colors.textMuted
                    )
                }
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = PopTheme.typography.editorTitle.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Quick Metadata Bar + Whole-Note Reminder Trigger
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                PopBadge(text = "${parsedLines.size} BARIS")
                PopButton(
                    text = "+ Pengingat Catatan",
                    iconRes = R.drawable.ic_pop_bell,
                    variant = PopButtonVariant.Secondary,
                    compact = true,
                    onClick = {
                        persistAndThen(showToast = false) { savedId ->
                            if (savedId > 0L) {
                                onOpenReminderEditor(
                                    ReminderDraftTarget(
                                        noteId = savedId,
                                        noteTitle = title.ifBlank { "Catatan tanpa judul" },
                                        initialTitle = title.ifBlank {
                                            parsedLines.firstOrNull()?.text.orEmpty()
                                        }
                                    )
                                )
                            } else {
                                viewModel.postFeedback("Tulis judul atau isi dulu", isError = true)
                            }
                        }
                    }
                )
                PopButton(
                    text = if (showLinePicker) "Tutup Baris" else "Baris → Alarm",
                    iconRes = R.drawable.ic_pop_line_link,
                    variant = if (showLinePicker) PopButtonVariant.Primary else PopButtonVariant.Ghost,
                    compact = true,
                    onClick = { showLinePicker = !showLinePicker }
                )
            }

            PopDivider()

            // Multiline Body Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 210.dp)
            ) {
                if (content.isEmpty()) {
                    Text(
                        text = "Tulis catatan Anda di sini.\nSetiap baris baru bisa dijadikan pengingat terpisah melalui tombol [BARIS → ALARM].",
                        style = PopTheme.typography.noteBody,
                        color = colors.textMuted
                    )
                }
                BasicTextField(
                    value = content,
                    onValueChange = { content = it },
                    textStyle = PopTheme.typography.noteBody.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 210.dp)
                )
            }

            // Line-Level Reminder Picker ("Tandai Baris -> Pengingat")
            if (showLinePicker) {
                PopDivider(label = "Pilih Baris untuk Pengingat", count = parsedLines.size)
                if (parsedLines.isEmpty()) {
                    Text(
                        text = "[i] Tulis minimal satu baris pada isi catatan terlebih dahulu.",
                        style = PopTheme.typography.timestamp,
                        color = colors.textMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)) {
                        parsedLines.forEach { line ->
                            val lineReminders = attachedReminders.filter { it.lineIndex == line.index }
                            val isHighlighted = highlightLineIndex == line.index
                            val shape = RoundedCornerShape(PopTheme.radii.sharp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isHighlighted) colors.surfaceElevated else colors.surface,
                                        shape
                                    )
                                    .border(
                                        PopTheme.radii.borderWidth,
                                        if (isHighlighted) colors.accent else colors.borderHairline,
                                        shape
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        persistAndThen(showToast = false) { savedId ->
                                            if (savedId > 0L) {
                                                val snippet = NoteLineParser.snippetForLine(line.text)
                                                onOpenReminderEditor(
                                                    ReminderDraftTarget(
                                                        noteId = savedId,
                                                        noteTitle = title.ifBlank { "Catatan tanpa judul" },
                                                        lineIndex = line.index,
                                                        lineSnippet = snippet,
                                                        initialTitle = snippet
                                                    )
                                                )
                                            }
                                        }
                                    }
                                    .padding(horizontal = PopTheme.spacing.sm, vertical = PopTheme.spacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PopBadge(
                                    text = line.displayNumber,
                                    textColor = if (isHighlighted) colors.onAccent else colors.badgeText,
                                    backgroundColor = if (isHighlighted) colors.accent else colors.badgeBackground
                                )
                                Spacer(modifier = Modifier.width(PopTheme.spacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = line.text,
                                        style = PopTheme.typography.bodyMedium,
                                        color = colors.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (lineReminders.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        val next = lineReminders.first()
                                        Text(
                                            text = "ALARM · ${PopDateFormatters.formatRelativeDateTime(next.triggerAtMillis)}",
                                            style = PopTheme.typography.timestamp,
                                            color = colors.statusSnoozed
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_pop_bell),
                                    contentDescription = "Tambahkan pengingat untuk baris ini",
                                    tint = if (lineReminders.isNotEmpty()) colors.textPrimary else colors.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Attached Reminders Section
            if (attachedReminders.isNotEmpty()) {
                Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
                PopDivider(label = "Pengingat Terhubung", count = attachedReminders.size)
                Column(verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)) {
                    attachedReminders.forEach { reminder ->
                        val status = ReminderStatus.fromName(reminder.status)
                        val isDone = status == ReminderStatus.DONE
                        val repeatRule = RepeatRule.fromName(reminder.repeatRule)
                        var cardBounds by remember { mutableStateOf<Rect?>(null) }

                        PopCard(
                            accented = !isDone,
                            onBoundsChanged = { cardBounds = it },
                            onClick = {
                                onOpenReminderEditor(
                                    ReminderDraftTarget(
                                        reminderId = reminder.id,
                                        noteId = currentNoteId,
                                        noteTitle = title.ifBlank { "Catatan tanpa judul" },
                                        lineIndex = reminder.lineIndex,
                                        lineSnippet = reminder.lineSnippet,
                                        initialTitle = reminder.title,
                                        initialTriggerAtMillis = reminder.triggerAtMillis,
                                        initialRepeatRule = repeatRule
                                    )
                                )
                            }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)
                                ) {
                                    PopBadge(
                                        text = if (reminder.lineIndex != null) {
                                            NoteLineParser.formatLineBadge(reminder.lineIndex)
                                        } else {
                                            "CATATAN"
                                        }
                                    )
                                    PopBadge(
                                        text = PopDateFormatters.formatRelativeDateTime(reminder.triggerAtMillis),
                                        textColor = if (isDone) colors.statusDone else colors.textPrimary
                                    )
                                    if (repeatRule != RepeatRule.NONE) {
                                        PopBadge(text = repeatRule.shortBadge)
                                    }
                                }
                                Text(
                                    text = reminder.title,
                                    style = PopTheme.typography.bodyMedium.copy(
                                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (isDone) colors.textMuted else colors.textPrimary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)) {
                                    if (!isDone) {
                                        PopButton(
                                            text = "Selesai",
                                            iconRes = R.drawable.ic_pop_check,
                                            variant = PopButtonVariant.Secondary,
                                            compact = true,
                                            onClick = {
                                                disintegrationController.triggerBurst(cardBounds)
                                                viewModel.completeReminder(reminder.id)
                                            }
                                        )
                                        PopButton(
                                            text = "+15m",
                                            iconRes = R.drawable.ic_pop_snooze,
                                            variant = PopButtonVariant.Ghost,
                                            compact = true,
                                            onClick = { viewModel.snoozeReminder(reminder.id, 15) }
                                        )
                                    } else {
                                        PopButton(
                                            text = "Aktifkan",
                                            variant = PopButtonVariant.Ghost,
                                            compact = true,
                                            onClick = { viewModel.reopenReminder(reminder.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(PopTheme.spacing.xxl))
        }
    }
}
