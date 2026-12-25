package com.pop.notes.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pop.notes.R
import com.pop.notes.data.local.ReminderEntity
import com.pop.notes.data.model.NoteLineParser
import com.pop.notes.data.model.ParsedNoteLine
import com.pop.notes.data.model.ParsedTimeSuggestion
import com.pop.notes.data.model.ReminderStatus
import com.pop.notes.data.model.RepeatRule
import com.pop.notes.ui.PopViewModel
import com.pop.notes.ui.components.AsciiDisintegrationController
import com.pop.notes.ui.components.AsciiScrambleRevealText
import com.pop.notes.ui.components.PopBadge
import com.pop.notes.ui.components.PopButton
import com.pop.notes.ui.components.PopButtonVariant
import com.pop.notes.ui.components.PopCard
import com.pop.notes.ui.components.PopDivider
import com.pop.notes.ui.components.PopIconButton
import com.pop.notes.ui.components.rememberAsciiCheckboxGlyph
import com.pop.notes.ui.theme.PopMotion
import com.pop.notes.ui.theme.PopTheme
import com.pop.notes.ui.util.PopDateFormatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class SharedNoteDraft(
    val title: String,
    val content: String,
    val token: Long = System.nanoTime()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    initialNoteId: Long,
    highlightLineIndex: Int?,
    initialSharedDraft: SharedNoteDraft? = null,
    onSharedDraftConsumed: () -> Unit = {},
    viewModel: PopViewModel,
    disintegrationController: AsciiDisintegrationController,
    onBack: () -> Unit,
    onOpenReminderEditor: (ReminderDraftTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val editorSessionKey = rememberSaveable(initialNoteId) {
        "note_editor_${initialNoteId}_${System.nanoTime()}"
    }
    var currentNoteId by rememberSaveable(initialNoteId) { mutableStateOf(initialNoteId) }
    val observedNoteFlow = remember(currentNoteId) { viewModel.observeNote(currentNoteId) }
    val observedNote by observedNoteFlow.collectAsStateWithLifecycle(initialValue = null)

    var title by rememberSaveable(initialNoteId) { mutableStateOf("") }
    var bodyField by rememberSaveable(initialNoteId, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    val content = bodyField.text
    var debouncedContent by remember(initialNoteId) { mutableStateOf(bodyField.text) }
    val bodyFocusRequester = remember { FocusRequester() }

    var isPinned by rememberSaveable(initialNoteId) { mutableStateOf(false) }
    var isArchived by rememberSaveable(initialNoteId) { mutableStateOf(false) }
    var lastSavedAt by rememberSaveable(initialNoteId) { mutableStateOf<Long?>(null) }
    var initializedFromDb by rememberSaveable(initialNoteId) { mutableStateOf(initialNoteId <= 0L) }
    var lastPersistedTitle by rememberSaveable(initialNoteId) { mutableStateOf("") }
    var lastPersistedContent by rememberSaveable(initialNoteId) { mutableStateOf("") }
    var lastPersistedPinned by rememberSaveable(initialNoteId) { mutableStateOf(false) }
    var showLinePicker by remember(highlightLineIndex) { mutableStateOf(highlightLineIndex != null) }
    var isZenMode by rememberSaveable(initialNoteId) { mutableStateOf(false) }

    var editorBounds by remember { mutableStateOf<Rect?>(null) }
    var isDeletingEditor by remember { mutableStateOf(false) }
    var isNavigatingBack by remember { mutableStateOf(false) }
    val editorAlpha by animateFloatAsState(
        targetValue = if (isDeletingEditor) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "editor_delete_alpha"
    )

    LaunchedEffect(observedNote?.note?.id, observedNote?.note?.updatedAt) {
        val loaded = observedNote?.note ?: return@LaunchedEffect
        if (!initializedFromDb) {
            title = loaded.title
            bodyField = TextFieldValue(
                text = loaded.content,
                selection = TextRange(loaded.content.length)
            )
            debouncedContent = loaded.content
            isPinned = loaded.isPinned
            isArchived = loaded.isArchived
            lastPersistedTitle = loaded.title
            lastPersistedContent = loaded.content
            lastPersistedPinned = loaded.isPinned
            initializedFromDb = true
        }
        lastSavedAt = loaded.updatedAt
    }

    LaunchedEffect(initialNoteId, initialSharedDraft?.token) {
        val shared = initialSharedDraft ?: return@LaunchedEffect
        if (initialNoteId <= 0L) {
            title = shared.title
            bodyField = TextFieldValue(
                text = shared.content,
                selection = TextRange(shared.content.length)
            )
            debouncedContent = shared.content
            onSharedDraftConsumed()
        }
    }

    val attachedReminders: List<ReminderEntity> = remember(observedNote?.reminders) {
        observedNote?.reminders
            ?.sortedWith(compareBy({ !ReminderStatus.fromName(it.status).isActive() }, { it.triggerAtMillis }))
            ?: emptyList()
    }

    LaunchedEffect(content) {
        if (content.isBlank()) {
            debouncedContent = ""
        } else {
            delay(250L)
            debouncedContent = content
        }
    }

    val parsedLines = remember(content) { NoteLineParser.parseNonEmptyLines(content) }
    val debouncedLines = remember(debouncedContent) { NoteLineParser.parseNonEmptyLines(debouncedContent) }
    val autoSmartSuggestions = remember(debouncedLines, attachedReminders) {
        debouncedLines
            .mapNotNull { line ->
                val suggestion = line.timeSuggestion ?: return@mapNotNull null
                if (line.isChecked) return@mapNotNull null
                if (attachedReminders.any { it.lineIndex == line.index }) return@mapNotNull null
                line to suggestion
            }
            .sortedBy { it.second.suggestedMillis }
            .take(3)
    }
    val checklistLines = remember(parsedLines) { parsedLines.filter { it.isChecklist } }
    val checkedChecklistCount = remember(checklistLines) { checklistLines.count { it.isChecked } }
    val hasLines = parsedLines.isNotEmpty()

    LaunchedEffect(hasLines) {
        if (!hasLines && showLinePicker) {
            showLinePicker = false
        }
    }

    val latestNoteId by rememberUpdatedState(currentNoteId)
    val latestTitle by rememberUpdatedState(title)
    val latestContent by rememberUpdatedState(content)
    val latestPinned by rememberUpdatedState(isPinned)
    val latestInitialized by rememberUpdatedState(initializedFromDb)
    val latestDeleting by rememberUpdatedState(isDeletingEditor)
    val latestPersistedTitle by rememberUpdatedState(lastPersistedTitle)
    val latestPersistedContent by rememberUpdatedState(lastPersistedContent)
    val latestPersistedPinned by rememberUpdatedState(lastPersistedPinned)

    fun persistAndThen(
        overrideContent: String = latestContent,
        showToast: Boolean,
        forceSave: Boolean = false,
        after: (Long) -> Unit
    ) {
        if (latestDeleting || !latestInitialized) {
            after(latestNoteId)
            return
        }
        val titleSnapshot = latestTitle
        val pinnedSnapshot = latestPinned
        val hasText = titleSnapshot.isNotBlank() || overrideContent.isNotBlank()
        if (!hasText && latestNoteId <= 0L) {
            after(0L)
            return
        }
        val isDirty = titleSnapshot != latestPersistedTitle ||
            overrideContent != latestPersistedContent ||
            pinnedSnapshot != latestPersistedPinned
        if (!forceSave && !isDirty && latestNoteId > 0L) {
            after(latestNoteId)
            return
        }
        viewModel.saveEditorNote(
            sessionKey = editorSessionKey,
            noteId = latestNoteId.takeIf { it > 0L },
            title = titleSnapshot,
            content = overrideContent,
            isPinned = pinnedSnapshot,
            showMessage = showToast,
            onComplete = { savedId ->
                if (savedId != null && savedId > 0L) {
                    currentNoteId = savedId
                    lastSavedAt = System.currentTimeMillis()
                    lastPersistedTitle = titleSnapshot
                    lastPersistedContent = overrideContent
                    lastPersistedPinned = pinnedSnapshot
                }
                after(savedId ?: latestNoteId)
            }
        )
    }

    // Lightweight debounced auto-save (~500ms) so long notes are continuously persisted in viewModelScope
    LaunchedEffect(title, content, isPinned, initializedFromDb) {
        if (!initializedFromDb || isDeletingEditor) return@LaunchedEffect
        val hasText = title.isNotBlank() || content.isNotBlank()
        if (!hasText && currentNoteId <= 0L) return@LaunchedEffect
        val isDirty = title != lastPersistedTitle ||
            content != lastPersistedContent ||
            isPinned != lastPersistedPinned
        if (!isDirty) return@LaunchedEffect
        delay(500L)
        persistAndThen(showToast = false) {}
    }

    // Flush unsaved draft to viewModelScope if user backgrounds the app or leaves composition
    DisposableEffect(lifecycleOwner, editorSessionKey) {
        fun flushDraftIfDirty() {
            if (!latestInitialized || latestDeleting) return
            val titleSnapshot = latestTitle
            val contentSnapshot = latestContent
            val pinnedSnapshot = latestPinned
            val hasText = titleSnapshot.isNotBlank() || contentSnapshot.isNotBlank()
            val isDirty = titleSnapshot != latestPersistedTitle ||
                contentSnapshot != latestPersistedContent ||
                pinnedSnapshot != latestPersistedPinned
            if (isDirty && (hasText || latestNoteId > 0L)) {
                viewModel.saveEditorNote(
                    sessionKey = editorSessionKey,
                    noteId = latestNoteId.takeIf { it > 0L },
                    title = titleSnapshot,
                    content = contentSnapshot,
                    isPinned = pinnedSnapshot,
                    showMessage = false,
                    onComplete = { savedId ->
                        if (savedId != null && savedId > 0L) {
                            currentNoteId = savedId
                            lastSavedAt = System.currentTimeMillis()
                            lastPersistedTitle = titleSnapshot
                            lastPersistedContent = contentSnapshot
                            lastPersistedPinned = pinnedSnapshot
                        }
                    }
                )
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                flushDraftIfDirty()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            flushDraftIfDirty()
        }
    }

    fun handleToggleChecklist(line: ParsedNoteLine) {
        val updatedContent = NoteLineParser.toggleChecklistLine(content, line.index)
        if (updatedContent == content) return
        val nowChecked = !line.isChecked

        bodyField = bodyField.copy(
            text = updatedContent,
            selection = TextRange(
                bodyField.selection.start.coerceAtMost(updatedContent.length),
                bodyField.selection.end.coerceAtMost(updatedContent.length)
            )
        )

        val activeLineReminders = if (nowChecked) {
            attachedReminders.filter {
                it.lineIndex == line.index && ReminderStatus.fromName(it.status).isActive()
            }
        } else {
            emptyList()
        }

        persistAndThen(
            overrideContent = updatedContent,
            showToast = false
        ) {
            if (activeLineReminders.isNotEmpty()) {
                viewModel.completeRemindersFromChecklist(activeLineReminders.map { it.id })
            }
        }
    }

    fun openLineReminderDialog(line: ParsedNoteLine, prefill: ParsedTimeSuggestion?) {
        persistAndThen(showToast = false) { savedId ->
            if (savedId > 0L) {
                val snippet = NoteLineParser.snippetForLine(line.text)
                onOpenReminderEditor(
                    ReminderDraftTarget(
                        noteId = savedId,
                        noteTitle = title.ifBlank { "Catatan tanpa judul" },
                        lineIndex = line.index,
                        lineSnippet = snippet,
                        initialTitle = prefill?.cleanedLabel ?: snippet,
                        initialTriggerAtMillis = prefill?.suggestedMillis,
                        smartSuggestionLabel = prefill?.displayLabel
                    )
                )
            }
        }
    }

    fun handleToggleChecklistAtCursor() {
        val result = NoteLineParser.toggleChecklistAtCursor(
            rawBody = bodyField.text,
            cursorIndex = bodyField.selection.start
        )
        bodyField = TextFieldValue(
            text = result.text,
            selection = TextRange(result.cursorIndex)
        )
        runCatching { bodyFocusRequester.requestFocus() }
    }

    fun handleBodyValueChange(incoming: TextFieldValue) {
        if (bodyField.selection.collapsed && incoming.selection.collapsed) {
            val smartEdit = NoteLineParser.applySmartChecklistTextChange(
                oldText = bodyField.text,
                oldCursor = bodyField.selection.start,
                newText = incoming.text,
                newCursor = incoming.selection.start
            )
            if (smartEdit != null) {
                bodyField = TextFieldValue(
                    text = smartEdit.text,
                    selection = TextRange(smartEdit.cursorIndex)
                )
                return
            }
        }
        bodyField = incoming
    }

    fun handleBack() {
        if (isDeletingEditor || isNavigatingBack) return
        if (isZenMode) {
            isZenMode = false
            return
        }
        isNavigatingBack = true
        persistAndThen(showToast = false, forceSave = true) {
            onBack()
        }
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
                text = if (isZenMode) "Mode Fokus" else statusText,
                style = PopTheme.typography.timestamp,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            PopIconButton(
                iconRes = if (isZenMode) R.drawable.ic_pop_close else R.drawable.ic_pop_focus,
                contentDescription = if (isZenMode) "Keluar Mode Fokus" else "Mode Fokus",
                tint = if (isZenMode) colors.textPrimary else colors.textMuted,
                bordered = isZenMode,
                onClick = {
                    val enteringZen = !isZenMode
                    isZenMode = enteringZen
                    if (enteringZen) {
                        showLinePicker = false
                    }
                }
            )
            AnimatedVisibility(
                visible = !isZenMode,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140))
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                        onClick = { persistAndThen(showToast = true, forceSave = true) {} }
                    )
                }
            }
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

            // Action Strip: Pengingat, Checklist shortcut, Pilih Baris (hidden in Zen Read mode)
            AnimatedVisibility(
                visible = !isZenMode,
                enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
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
                                                parsedLines.firstOrNull()?.cleanText
                                                    ?.ifEmpty { parsedLines.firstOrNull()?.text.orEmpty() }
                                                    .orEmpty()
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
                        text = "Checklist",
                        iconRes = R.drawable.ic_pop_check,
                        variant = PopButtonVariant.Ghost,
                        compact = true,
                        onClick = ::handleToggleChecklistAtCursor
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
                    if (parsedLines.isNotEmpty()) {
                        val summaryLabel = if (checklistLines.isNotEmpty()) {
                            "$checkedChecklistCount/${checklistLines.size} selesai"
                        } else {
                            "${parsedLines.size} baris"
                        }
                        Text(
                            text = summaryLabel,
                            style = PopTheme.typography.timestamp,
                            color = colors.textMuted,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }

            // Auto-Surface Smart Time Chip Strip (hidden in Zen Read mode)
            AnimatedVisibility(
                visible = !isZenMode && !showLinePicker && autoSmartSuggestions.isNotEmpty(),
                enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = tween(220, easing = FastOutSlowInEasing)),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    autoSmartSuggestions.forEach { (line, detected) ->
                        val chipText = formatAutoSuggestionChipLabel(
                            suggestion = detected,
                            totalCount = autoSmartSuggestions.size
                        )
                        SmartTimeSuggestionChip(
                            labelText = chipText,
                            onClick = { openLineReminderDialog(line, detected) }
                        )
                    }
                }
            }

            PopDivider()

            // Multiline Body Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp)
            ) {
                if (content.isEmpty()) {
                    Text(
                        text = "Tulis catatan Anda di sini…",
                        style = PopTheme.typography.noteBody,
                        color = colors.textMuted
                    )
                }
                BasicTextField(
                    value = bodyField,
                    onValueChange = ::handleBodyValueChange,
                    textStyle = PopTheme.typography.noteBody.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 200.dp)
                        .focusRequester(bodyFocusRequester)
                )
            }

            // Interactive Checklist Preview (shown automatically when note has [ ] / [x] lines and Pilih Baris is closed)
            AnimatedVisibility(
                visible = !showLinePicker && checklistLines.isNotEmpty(),
                enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PopDivider(
                        label = "Checklist · $checkedChecklistCount/${checklistLines.size}"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        checklistLines.forEach { line ->
                            val lineReminders = attachedReminders.filter { it.lineIndex == line.index }
                            InteractiveNoteLineRow(
                                line = line,
                                lineReminders = lineReminders,
                                isHighlighted = highlightLineIndex == line.index,
                                onToggleChecklist = { handleToggleChecklist(line) },
                                onOpenReminder = { prefill -> openLineReminderDialog(line, prefill) }
                            )
                        }
                    }
                }
            }

            // Animated Line-Level Reminder Picker ("Pilih Baris" — hidden in Zen Read mode)
            AnimatedVisibility(
                visible = !isZenMode && showLinePicker,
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
                                InteractiveNoteLineRow(
                                    line = line,
                                    lineReminders = lineReminders,
                                    isHighlighted = highlightLineIndex == line.index,
                                    onToggleChecklist = { handleToggleChecklist(line) },
                                    onOpenReminder = { prefill -> openLineReminderDialog(line, prefill) }
                                )
                            }
                        }
                    }
                }
            }

            // Animated Attached Reminders Section (hidden in Zen Read mode)
            AnimatedVisibility(
                visible = !isZenMode && attachedReminders.isNotEmpty(),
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

@Composable
private fun InteractiveNoteLineRow(
    line: ParsedNoteLine,
    lineReminders: List<ReminderEntity>,
    isHighlighted: Boolean,
    onToggleChecklist: () -> Unit,
    onOpenReminder: (ParsedTimeSuggestion?) -> Unit
) {
    val colors = PopTheme.colors
    val activeReminders = remember(lineReminders) {
        lineReminders.filter { ReminderStatus.fromName(it.status).isActive() }
    }
    val hasActiveAlarm = activeReminders.isNotEmpty()
    val hasAnyAlarm = lineReminders.isNotEmpty()
    val suggestion = if (!hasAnyAlarm && !line.isChecked) line.timeSuggestion else null
    val shape = RoundedCornerShape(PopTheme.radii.sharp)

    val textColor by animateColorAsState(
        targetValue = if (line.isChecklist && line.isChecked) colors.textMuted else colors.textPrimary,
        animationSpec = tween(durationMillis = PopMotion.standardMs),
        label = "checklist_line_text"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isHighlighted || hasActiveAlarm) colors.surfaceElevated else colors.surface,
                shape
            )
            .border(
                PopTheme.radii.borderWidth,
                when {
                    isHighlighted -> colors.accent
                    hasActiveAlarm -> colors.borderStrong
                    else -> colors.borderHairline
                },
                shape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onOpenReminder(suggestion) }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (line.isChecklist) {
                AsciiCheckboxToggle(
                    checked = line.isChecked,
                    onToggle = onToggleChecklist
                )
                Spacer(modifier = Modifier.width(10.dp))
            } else {
                Text(
                    text = if (hasActiveAlarm || isHighlighted) "◈" else "·",
                    style = PopTheme.typography.codeLine,
                    color = if (hasActiveAlarm || isHighlighted) colors.textPrimary else colors.textMuted
                )
                Spacer(modifier = Modifier.width(10.dp))
            }

            val displayText = if (line.isChecklist) {
                line.cleanText.ifEmpty { "Item checklist…" }
            } else {
                line.text
            }
            val isEmptyPlaceholder = line.isChecklist && line.cleanText.isEmpty()

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayText,
                    style = PopTheme.typography.bodyMedium.copy(
                        textDecoration = if (line.isChecklist && line.isChecked && !isEmptyPlaceholder) {
                            TextDecoration.LineThrough
                        } else {
                            TextDecoration.None
                        }
                    ),
                    color = if (isEmptyPlaceholder) colors.textMuted else textColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasAnyAlarm) {
                    Spacer(modifier = Modifier.height(2.dp))
                    val targetReminder = activeReminders.firstOrNull() ?: lineReminders.first()
                    val isReminderDone = !ReminderStatus.fromName(targetReminder.status).isActive()
                    Text(
                        text = if (isReminderDone) {
                            "Selesai · ${PopDateFormatters.formatRelativeDateTime(targetReminder.triggerAtMillis)}"
                        } else {
                            PopDateFormatters.formatRelativeDateTime(targetReminder.triggerAtMillis)
                        },
                        style = PopTheme.typography.timestamp,
                        color = if (isReminderDone) colors.statusDone else colors.statusSnoozed
                    )
                }
            }

            Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
            Icon(
                painter = painterResource(id = R.drawable.ic_pop_bell),
                contentDescription = "Tambahkan pengingat untuk baris ini",
                tint = if (hasActiveAlarm) colors.textPrimary else colors.textMuted,
                modifier = Modifier.size(16.dp)
            )
        }

        // Smart Time suggestion chip when a time expression is detected, unchecked, and no alarm exists yet
        AnimatedVisibility(
            visible = suggestion != null,
            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
        ) {
            suggestion?.let { detected ->
                SmartTimeSuggestionChip(
                    labelText = "Pasang ${detected.displayLabel}",
                    onClick = { onOpenReminder(detected) },
                    modifier = Modifier.padding(
                        start = if (line.isChecklist) 36.dp else 20.dp,
                        top = 8.dp
                    )
                )
            }
        }
    }
}

