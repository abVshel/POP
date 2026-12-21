package com.pop.notes.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()
    var currentNoteId by remember(initialNoteId) { mutableStateOf(initialNoteId) }
    val observedNoteFlow = remember(currentNoteId) { viewModel.observeNote(currentNoteId) }
    val observedNote by observedNoteFlow.collectAsStateWithLifecycle(initialValue = null)

    var title by remember(initialNoteId) { mutableStateOf("") }
    var content by remember(initialNoteId) { mutableStateOf("") }
    var isPinned by remember(initialNoteId) { mutableStateOf(false) }
    var isArchived by remember(initialNoteId) { mutableStateOf(false) }
    var lastSavedAt by remember(initialNoteId) { mutableStateOf<Long?>(null) }
    var initializedFromDb by remember(initialNoteId) { mutableStateOf(initialNoteId <= 0L) }
    var showLinePicker by remember(highlightLineIndex) { mutableStateOf(highlightLineIndex != null) }

    var editorBounds by remember { mutableStateOf<Rect?>(null) }
    var isDeletingEditor by remember { mutableStateOf(false) }
    val editorAlpha by animateFloatAsState(
        targetValue = if (isDeletingEditor) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "editor_delete_alpha"
    )

    LaunchedEffect(observedNote?.note?.id, observedNote?.note?.updatedAt) {
        val loaded = observedNote?.note ?: return@LaunchedEffect
        if (!initializedFromDb) {
            title = loaded.title
            content = loaded.content
            isPinned = loaded.isPinned
            isArchived = loaded.isArchived
            initializedFromDb = true
        }
        lastSavedAt = loaded.updatedAt
    }

    val attachedReminders: List<ReminderEntity> = remember(observedNote?.reminders) {
        observedNote?.reminders
            ?.sortedWith(compareBy({ !ReminderStatus.fromName(it.status).isActive() }, { it.triggerAtMillis }))
            ?: emptyList()
    }

    val parsedLines = remember(content) { NoteLineParser.parseNonEmptyLines(content) }
    val hasLines = parsedLines.isNotEmpty()

    LaunchedEffect(hasLines) {
        if (!hasLines && showLinePicker) {
            showLinePicker = false
        }
    }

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
                lastSavedAt = System.currentTimeMillis()
                after(savedId)
            }
        )
    }

    fun handleBack() {
        if (isDeletingEditor) return
        persistAndThen(showToast = false) { onBack() }
    }

    BackHandler(onBack = ::handleBack)

    val statusText = remember(currentNoteId, lastSavedAt) {
        when {
            currentNoteId <= 0L -> "Catatan Baru"
            lastSavedAt != null -> PopDateFormatters.formatSavedStatus(lastSavedAt!!)
            else -> "Tersimpan"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    editorBounds = coords.boundsInRoot()
                }
            }
            .graphicsLayer { alpha = editorAlpha }
    ) {
        // Clean Editor Top Bar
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
                text = statusText,
                style = PopTheme.typography.timestamp,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
                        if (!isDeletingEditor) {
                            isDeletingEditor = true
                            disintegrationController.triggerBurst(editorBounds, count = 60)
                            scope.launch {
                                delay(220L)
                                viewModel.deleteNote(currentNoteId) { onBack() }
                            }
                        }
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
                        text = "Judul catatan…",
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

            // Simplified Single-Row Action Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PopButton(
                    text = "Pengingat",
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
                    text = if (showLinePicker) "Selesai Pilih" else "Pilih Baris",
                    iconRes = R.drawable.ic_pop_line_link,
                    variant = if (showLinePicker) PopButtonVariant.Primary else PopButtonVariant.Ghost,
                    compact = true,
                    onClick = {
                        if (!hasLines && !showLinePicker) {
                            viewModel.postFeedback("Tulis isi catatan dulu untuk memilih baris")
                        } else {
                            showLinePicker = !showLinePicker
                        }
                    },
                    modifier = Modifier.graphicsLayer {
                        alpha = if (hasLines || showLinePicker) 1f else 0.45f
                    }
                )
                Spacer(modifier = Modifier.weight(1f))
                if (parsedLines.isNotEmpty()) {
                    Text(
                        text = "${parsedLines.size} baris",
                        style = PopTheme.typography.timestamp,
                        color = colors.textMuted
                    )
                }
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
                        text = "Tulis catatan Anda di sini…",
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

            // Animated Line-Level Reminder Picker ("Pilih Baris")
            AnimatedVisibility(
                visible = showLinePicker,
                enter = expandVertically(tween(240)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(160))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PopDivider(label = "Ketuk baris untuk atur pengingat", count = parsedLines.size)
                    if (parsedLines.isEmpty()) {
                        Text(
                            text = "Tulis minimal satu baris pada isi catatan terlebih dahulu.",
                            style = PopTheme.typography.caption,
                            color = colors.textMuted
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            parsedLines.forEach { line ->
                                val lineReminders = attachedReminders.filter { it.lineIndex == line.index }
                                val hasAlarm = lineReminders.isNotEmpty()
                                val isHighlighted = highlightLineIndex == line.index
                                val shape = RoundedCornerShape(PopTheme.radii.sharp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (isHighlighted || hasAlarm) colors.surfaceElevated else colors.surface,
                                            shape
                                        )
                                        .border(
                                            PopTheme.radii.borderWidth,
                                            when {
                                                isHighlighted -> colors.accent
                                                hasAlarm -> colors.borderStrong
                                                else -> colors.borderHairline
                                            },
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
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (hasAlarm || isHighlighted) "◈" else "·",
                                        style = PopTheme.typography.codeLine,
                                        color = if (hasAlarm || isHighlighted) colors.textPrimary else colors.textMuted
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = line.text,
                                            style = PopTheme.typography.bodyMedium,
                                            color = colors.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (hasAlarm) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            val next = lineReminders.first()
                                            Text(
                                                text = PopDateFormatters.formatRelativeDateTime(next.triggerAtMillis),
                                                style = PopTheme.typography.timestamp,
                                                color = colors.statusSnoozed
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_pop_bell),
                                        contentDescription = "Tambahkan pengingat untuk baris ini",
                                        tint = if (hasAlarm) colors.textPrimary else colors.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Animated Attached Reminders Section
            AnimatedVisibility(
                visible = attachedReminders.isNotEmpty(),
                enter = expandVertically(tween(240)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(160))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(modifier = Modifier.height(PopTheme.spacing.xs))
                    PopDivider(label = "Pengingat Terhubung", count = attachedReminders.size)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        attachedReminders.forEach { reminder ->
                            EditorAttachedReminderCard(
                                reminder = reminder,
                                noteId = currentNoteId,
                                noteTitle = title.ifBlank { "Catatan tanpa judul" },
                                disintegrationController = disintegrationController,
                                onEdit = onOpenReminderEditor,
                                onComplete = { viewModel.completeReminder(reminder.id) },
                                onSnooze = { viewModel.snoozeReminder(reminder.id, 15) },
                                onReopen = { viewModel.reopenReminder(reminder.id) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(PopTheme.spacing.xxl))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorAttachedReminderCard(
    reminder: ReminderEntity,
    noteId: Long,
    noteTitle: String,
    disintegrationController: AsciiDisintegrationController,
    onEdit: (ReminderDraftTarget) -> Unit,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onReopen: () -> Unit
) {
    val colors = PopTheme.colors
    val scope = rememberCoroutineScope()
    val status = ReminderStatus.fromName(reminder.status)
    val isDone = status == ReminderStatus.DONE
    val repeatRule = RepeatRule.fromName(reminder.repeatRule)
    var cardBounds by remember { mutableStateOf<Rect?>(null) }
    var isDisintegrating by remember { mutableStateOf(false) }

    val cardAlpha by animateFloatAsState(
        targetValue = if (isDisintegrating) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "attached_melt_alpha"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (isDisintegrating) 0.96f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "attached_melt_scale"
    )

    PopCard(
        accented = !isDone,
        onBoundsChanged = { cardBounds = it },
        modifier = Modifier.graphicsLayer {
            alpha = cardAlpha
            scaleX = cardScale
            scaleY = cardScale
        },
        onClick = {
            if (!isDisintegrating) {
                onEdit(
                    ReminderDraftTarget(
                        reminderId = reminder.id,
                        noteId = noteId,
                        noteTitle = noteTitle,
                        lineIndex = reminder.lineIndex,
                        lineSnippet = reminder.lineSnippet,
                        initialTitle = reminder.title,
                        initialTriggerAtMillis = reminder.triggerAtMillis,
                        initialRepeatRule = repeatRule
                    )
                )
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PopBadge(
                    text = PopDateFormatters.formatRelativeDateTime(reminder.triggerAtMillis),
                    iconRes = R.drawable.ic_pop_bell,
                    textColor = if (isDone) colors.statusDone else colors.textPrimary
                )
                PopBadge(
                    text = if (reminder.lineIndex != null) "Baris catatan" else "Catatan ini"
                )
                if (repeatRule != RepeatRule.NONE) {
                    PopBadge(
                        text = repeatRule.shortBadge,
                        iconRes = R.drawable.ic_pop_repeat
                    )
                }
            }
            Text(
                text = reminder.title,
                style = PopTheme.typography.bodyMedium.copy(
                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = if (isDone) colors.textMuted else colors.textPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isDone) {
                    PopButton(
                        text = "Selesai",
                        iconRes = R.drawable.ic_pop_check,
                        variant = PopButtonVariant.Secondary,
                        compact = true,
                        onClick = {
                            if (!isDisintegrating) {
                                isDisintegrating = true
                                disintegrationController.triggerBurst(cardBounds)
                                scope.launch {
                                    delay(220L)
                                    onComplete()
                                }
                            }
                        }
                    )
                    PopButton(
                        text = "+15m",
                        iconRes = R.drawable.ic_pop_snooze,
                        variant = PopButtonVariant.Ghost,
                        compact = true,
                        onClick = { if (!isDisintegrating) onSnooze() }
                    )
                } else {
                    PopButton(
                        text = "Aktifkan kembali",
                        variant = PopButtonVariant.Ghost,
                        compact = true,
                        onClick = onReopen
                    )
                }
            }
        }
    }
}
