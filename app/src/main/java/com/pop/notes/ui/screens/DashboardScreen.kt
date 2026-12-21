package com.pop.notes.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pop.notes.R
import com.pop.notes.data.local.NoteWithReminders
import com.pop.notes.data.local.ReminderWithNote
import com.pop.notes.data.model.ReminderStatus
import com.pop.notes.data.model.RepeatRule
import com.pop.notes.ui.DashboardTab
import com.pop.notes.ui.PopUiState
import com.pop.notes.ui.components.AsciiDisintegrationController
import com.pop.notes.ui.components.PopAsciiLogo
import com.pop.notes.ui.components.PopBadge
import com.pop.notes.ui.components.PopButton
import com.pop.notes.ui.components.PopButtonVariant
import com.pop.notes.ui.components.PopCard
import com.pop.notes.ui.components.PopDenseAsciiArt
import com.pop.notes.ui.components.PopDivider
import com.pop.notes.ui.components.PopEmptyState
import com.pop.notes.ui.components.PopErrorState
import com.pop.notes.ui.components.PopIconButton
import com.pop.notes.ui.components.PopLoadingState
import com.pop.notes.ui.components.PopSegmentedControl
import com.pop.notes.ui.components.PopSlidingToggle
import com.pop.notes.ui.components.PopTextField
import com.pop.notes.ui.theme.PopTheme
import com.pop.notes.ui.util.PopDateFormatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    state: PopUiState,
    notificationsGranted: Boolean,
    exactAlarmsAllowed: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    disintegrationController: AsciiDisintegrationController,
    onSelectTab: (DashboardTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleArchivedView: (Boolean) -> Unit,
    onToggleTheme: () -> Unit,
    onRetry: () -> Unit,
    onOpenNote: (noteId: Long, highlightLineIndex: Int?) -> Unit,
    onCreateNote: () -> Unit,
    onTogglePin: (noteId: Long, currentlyPinned: Boolean) -> Unit,
    onSetArchived: (noteId: Long, archived: Boolean) -> Unit,
    onDeleteNote: (noteId: Long) -> Unit,
    onOpenReminderEditor: (ReminderDraftTarget) -> Unit,
    onCompleteReminder: (reminderId: Long) -> Unit,
    onReopenReminder: (reminderId: Long) -> Unit,
    onSnoozeReminder: (reminderId: Long, minutes: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PopTheme.colors
    var showSearch by remember { mutableStateOf(false) }
    var showCompletedSection by remember { mutableStateOf(false) }
    var dismissPermissionCard by remember { mutableStateOf(false) }

    val hasNoReminders = state.overdueReminders.isEmpty() &&
        state.todayReminders.isEmpty() &&
        state.upcomingReminders.isEmpty() &&
        state.completedReminders.isEmpty()

    val hasNoVisibleNotes = state.pinnedNotes.isEmpty() && state.unpinnedNotes.isEmpty()
    val isInArchiveView = state.selectedTab == DashboardTab.NOTES && state.showArchivedNotes

    // Hide the floating primary button in Archive view or whenever an empty state shows its own CTA.
    val hasInlineEmptyCta = (state.selectedTab == DashboardTab.REMINDERS && hasNoReminders) ||
        (state.selectedTab == DashboardTab.NOTES && hasNoVisibleNotes && state.searchQuery.isBlank() && !state.showArchivedNotes)

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Clean Editorial Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PopTheme.spacing.lg, vertical = PopTheme.spacing.md)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        PopAsciiLogo(height = 24.dp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = PopDateFormatters.formatMastheadDate(),
                            style = PopTheme.typography.greeting,
                            color = colors.textMuted
                        )
                    }
                    AnimatedVisibility(
                        visible = state.selectedTab == DashboardTab.NOTES,
                        enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.85f),
                        exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.85f)
                    ) {
                        Row {
                            PopIconButton(
                                iconRes = R.drawable.ic_pop_search,
                                contentDescription = "Cari catatan",
                                tint = if (showSearch || state.searchQuery.isNotEmpty()) colors.textPrimary else colors.textMuted,
                                onClick = {
                                    showSearch = !showSearch
                                    if (!showSearch && state.searchQuery.isNotEmpty()) {
                                        onSearchQueryChange("")
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
                        }
                    }
                    PopIconButton(
                        iconRes = R.drawable.ic_pop_theme,
                        contentDescription = "Ganti tema terang/gelap",
                        onClick = onToggleTheme
                    )
                }

                Spacer(modifier = Modifier.height(PopTheme.spacing.md))

                // Sliding primary tabs: Pengingat / Catatan
                PopSegmentedControl(
                    leftLabel = "Pengingat",
                    leftCount = state.activeReminderCount,
                    rightLabel = "Catatan",
                    rightCount = state.visibleNoteCount,
                    selectedIndex = if (state.selectedTab == DashboardTab.REMINDERS) 0 else 1,
                    onSelect = { idx ->
                        onSelectTab(if (idx == 0) DashboardTab.REMINDERS else DashboardTab.NOTES)
                    }
                )

                // Notes tab animated search & Aktif/Arsip sliding toggle
                AnimatedVisibility(
                    visible = state.selectedTab == DashboardTab.NOTES && showSearch,
                    enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(PopTheme.spacing.sm))
                        PopTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = "Cari judul atau isi catatan…",
                            leadingIcon = R.drawable.ic_pop_search
                        )
                    }
                }

                AnimatedVisibility(
                    visible = state.selectedTab == DashboardTab.NOTES,
                    enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        PopSlidingToggle(
                            leftLabel = "Aktif",
                            rightLabel = "Arsip",
                            selectedIndex = if (state.showArchivedNotes) 1 else 0,
                            onSelect = { idx -> onToggleArchivedView(idx == 1) }
                        )
                    }
                }
            }

            // Content Area
            when {
                state.isLoading -> {
                    PopLoadingState()
                }
                state.errorMessage != null -> {
                    PopErrorState(
                        message = state.errorMessage,
                        onRetry = onRetry
                    )
                }
                state.selectedTab == DashboardTab.REMINDERS -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = PopTheme.spacing.lg,
                            end = PopTheme.spacing.lg,
                            top = PopTheme.spacing.xs,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Notification & Exact Alarm Permission Banner
                        if (!dismissPermissionCard && (!notificationsGranted || !exactAlarmsAllowed)) {
                            item(key = "permission_banner") {
                                PermissionNoticeCard(
                                    notificationsGranted = notificationsGranted,
                                    exactAlarmsAllowed = exactAlarmsAllowed,
                                    onRequestNotificationPermission = onRequestNotificationPermission,
                                    onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                                    onDismiss = { dismissPermissionCard = true }
                                )
                            }
                        }

                        if (hasNoReminders) {
                            item(key = "empty_reminders") {
                                PopEmptyState(
                                    asciiLines = PopDenseAsciiArt.EMPTY_REMINDERS,
                                    title = "Belum ada pengingat",
                                    subtitle = "Tulis pengingat singkat agar tidak terlewat. Alarm tetap berbunyi tepat waktu.",
                                    actionLabel = "Buat Pengingat",
                                    onAction = { onOpenReminderEditor(ReminderDraftTarget()) }
                                )
                            }
                        } else {
                            if (state.overdueReminders.isNotEmpty()) {
                                item(key = "hdr_overdue") {
                                    PopDivider(
                                        label = "Terlewat",
                                        count = state.overdueReminders.size,
                                        modifier = Modifier.padding(top = PopTheme.spacing.xs)
                                    )
                                }
                                items(state.overdueReminders, key = { "r_ov_${it.reminder.id}" }) { item ->
                                    ReminderRowCard(
                                        item = item,
                                        isOverdue = true,
                                        disintegrationController = disintegrationController,
                                        onOpenNote = { onOpenNote(item.note.id, item.reminder.lineIndex) },
                                        onEdit = {
                                            onOpenReminderEditor(
                                                ReminderDraftTarget(
                                                    reminderId = item.reminder.id,
                                                    noteId = item.note.id,
                                                    noteTitle = item.note.title,
                                                    lineIndex = item.reminder.lineIndex,
                                                    lineSnippet = item.reminder.lineSnippet,
                                                    initialTitle = item.reminder.title,
                                                    initialTriggerAtMillis = item.reminder.triggerAtMillis,
                                                    initialRepeatRule = RepeatRule.fromName(item.reminder.repeatRule)
                                                )
                                            )
                                        },
                                        onComplete = { onCompleteReminder(item.reminder.id) },
                                        onReopen = { onReopenReminder(item.reminder.id) },
                                        onSnooze = { min -> onSnoozeReminder(item.reminder.id, min) }
                                    )
                                }
                            }

                            if (state.todayReminders.isNotEmpty()) {
                                item(key = "hdr_today") {
                                    PopDivider(
                                        label = "Hari ini",
                                        count = state.todayReminders.size,
                                        modifier = Modifier.padding(top = PopTheme.spacing.xs)
                                    )
                                }
                                items(state.todayReminders, key = { "r_td_${it.reminder.id}" }) { item ->
                                    ReminderRowCard(
                                        item = item,
                                        isOverdue = false,
                                        disintegrationController = disintegrationController,
                                        onOpenNote = { onOpenNote(item.note.id, item.reminder.lineIndex) },
                                        onEdit = {
                                            onOpenReminderEditor(
                                                ReminderDraftTarget(
                                                    reminderId = item.reminder.id,
                                                    noteId = item.note.id,
                                                    noteTitle = item.note.title,
                                                    lineIndex = item.reminder.lineIndex,
                                                    lineSnippet = item.reminder.lineSnippet,
                                                    initialTitle = item.reminder.title,
                                                    initialTriggerAtMillis = item.reminder.triggerAtMillis,
                                                    initialRepeatRule = RepeatRule.fromName(item.reminder.repeatRule)
                                                )
                                            )
                                        },
                                        onComplete = { onCompleteReminder(item.reminder.id) },
                                        onReopen = { onReopenReminder(item.reminder.id) },
                                        onSnooze = { min -> onSnoozeReminder(item.reminder.id, min) }
                                    )
                                }
                            }

                            if (state.upcomingReminders.isNotEmpty()) {
                                item(key = "hdr_upcoming") {
                                    PopDivider(
                                        label = "Mendatang",
                                        count = state.upcomingReminders.size,
                                        modifier = Modifier.padding(top = PopTheme.spacing.xs)
                                    )
                                }
                                items(state.upcomingReminders, key = { "r_up_${it.reminder.id}" }) { item ->
                                    ReminderRowCard(
                                        item = item,
                                        isOverdue = false,
                                        disintegrationController = disintegrationController,
                                        onOpenNote = { onOpenNote(item.note.id, item.reminder.lineIndex) },
                                        onEdit = {
                                            onOpenReminderEditor(
                                                ReminderDraftTarget(
                                                    reminderId = item.reminder.id,
                                                    noteId = item.note.id,
                                                    noteTitle = item.note.title,
                                                    lineIndex = item.reminder.lineIndex,
                                                    lineSnippet = item.reminder.lineSnippet,
                                                    initialTitle = item.reminder.title,
                                                    initialTriggerAtMillis = item.reminder.triggerAtMillis,
                                                    initialRepeatRule = RepeatRule.fromName(item.reminder.repeatRule)
                                                )
                                            )
                                        },
                                        onComplete = { onCompleteReminder(item.reminder.id) },
                                        onReopen = { onReopenReminder(item.reminder.id) },
                                        onSnooze = { min -> onSnoozeReminder(item.reminder.id, min) }
                                    )
                                }
                            }

                            if (state.completedReminders.isNotEmpty()) {
                                item(key = "hdr_completed") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = PopTheme.spacing.sm)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) { showCompletedSection = !showCompletedSection },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PopDivider(
                                            label = if (showCompletedSection) "Selesai · Sembunyikan" else "Selesai · Tampilkan",
                                            count = state.completedReminders.size
                                        )
                                    }
                                }
                                if (showCompletedSection) {
                                    items(state.completedReminders, key = { "r_dn_${it.reminder.id}" }) { item ->
                                        ReminderRowCard(
                                            item = item,
                                            isOverdue = false,
                                            disintegrationController = disintegrationController,
                                            onOpenNote = { onOpenNote(item.note.id, item.reminder.lineIndex) },
                                            onEdit = {
                                                onOpenReminderEditor(
                                                    ReminderDraftTarget(
                                                        reminderId = item.reminder.id,
                                                        noteId = item.note.id,
                                                        noteTitle = item.note.title,
                                                        lineIndex = item.reminder.lineIndex,
                                                        lineSnippet = item.reminder.lineSnippet,
                                                        initialTitle = item.reminder.title,
                                                        initialTriggerAtMillis = item.reminder.triggerAtMillis,
                                                        initialRepeatRule = RepeatRule.fromName(item.reminder.repeatRule)
                                                    )
                                                )
                                            },
                                            onComplete = { onCompleteReminder(item.reminder.id) },
                                            onReopen = { onReopenReminder(item.reminder.id) },
                                            onSnooze = { min -> onSnoozeReminder(item.reminder.id, min) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    // NOTES TAB
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = PopTheme.spacing.lg,
                            end = PopTheme.spacing.lg,
                            top = PopTheme.spacing.xs,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (hasNoVisibleNotes) {
                            item(key = "empty_notes") {
                                if (state.searchQuery.isNotBlank()) {
                                    PopEmptyState(
                                        asciiLines = PopDenseAsciiArt.EMPTY_SEARCH,
                                        title = "Belum ditemukan",
                                        subtitle = "Tidak ada catatan yang cocok dengan “${state.searchQuery}”."
                                    )
                                } else if (state.showArchivedNotes) {
                                    PopEmptyState(
                                        asciiLines = PopDenseAsciiArt.EMPTY_ARCHIVE,
                                        title = "Arsip masih kosong",
                                        subtitle = "Catatan yang Anda arsipkan akan tersimpan rapi di sini."
                                    )
                                } else {
                                    PopEmptyState(
                                        asciiLines = PopDenseAsciiArt.EMPTY_NOTES,
                                        title = "Belum ada catatan",
                                        subtitle = "Catat ide singkat Anda di sini. Baris apa pun bisa dijadikan pengingat kapan saja.",
                                        actionLabel = "Tulis Catatan",
                                        onAction = onCreateNote
                                    )
                                }
                            }
                        } else {
                            if (state.pinnedNotes.isNotEmpty()) {
                                item(key = "hdr_pinned") {
                                    PopDivider(label = "Disematkan", count = state.pinnedNotes.size)
                                }
                                items(state.pinnedNotes, key = { "n_pin_${it.note.id}" }) { noteItem ->
                                    NoteRowCard(
                                        item = noteItem,
                                        disintegrationController = disintegrationController,
                                        onClick = { onOpenNote(noteItem.note.id, null) },
                                        onTogglePin = { onTogglePin(noteItem.note.id, noteItem.note.isPinned) },
                                        onToggleArchive = { onSetArchived(noteItem.note.id, !noteItem.note.isArchived) },
                                        onDelete = { onDeleteNote(noteItem.note.id) }
                                    )
                                }
                            }
                            if (state.unpinnedNotes.isNotEmpty()) {
                                item(key = "hdr_notes") {
                                    PopDivider(
                                        label = if (state.showArchivedNotes) "Arsip" else "Catatan",
                                        count = state.unpinnedNotes.size,
                                        modifier = Modifier.padding(top = PopTheme.spacing.xs)
                                    )
                                }
                                items(state.unpinnedNotes, key = { "n_reg_${it.note.id}" }) { noteItem ->
                                    NoteRowCard(
                                        item = noteItem,
                                        disintegrationController = disintegrationController,
                                        onClick = { onOpenNote(noteItem.note.id, null) },
                                        onTogglePin = { onTogglePin(noteItem.note.id, noteItem.note.isPinned) },
                                        onToggleArchive = { onSetArchived(noteItem.note.id, !noteItem.note.isArchived) },
                                        onDelete = { onDeleteNote(noteItem.note.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Primary Floating Action Button (hidden in Archive view or when empty state displays its own CTA)
        AnimatedVisibility(
            visible = !hasInlineEmptyCta && !isInArchiveView && !state.isLoading && state.errorMessage == null,
            enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.9f),
            exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = PopTheme.spacing.lg, bottom = PopTheme.spacing.lg)
        ) {
            PopButton(
                text = if (state.selectedTab == DashboardTab.NOTES) "Catatan Baru" else "Pengingat Baru",
                iconRes = R.drawable.ic_pop_add,
                variant = PopButtonVariant.Primary,
                onClick = {
                    if (state.selectedTab == DashboardTab.NOTES) {
                        onCreateNote()
                    } else {
                        onOpenReminderEditor(ReminderDraftTarget())
                    }
                }
            )
        }
    }
}

@Composable
private fun PermissionNoticeCard(
    notificationsGranted: Boolean,
    exactAlarmsAllowed: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PopTheme.colors
    PopCard(accented = true, showBrackets = true) {
        Column(verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_pop_bell),
                    contentDescription = null,
                    tint = colors.statusSnoozed,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Aktifkan Pengingat",
                    style = PopTheme.typography.sectionHeader,
                    color = colors.statusSnoozed,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painter = painterResource(id = R.drawable.ic_pop_close),
                    contentDescription = "Tutup",
                    tint = colors.textMuted,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                )
            }
            Text(
                text = when {
                    !notificationsGranted -> "Izinkan notifikasi agar pengingat POP tetap muncul tepat waktu."
                    else -> "Izinkan pengingat tepat waktu agar alarm tidak tertunda saat layar mati."
                },
                style = PopTheme.typography.caption,
                color = colors.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.sm)) {
                if (!notificationsGranted) {
                    PopButton(
                        text = "Izinkan Notifikasi",
                        variant = PopButtonVariant.Primary,
                        compact = true,
                        onClick = onRequestNotificationPermission
                    )
                } else if (!exactAlarmsAllowed) {
                    PopButton(
                        text = "Atur Sekarang",
                        variant = PopButtonVariant.Primary,
                        compact = true,
                        onClick = onOpenExactAlarmSettings
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderRowCard(
    item: ReminderWithNote,
    isOverdue: Boolean,
    disintegrationController: AsciiDisintegrationController,
    onOpenNote: () -> Unit,
    onEdit: () -> Unit,
    onComplete: () -> Unit,
    onReopen: () -> Unit,
    onSnooze: (Int) -> Unit
) {
    val colors = PopTheme.colors
    val reminder = item.reminder
    val status = ReminderStatus.fromName(reminder.status)
    val repeatRule = RepeatRule.fromName(reminder.repeatRule)
    val isDone = status == ReminderStatus.DONE
    val scope = rememberCoroutineScope()
    var cardBounds by remember { mutableStateOf<Rect?>(null) }
    var isDisintegrating by remember { mutableStateOf(false) }

    val cardAlpha by animateFloatAsState(
        targetValue = if (isDisintegrating) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "reminder_melt_alpha"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (isDisintegrating) 0.96f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "reminder_melt_scale"
    )

    PopCard(
        accented = isOverdue && !isDone,
        showBrackets = isOverdue && !isDone,
        onClick = { if (!isDisintegrating) onEdit() },
        onBoundsChanged = { cardBounds = it },
        modifier = Modifier.graphicsLayer {
            alpha = cardAlpha
            scaleX = cardScale
            scaleY = cardScale
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Top Metadata Row
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                PopBadge(
                    text = PopDateFormatters.formatRelativeDateTime(reminder.triggerAtMillis),
                    iconRes = R.drawable.ic_pop_bell,
                    textColor = when {
                        isDone -> colors.statusDone
                        isOverdue -> colors.statusOverdue
                        status == ReminderStatus.SNOOZED -> colors.statusSnoozed
                        else -> colors.textPrimary
                    },
                    borderColor = when {
                        isDone -> colors.statusDone.copy(alpha = 0.5f)
                        isOverdue -> colors.statusOverdue.copy(alpha = 0.7f)
                        status == ReminderStatus.SNOOZED -> colors.statusSnoozed.copy(alpha = 0.6f)
                        else -> colors.borderStrong
                    }
                )
                if (isOverdue && !isDone) {
                    PopBadge(
                        text = "Terlewat",
                        textColor = colors.statusOverdue,
                        borderColor = colors.statusOverdue.copy(alpha = 0.7f)
                    )
                }
                if (status == ReminderStatus.SNOOZED) {
                    PopBadge(
                        text = "Ditunda",
                        textColor = colors.statusSnoozed,
                        borderColor = colors.statusSnoozed.copy(alpha = 0.6f)
                    )
                }
                if (repeatRule != RepeatRule.NONE) {
                    PopBadge(
                        text = repeatRule.shortBadge,
                        iconRes = R.drawable.ic_pop_repeat
                    )
                }
            }

            // Reminder Title
            Text(
                text = reminder.title,
                style = PopTheme.typography.noteTitle.copy(
                    textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = if (isDone) colors.textMuted else colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Linked Note Jump Chip (uses subtle ASCII indicator instead of technical L01 code)
            Row(
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { if (!isDisintegrating) onOpenNote() }
                    .padding(vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (reminder.lineIndex != null) "◈" else "·",
                    style = PopTheme.typography.codeLine,
                    color = colors.textMuted
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = item.note.title.ifBlank { "Catatan tanpa judul" },
                    style = PopTheme.typography.caption,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (reminder.lineIndex != null) {
                    Text(
                        text = " · Baris",
                        style = PopTheme.typography.caption,
                        color = colors.textMuted
                    )
                }
            }

            // Balanced Quick Actions Row
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                        },
                        modifier = Modifier.weight(1.35f)
                    )
                    PopButton(
                        text = "+15m",
                        iconRes = R.drawable.ic_pop_snooze,
                        variant = PopButtonVariant.Ghost,
                        compact = true,
                        onClick = { if (!isDisintegrating) onSnooze(15) },
                        modifier = Modifier.weight(1f)
                    )
                    PopButton(
                        text = "+1j",
                        variant = PopButtonVariant.Ghost,
                        compact = true,
                        onClick = { if (!isDisintegrating) onSnooze(60) },
                        modifier = Modifier.weight(0.75f)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteRowCard(
    item: NoteWithReminders,
    disintegrationController: AsciiDisintegrationController,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = PopTheme.colors
    val note = item.note
    val scope = rememberCoroutineScope()
    val activeReminders = remember(item.reminders) {
        item.reminders
            .filter { ReminderStatus.fromName(it.status).isActive() }
            .sortedBy { it.triggerAtMillis }
    }
    var cardBounds by remember { mutableStateOf<Rect?>(null) }
    var isDisintegrating by remember { mutableStateOf(false) }

    val cardAlpha by animateFloatAsState(
        targetValue = if (isDisintegrating) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "note_melt_alpha"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (isDisintegrating) 0.96f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "note_melt_scale"
    )

    PopCard(
        accented = note.isPinned,
        showBrackets = note.isPinned,
        onClick = { if (!isDisintegrating) onClick() },
        onBoundsChanged = { cardBounds = it },
        modifier = Modifier.graphicsLayer {
            alpha = cardAlpha
            scaleX = cardScale
            scaleY = cardScale
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.title.ifBlank { "Catatan tanpa judul" },
                    style = PopTheme.typography.noteTitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (note.isPinned) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        painter = painterResource(id = R.drawable.ic_pop_pin),
                        contentDescription = "Disematkan",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            if (note.content.isNotBlank()) {
                Text(
                    text = note.content,
                    style = PopTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (activeReminders.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    val next = activeReminders.first()
                    PopBadge(
                        text = PopDateFormatters.formatRelativeDateTime(next.triggerAtMillis),
                        iconRes = R.drawable.ic_pop_bell,
                        textColor = colors.textPrimary,
                        borderColor = colors.borderStrong
                    )
                    if (activeReminders.size > 1) {
                        PopBadge(text = "+${activeReminders.size - 1} lainnya")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = PopDateFormatters.formatNoteTimestamp(note.updatedAt),
                    style = PopTheme.typography.timestamp,
                    color = colors.textMuted,
                    modifier = Modifier.weight(1f)
                )
                if (!note.isArchived) {
                    PopIconButton(
                        iconRes = R.drawable.ic_pop_pin,
                        contentDescription = if (note.isPinned) "Lepas semat" else "Sematkan",
                        tint = if (note.isPinned) colors.textPrimary else colors.textMuted,
                        bordered = false,
                        onClick = { if (!isDisintegrating) onTogglePin() }
                    )
                }
                PopIconButton(
                    iconRes = if (note.isArchived) R.drawable.ic_pop_unarchive else R.drawable.ic_pop_archive,
                    contentDescription = if (note.isArchived) "Pulihkan catatan" else "Arsipkan catatan",
                    tint = colors.textMuted,
                    bordered = false,
                    onClick = {
                        if (!isDisintegrating) {
                            isDisintegrating = true
                            disintegrationController.triggerBurst(cardBounds)
                            scope.launch {
                                delay(220L)
                                onToggleArchive()
                            }
                        }
                    }
                )
                PopIconButton(
                    iconRes = R.drawable.ic_pop_delete,
                    contentDescription = "Hapus catatan",
                    tint = colors.textMuted,
                    bordered = false,
                    onClick = {
                        if (!isDisintegrating) {
                            isDisintegrating = true
                            disintegrationController.triggerBurst(cardBounds, count = 56)
                            scope.launch {
                                delay(220L)
                                onDelete()
                            }
                        }
                    }
                )
            }
        }
    }
}