@Composable
private fun AsciiCheckboxToggle(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 640f),
        label = "ascii_chk_scale"
    )
    val fg by animateColorAsState(
        targetValue = if (checked) colors.statusDone else colors.textSecondary,
        animationSpec = tween(durationMillis = PopMotion.standardMs),
        label = "ascii_chk_fg"
    )
    val bg by animateColorAsState(
        targetValue = if (checked) colors.badgeBackground else colors.surfaceElevated,
        animationSpec = tween(durationMillis = PopMotion.standardMs),
        label = "ascii_chk_bg"
    )
    val border by animateColorAsState(
        targetValue = if (checked) colors.statusDone.copy(alpha = 0.55f) else colors.borderStrong,
        animationSpec = tween(durationMillis = PopMotion.standardMs),
        label = "ascii_chk_border"
    )
    val shape = RoundedCornerShape(PopTheme.radii.sharp)

    val glyph = rememberAsciiCheckboxGlyph(checked)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(bg, shape)
            .border(PopTheme.radii.borderWidth, border, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onToggle
            )
            .padding(horizontal = 5.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = glyph,
            style = PopTheme.typography.codeLine,
            color = fg
        )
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
                        initialRepeatRule = repeatRule,
                        initialNagEvery5Min = reminder.nagEvery5Min,
                        initialIsPriority = reminder.isPriority,
                        initialPrioritySpamLeadMinutes = reminder.prioritySpamLeadMinutes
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

