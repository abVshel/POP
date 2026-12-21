package com.pop.notes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pop.notes.data.local.NoteWithReminders
import com.pop.notes.data.local.ReminderWithNote
import com.pop.notes.data.model.ReminderStatus
import com.pop.notes.data.model.RepeatRule
import com.pop.notes.data.preferences.ThemePreferences
import com.pop.notes.data.repository.PopRepository
import com.pop.notes.ui.util.PopDateFormatters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class DashboardTab {
    REMINDERS,
    NOTES
}

data class PopFeedback(
    val id: Long = System.nanoTime(),
    val message: String,
    val isError: Boolean = false
)

data class PopUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val selectedTab: DashboardTab = DashboardTab.REMINDERS,
    val searchQuery: String = "",
    val showArchivedNotes: Boolean = false,
    val overdueReminders: List<ReminderWithNote> = emptyList(),
    val todayReminders: List<ReminderWithNote> = emptyList(),
    val upcomingReminders: List<ReminderWithNote> = emptyList(),
    val completedReminders: List<ReminderWithNote> = emptyList(),
    val pinnedNotes: List<NoteWithReminders> = emptyList(),
    val unpinnedNotes: List<NoteWithReminders> = emptyList(),
    val allNotesForPicker: List<NoteWithReminders> = emptyList(),
    val feedback: PopFeedback? = null
) {
    val activeReminderCount: Int
        get() = overdueReminders.size + todayReminders.size + upcomingReminders.size

    val visibleNoteCount: Int
        get() = pinnedNotes.size + unpinnedNotes.size
}

