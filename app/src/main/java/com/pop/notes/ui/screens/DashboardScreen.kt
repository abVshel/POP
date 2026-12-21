package com.pop.notes.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pop.notes.BuildConfig
import com.pop.notes.R
import com.pop.notes.data.local.NoteWithReminders
import com.pop.notes.data.local.ReminderWithNote
import com.pop.notes.data.model.NoteLineParser
import com.pop.notes.data.model.ReminderStatus
import com.pop.notes.data.model.RepeatRule
import com.pop.notes.ui.DashboardTab
import com.pop.notes.ui.PopUiState
import com.pop.notes.ui.components.AsciiDisintegrationController
import com.pop.notes.ui.components.PopAsciiArt
import com.pop.notes.ui.components.PopBadge
import com.pop.notes.ui.components.PopButton
import com.pop.notes.ui.components.PopButtonVariant
import com.pop.notes.ui.components.PopCard
import com.pop.notes.ui.components.PopDivider
import com.pop.notes.ui.components.PopEmptyState
import com.pop.notes.ui.components.PopErrorState
import com.pop.notes.ui.components.PopIconButton
import com.pop.notes.ui.components.PopLoadingState
import com.pop.notes.ui.components.PopSegmentedControl
import com.pop.notes.ui.components.PopTextField
import com.pop.notes.ui.theme.PopTheme
import com.pop.notes.ui.util.PopDateFormatters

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

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Editorial Masthead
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "POP",
                                style = PopTheme.typography.masthead,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.width(PopTheme.spacing.sm))
                            PopBadge(
                                text = "v${BuildConfig.VERSION_NAME}",
                                bracketed = true
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${PopDateFormatters.formatMastheadDate()}  //  LOCAL-FIRST",
                            style = PopTheme.typography.sectionHeader,
                            color = colors.textMuted
                        )
                    }
                    if (state.selectedTab == DashboardTab.NOTES) {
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
                    PopIconButton(
                        iconRes = R.drawable.ic_pop_theme,
                        contentDescription = "Ganti tema terang/gelap",
                        onClick = onToggleTheme
                    )
                }

                Spacer(modifier = Modifier.height(PopTheme.spacing.md))

                // Clean separation: Today/Upcoming Reminders vs Notes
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

                // Notes tab search + archive switcher
                AnimatedVisibility(
                    visible = state.selectedTab == DashboardTab.NOTES && showSearch,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(PopTheme.spacing.sm))
                        PopTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = "Cari judul atau isi catatan...",
                            leadingIcon = R.drawable.ic_pop_search
                        )
                    }
                }

                if (state.selectedTab == DashboardTab.NOTES) {
                    Spacer(modifier = Modifier.height(PopTheme.spacing.sm))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)
                    ) {
                        PopBadge(
                            text = if (!state.showArchivedNotes) "• AKTIF" else "AKTIF",
                            textColor = if (!state.showArchivedNotes) colors.onAccent else colors.textSecondary,
                            backgroundColor = if (!state.showArchivedNotes) colors.accent else colors.surface,
                            borderColor = if (!state.showArchivedNotes) colors.accent else colors.borderHairline,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onToggleArchivedView(false) }
                        )
                        PopBadge(
                            text = if (state.showArchivedNotes) "• ARSIP" else "ARSIP",
                            textColor = if (state.showArchivedNotes) colors.onAccent else colors.textSecondary,
                            backgroundColor = if (state.showArchivedNotes) colors.accent else colors.surface,
                            borderColor = if (state.showArchivedNotes) colors.accent else colors.borderHairline,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onToggleArchivedView(true) }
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
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.sm)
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

                        val hasNoReminders = state.overdueReminders.isEmpty() &&
                            state.todayReminders.isEmpty() &&
                            state.upcomingReminders.isEmpty() &&
                            state.completedReminders.isEmpty()

                        if (hasNoReminders) {
                            item(key = "empty_reminders") {
                                PopEmptyState(
                                    asciiArt = PopAsciiArt.EMPTY_REMINDERS,
                                    title = "Belum ada pengingat terjadwal",
                                    subtitle = "Ubah catatan atau baris tertentu menjadi alarm lokal Android yang tetap aktif walau aplikasi ditutup.",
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
                                        label = "Hari Ini",
                                        count = state.todayReminders.size,
                                        modifier = Modifier.padding(top = PopTheme.spacing.sm)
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
                                        modifier = Modifier.padding(top = PopTheme.spacing.sm)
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
                                            .padding(top = PopTheme.spacing.md)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) { showCompletedSection = !showCompletedSection },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PopDivider(
                                            label = if (showCompletedSection) "Selesai (Tutup)" else "Selesai (Tampil)",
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
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.sm)
                    ) {
                        val isEmpty = state.pinnedNotes.isEmpty() && state.unpinnedNotes.isEmpty()
                        if (isEmpty) {
                            item(key = "empty_notes") {
                                if (state.searchQuery.isNotBlank()) {
                                    PopEmptyState(
                                        asciiArt = PopAsciiArt.EMPTY_SEARCH,
                                        title = "Catatan tidak ditemukan",
                                        subtitle = "Tidak ada kecocokan untuk “${state.searchQuery}”."
                                    )
                                } else if (state.showArchivedNotes) {
                                    PopEmptyState(
                                        asciiArt = PopAsciiArt.EMPTY_NOTES,
                                        title = "Arsip masih kosong",
                                        subtitle = "Catatan yang sudah Anda arsipkan akan tersimpan rapi di sini."
                                    )
                                } else {
                                    PopEmptyState(
                                        asciiArt = PopAsciiArt.EMPTY_NOTES,
                                        title = "Mulai menulis catatan pertama",
                                        subtitle = "Simpan ide cepat secara offline, lalu tandai baris mana saja menjadi pengingat.",
                                        actionLabel = "Catatan Baru",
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
                                        label = if (state.showArchivedNotes) "Arsip" else "Semua Catatan",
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

        // Primary Editorial Bottom Action Button
        PopButton(
            text = if (state.selectedTab == DashboardTab.NOTES) "+ Catatan Baru" else "+ Pengingat",
            variant = PopButtonVariant.Primary,
            onClick = {
                if (state.selectedTab == DashboardTab.NOTES) {
                    onCreateNote()
                } else {
                    onOpenReminderEditor(ReminderDraftTarget())
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = PopTheme.spacing.lg, bottom = PopTheme.spacing.lg)
        )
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
                    painter = painterResource(id = R.drawable.ic_pop_warning),
                    contentDescription = null,
                    tint = colors.statusSnoozed,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
                Text(
                    text = "IZIN ALARM BACKGROUND",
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
                    !notificationsGranted -> "Aktifkan izin notifikasi agar pengingat POP tetap muncul saat aplikasi ditutup."
                    else -> "Aktifkan izin Alarm Akurat (Exact Alarm) agar jadwal pengingat tidak terlambat di mode hemat daya."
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
                        text = "Atur Alarm Akurat",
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
    var cardBounds by remember { mutableStateOf<Rect?>(null) }

    PopCard(
        accented = isOverdue && !isDone,
        showBrackets = isOverdue && !isDone,
        onClick = onEdit,
        onBoundsChanged = { cardBounds = it }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)) {
            // Top Metadata Row
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                PopBadge(
                    text = PopDateFormatters.formatRelativeDateTime(reminder.triggerAtMillis),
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
                        text = "TERLEWAT",
                        textColor = colors.statusOverdue,
                        borderColor = colors.statusOverdue.copy(alpha = 0.7f)
                    )
                }
                if (status == ReminderStatus.SNOOZED) {
                    PopBadge(
                        text = "DITUNDA",
                        textColor = colors.statusSnoozed,
                        borderColor = colors.statusSnoozed.copy(alpha = 0.6f)
                    )
                }
                if (repeatRule != RepeatRule.NONE) {
                    PopBadge(text = repeatRule.shortBadge)
                }
                if (reminder.lineIndex != null) {
                    PopBadge(text = NoteLineParser.formatLineBadge(reminder.lineIndex))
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

            // Linked Note Jump Chip
            Row(
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenNote
                    )
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_pop_line_link),
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = item.note.title.ifBlank { "Catatan tanpa judul" },
                    style = PopTheme.typography.timestamp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Actions Row
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isDone) {
                    PopButton(
                        text = "Selesai",
                        iconRes = R.drawable.ic_pop_check,
                        variant = PopButtonVariant.Secondary,
                        compact = true,
                        onClick = {
                            disintegrationController.triggerBurst(cardBounds)
                            onComplete()
                        }
                    )
                    PopButton(
                        text = "+15m",
                        iconRes = R.drawable.ic_pop_snooze,
                        variant = PopButtonVariant.Ghost,
                        compact = true,
                        onClick = { onSnooze(15) }
                    )
                    PopButton(
                        text = "+1j",
                        variant = PopButtonVariant.Ghost,
                        compact = true,
                        onClick = { onSnooze(60) }
                    )
                } else {
                    PopButton(
                        text = "Aktifkan",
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
    val activeReminders = remember(item.reminders) {
        item.reminders
            .filter { ReminderStatus.fromName(it.status).isActive() }
            .sortedBy { it.triggerAtMillis }
    }
    var cardBounds by remember { mutableStateOf<Rect?>(null) }

    PopCard(
        accented = note.isPinned,
        showBrackets = note.isPinned,
        onClick = onClick,
        onBoundsChanged = { cardBounds = it }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)) {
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
                    Spacer(modifier = Modifier.width(PopTheme.spacing.xs))
                    PopBadge(text = "PIN", bracketed = true)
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
                    horizontalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(PopTheme.spacing.xs)
                ) {
                    val next = activeReminders.first()
                    PopBadge(
                        text = "ALARM ${PopDateFormatters.formatRelativeDateTime(next.triggerAtMillis)}",
                        textColor = colors.textPrimary,
                        borderColor = colors.borderStrong
                    )
                    if (activeReminders.size > 1) {
                        PopBadge(text = "+${activeReminders.size - 1} LAINNYA")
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
                        onClick = onTogglePin
                    )
                }
                PopIconButton(
                    iconRes = if (note.isArchived) R.drawable.ic_pop_unarchive else R.drawable.ic_pop_archive,
                    contentDescription = if (note.isArchived) "Pulihkan catatan" else "Arsipkan catatan",
                    tint = colors.textMuted,
                    bordered = false,
                    onClick = {
                        disintegrationController.triggerBurst(cardBounds)
                        onToggleArchive()
                    }
                )
                PopIconButton(
                    iconRes = R.drawable.ic_pop_delete,
                    contentDescription = "Hapus catatan",
                    tint = colors.textMuted,
                    bordered = false,
                    onClick = {
                        disintegrationController.triggerBurst(cardBounds, count = 60)
                        onDelete()
                    }
                )
            }
        }
    }
}