private fun formatAutoSuggestionChipLabel(
    suggestion: ParsedTimeSuggestion,
    totalCount: Int
): String {
    val clean = suggestion.cleanedLabel.trim()
    val hasDistinctLabel = clean.isNotEmpty() && !clean.equals(suggestion.rawMatch.trim(), ignoreCase = true)
    if (totalCount == 1 && !hasDistinctLabel) {
        return "Pasang ${suggestion.displayLabel}"
    }
    val shortLabel = if (clean.length <= 18) clean else clean.take(17).trimEnd() + "…"
    val compactWhen = compactSmartWhen(suggestion.displayLabel)
    return if (hasDistinctLabel) {
        "$shortLabel · $compactWhen"
    } else {
        "Pasang ${suggestion.displayLabel}"
    }
}

private fun compactSmartWhen(displayLabel: String): String {
    val trimmed = displayLabel.trim()
    if (trimmed.startsWith("+")) {
        return trimmed.substringBefore(" (")
    }
    if (trimmed.startsWith("Hari ini · ")) {
        return trimmed.removePrefix("Hari ini · ")
    }
    if (trimmed.startsWith("Besok · ")) {
        return "Besok ${trimmed.removePrefix("Besok · ")}"
    }
    // e.g. "Rabu, 23 Des · 09:00" -> "Rab 09:00"
    val commaIdx = trimmed.indexOf(',')
    val dotIdx = trimmed.lastIndexOf("·")
    if (commaIdx > 0 && dotIdx > commaIdx) {
        val dayShort = trimmed.substring(0, commaIdx).take(3)
        val clock = trimmed.substring(dotIdx + 1).trim()
        return "$dayShort $clock"
    }
    return trimmed
}

@Composable
private fun SmartTimeSuggestionChip(
    labelText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 620f),
        label = "smart_chip_scale"
    )
    val bg by animateColorAsState(
        targetValue = if (pressed) colors.surfacePressed else colors.surfaceElevated,
        animationSpec = tween(durationMillis = PopMotion.microMs),
        label = "smart_chip_bg"
    )
    val shape = RoundedCornerShape(PopTheme.radii.sharp)

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .animateContentSize(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
            .background(bg, shape)
            .border(PopTheme.radii.borderWidth, colors.borderStrong, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "◈",
            style = PopTheme.typography.badge,
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.width(5.dp))
        AsciiScrambleRevealText(
            targetText = labelText,
            style = PopTheme.typography.badge,
            color = colors.textSecondary,
            scrambleColor = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