private data class FilterState(
    val tab: DashboardTab = DashboardTab.REMINDERS,
    val query: String = "",
    val showArchived: Boolean = false,
    val feedback: PopFeedback? = null,
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class PopViewModel(
    private val repository: PopRepository,
    val themePreferences: ThemePreferences
) : ViewModel() {

    private val filterState = MutableStateFlow(FilterState())
    private val retryTrigger = MutableStateFlow(0)

    val isDarkTheme: StateFlow<Boolean> = themePreferences.isDarkTheme

    private val visibleNotesFlow: Flow<List<NoteWithReminders>> = combine(
        filterState,
        retryTrigger
    ) { filter, _ -> filter.query to filter.showArchived }
        .flatMapLatest { (query, archived) ->
            if (archived) {
                repository.observeArchivedNotes(query)
            } else {
                repository.observeActiveNotes(query)
            }
        }

    private val allActiveNotesFlow: Flow<List<NoteWithReminders>> = retryTrigger.flatMapLatest {
        repository.observeActiveNotes("")
    }

    private val remindersFlow: Flow<List<ReminderWithNote>> = retryTrigger.flatMapLatest {
        repository.observeAllRemindersWithNotes()
    }

    val uiState: StateFlow<PopUiState> = combine(
        filterState,
        visibleNotesFlow,
        allActiveNotesFlow,
        remindersFlow
    ) { filter, visibleNotes, allActiveNotes, reminders ->
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        val overdue = mutableListOf<ReminderWithNote>()
        val todayList = mutableListOf<ReminderWithNote>()
        val upcoming = mutableListOf<ReminderWithNote>()
        val completed = mutableListOf<ReminderWithNote>()

        reminders.forEach { item ->
            val status = ReminderStatus.fromName(item.reminder.status)
            if (status == ReminderStatus.DONE) {
                completed.add(item)
            } else {
                val triggerDate = Instant.ofEpochMilli(item.reminder.triggerAtMillis)
                    .atZone(zone)
                    .toLocalDate()
                when {
                    item.reminder.triggerAtMillis < now -> overdue.add(item)
                    triggerDate == today -> todayList.add(item)
                    else -> upcoming.add(item)
                }
            }
        }

        val pinned = visibleNotes.filter { it.note.isPinned && !filter.showArchived }
        val unpinned = visibleNotes.filter { !it.note.isPinned || filter.showArchived }

        PopUiState(
            isLoading = false,
            errorMessage = filter.error,
            selectedTab = filter.tab,
            searchQuery = filter.query,
            showArchivedNotes = filter.showArchived,
            overdueReminders = overdue,
            todayReminders = todayList,
            upcomingReminders = upcoming,
            completedReminders = completed.sortedByDescending { it.reminder.updatedAt },
            pinnedNotes = pinned,
            unpinnedNotes = unpinned,
            allNotesForPicker = allActiveNotes,
            feedback = filter.feedback
        )
    }
        .catch { throwable ->
            emit(
                PopUiState(
                    isLoading = false,
                    errorMessage = throwable.message ?: "Gagal membaca database lokal."
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PopUiState(isLoading = true)
        )

    fun observeNote(noteId: Long): Flow<NoteWithReminders?> =
        repository.observeNoteWithReminders(noteId)

    fun canScheduleExactAlarms(): Boolean = repository.canScheduleExactAlarms()

    fun selectTab(tab: DashboardTab) {
        filterState.update { it.copy(tab = tab) }
    }

    fun updateSearchQuery(query: String) {
        filterState.update { it.copy(query = query) }
    }

    fun setShowArchivedNotes(showArchived: Boolean) {
        filterState.update { it.copy(showArchived = showArchived) }
    }

    fun toggleTheme() {
        themePreferences.toggleTheme()
    }

    fun dismissFeedback() {
        filterState.update { it.copy(feedback = null) }
    }

    fun retry() {
        filterState.update { it.copy(error = null) }
        retryTrigger.update { it + 1 }
    }

    fun postFeedback(message: String, isError: Boolean = false) {
        filterState.update {
            it.copy(feedback = PopFeedback(message = message, isError = isError))
        }
    }

    fun saveNote(
        noteId: Long?,
        title: String,
        content: String,
        isPinned: Boolean,
        onSaved: (Long) -> Unit = {},
        showMessage: Boolean = true
    ) {
        viewModelScope.launch {
            runCatching {
                repository.saveNote(noteId, title, content, isPinned)
            }.onSuccess { savedId ->
                if (showMessage) {
                    postFeedback("Catatan tersimpan")
                }
                onSaved(savedId)
            }.onFailure {
                postFeedback("Gagal menyimpan catatan", isError = true)
            }
        }
    }

    fun togglePin(noteId: Long, currentlyPinned: Boolean) {
        viewModelScope.launch {
            runCatching {
                repository.setNotePinned(noteId, !currentlyPinned)
            }.onSuccess {
                postFeedback(if (!currentlyPinned) "Catatan disematkan" else "Semat dilepas")
            }.onFailure {
                postFeedback("Gagal memperbarui semat", isError = true)
            }
        }
    }

    fun setArchived(noteId: Long, archived: Boolean) {
        viewModelScope.launch {
            runCatching {
                repository.setNoteArchived(noteId, archived)
            }.onSuccess {
                postFeedback(if (archived) "Catatan diarsipkan" else "Catatan dipulihkan")
            }.onFailure {
                postFeedback("Gagal memindahkan arsip", isError = true)
            }
        }
    }

    fun deleteNote(noteId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                repository.deleteNote(noteId)
            }.onSuccess {
                postFeedback("Catatan & pengingat terkait dihapus")
                onDeleted()
            }.onFailure {
                postFeedback("Gagal menghapus catatan", isError = true)
            }
        }
    }

    fun saveReminder(
        reminderId: Long?,
        noteId: Long?,
        newNoteTitleFallback: String?,
        lineIndex: Int?,
        lineSnippet: String?,
        title: String,
        triggerAtMillis: Long,
        repeatRule: RepeatRule,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            runCatching {
                val targetNoteId = if (noteId != null && noteId > 0L) {
                    noteId
                } else {
                    repository.saveNote(
                        noteId = null,
                        title = newNoteTitleFallback?.takeIf { it.isNotBlank() } ?: title.trim(),
                        content = "",
                        isPinned = false
                    )
                }
                repository.saveReminder(
                    reminderId = reminderId,
                    noteId = targetNoteId,
                    lineIndex = lineIndex,
                    lineSnippet = lineSnippet,
                    title = title,
                    triggerAtMillis = triggerAtMillis,
                    repeatRule = repeatRule
                )
            }.onSuccess {
                val whenLabel = PopDateFormatters.formatRelativeDateTime(triggerAtMillis)
                postFeedback("Pengingat dijadwalkan · $whenLabel")
                onSaved()
            }.onFailure {
                postFeedback("Gagal menyimpan pengingat", isError = true)
            }
        }
    }

    fun completeReminder(reminderId: Long) {
        viewModelScope.launch {
            runCatching {
                repository.completeReminder(reminderId)
            }.onSuccess { result ->
                if (result.repeated && result.nextTriggerAtMillis != null) {
                    val nextLabel = PopDateFormatters.formatRelativeDateTime(result.nextTriggerAtMillis)
                    postFeedback("Diulang · $nextLabel")
                } else {
                    postFeedback("Pengingat selesai")
                }
            }.onFailure {
                postFeedback("Gagal menyelesaikan pengingat", isError = true)
            }
        }
    }

    fun reopenReminder(reminderId: Long) {
        viewModelScope.launch {
            runCatching {
                repository.reopenReminder(reminderId)
            }.onSuccess {
                postFeedback("Pengingat diaktifkan ulang")
            }.onFailure {
                postFeedback("Gagal mengaktifkan ulang", isError = true)
            }
        }
    }

    fun snoozeReminder(reminderId: Long, minutes: Int) {
        viewModelScope.launch {
            runCatching {
                repository.snoozeReminder(reminderId, minutes)
            }.onSuccess {
                val label = if (minutes >= 60) "${minutes / 60} jam" else "$minutes menit"
                postFeedback("Pengingat ditunda $label")
            }.onFailure {
                postFeedback("Gagal menunda pengingat", isError = true)
            }
        }
    }

    fun deleteReminder(reminderId: Long) {
        viewModelScope.launch {
            runCatching {
                repository.deleteReminder(reminderId)
            }.onSuccess {
                postFeedback("Pengingat dihapus")
            }.onFailure {
                postFeedback("Gagal menghapus pengingat", isError = true)
            }
        }
    }

    class Factory(
        private val repository: PopRepository,
        private val themePreferences: ThemePreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PopViewModel(repository, themePreferences) as T
        }
    }
}
