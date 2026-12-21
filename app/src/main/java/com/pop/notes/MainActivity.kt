package com.pop.notes

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pop.notes.alarm.ReminderScheduler
import com.pop.notes.data.backup.PopBackupSerializer
import com.pop.notes.ui.DashboardTab
import com.pop.notes.ui.PopViewModel
import com.pop.notes.ui.ReminderFilter
import com.pop.notes.ui.components.AsciiDisintegrationOverlay
import com.pop.notes.ui.components.PopDotMatrixBackdrop
import com.pop.notes.ui.components.PopFeedbackBanner
import com.pop.notes.ui.components.PopSplashOverlay
import com.pop.notes.ui.components.rememberAsciiDisintegrationController
import com.pop.notes.ui.screens.DashboardScreen
import com.pop.notes.ui.screens.NoteEditorScreen
import com.pop.notes.ui.screens.PopDataBackupDialog
import com.pop.notes.ui.screens.ReminderDraftTarget
import com.pop.notes.ui.screens.ReminderEditorDialog
import com.pop.notes.ui.screens.SharedNoteDraft
import com.pop.notes.ui.theme.PopTheme
import com.pop.notes.widget.PopRemindersWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class DeepLinkRequest {
    data class OpenNote(
        val noteId: Long,
        val lineIndex: Int?,
        val token: Long = System.nanoTime()
    ) : DeepLinkRequest()

    data class OpenReminders(
        val openNewReminderDialog: Boolean,
        val token: Long = System.nanoTime()
    ) : DeepLinkRequest()

    data class ShareText(
        val subject: String?,
        val text: String,
        val token: Long = System.nanoTime()
    ) : DeepLinkRequest()
}

class MainActivity : ComponentActivity() {

    private val viewModel: PopViewModel by viewModels {
        val container = (application as PopApplication).container
        PopViewModel.Factory(container.repository, container.themePreferences)
    }

    private val pendingDeepLink = MutableStateFlow<DeepLinkRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureDeepLink(intent)

        setContent {
            val isDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            val deepLink by pendingDeepLink.collectAsStateWithLifecycle()

            PopTheme(darkTheme = isDark) {
                PopAppRoot(
                    viewModel = viewModel,
                    deepLink = deepLink,
                    onDeepLinkConsumed = { pendingDeepLink.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureDeepLink(intent)
    }

    private fun captureDeepLink(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()?.takeIf { it.isNotEmpty() }
            intent.removeExtra(Intent.EXTRA_TEXT)
            intent.removeExtra(Intent.EXTRA_SUBJECT)
            intent.action = null
            if (sharedText.isNotEmpty() || sharedSubject != null) {
                pendingDeepLink.value = DeepLinkRequest.ShareText(
                    subject = sharedSubject,
                    text = sharedText
                )
            }
            return
        }

        val openNewReminder = intent.getBooleanExtra(PopRemindersWidgetProvider.EXTRA_OPEN_NEW_REMINDER, false)
        val openTab = intent.getStringExtra(PopRemindersWidgetProvider.EXTRA_OPEN_TAB)
        if (openNewReminder || openTab == PopRemindersWidgetProvider.TAB_REMINDERS) {
            pendingDeepLink.value = DeepLinkRequest.OpenReminders(openNewReminderDialog = openNewReminder)
            intent.removeExtra(PopRemindersWidgetProvider.EXTRA_OPEN_NEW_REMINDER)
            intent.removeExtra(PopRemindersWidgetProvider.EXTRA_OPEN_TAB)
            return
        }

        val noteId = intent.getLongExtra(ReminderScheduler.EXTRA_NOTE_ID, -1L)
        if (noteId > 0L) {
            val lineIndex = if (intent.hasExtra(ReminderScheduler.EXTRA_LINE_INDEX)) {
                intent.getIntExtra(ReminderScheduler.EXTRA_LINE_INDEX, -1).takeIf { it >= 0 }
            } else {
                null
            }
            pendingDeepLink.value = DeepLinkRequest.OpenNote(noteId = noteId, lineIndex = lineIndex)
            intent.removeExtra(ReminderScheduler.EXTRA_NOTE_ID)
            intent.removeExtra(ReminderScheduler.EXTRA_LINE_INDEX)
        }
    }
}

@Composable
private fun PopAppRoot(
    viewModel: PopViewModel,
    deepLink: DeepLinkRequest?,
    onDeepLinkConsumed: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val disintegrationController = rememberAsciiDisintegrationController()
    val scope = rememberCoroutineScope()

    var showSplash by remember { mutableStateOf(true) }
    var reminderDraft by remember { mutableStateOf<ReminderDraftTarget?>(null) }
    var allowNotePickerInDialog by remember { mutableStateOf(false) }
    var pendingSharedDraft by remember { mutableStateOf<SharedNoteDraft?>(null) }
    var showBackupDialog by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = viewModel.buildBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Tidak dapat membuka lokasi tujuan.")
                }
            }.onSuccess {
                viewModel.postFeedback("Backup disimpan")
            }.onFailure {
                viewModel.postFeedback("Gagal menyimpan backup", isError = true)
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Tidak dapat membaca file backup.")
                }
            }.onSuccess { rawJson ->
                viewModel.restoreBackupJson(rawJson)
            }.onFailure {
                viewModel.postFeedback("Gagal membaca file backup", isError = true)
            }
        }
    }

    fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    var notificationsGranted by remember { mutableStateOf(checkNotificationPermission()) }
    var exactAlarmsAllowed by remember { mutableStateOf(viewModel.canScheduleExactAlarms()) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsGranted = checkNotificationPermission()
                exactAlarmsAllowed = viewModel.canScheduleExactAlarms()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Deep-link from notification or Home Screen widget
    LaunchedEffect(deepLink) {
        when (val req = deepLink) {
            is DeepLinkRequest.OpenNote -> {
                showSplash = false
                val lineArg = req.lineIndex ?: -1
                navController.navigate("editor/${req.noteId}?highlightLine=$lineArg") {
                    launchSingleTop = true
                }
                onDeepLinkConsumed()
            }
            is DeepLinkRequest.OpenReminders -> {
                showSplash = false
                navController.popBackStack("dashboard", inclusive = false)
                viewModel.selectTab(DashboardTab.REMINDERS)
                viewModel.selectReminderFilter(ReminderFilter.ACTIVE)
                if (req.openNewReminderDialog) {
                    allowNotePickerInDialog = true
                    reminderDraft = ReminderDraftTarget()
                }
                onDeepLinkConsumed()
            }
            is DeepLinkRequest.ShareText -> {
                showSplash = false
                pendingSharedDraft = SharedNoteDraft(
                    title = req.subject.orEmpty(),
                    content = req.text,
                    token = req.token
                )
                navController.popBackStack("dashboard", inclusive = false)
                navController.navigate("editor/0?highlightLine=-1")
                onDeepLinkConsumed()
            }
            null -> Unit
        }
    }

    // Auto-dismiss transient confirmation banner
    LaunchedEffect(uiState.feedback?.id) {
        if (uiState.feedback != null) {
            delay(2800L)
            viewModel.dismissFeedback()
        }
    }

    PopDotMatrixBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            NavHost(
                navController = navController,
                startDestination = "dashboard"
            ) {
                composable("dashboard") {
                    DashboardScreen(
                        state = uiState,
                        notificationsGranted = notificationsGranted,
                        exactAlarmsAllowed = exactAlarmsAllowed,
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onOpenExactAlarmSettings = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        disintegrationController = disintegrationController,
                        onSelectTab = viewModel::selectTab,
                        onSelectReminderFilter = viewModel::selectReminderFilter,
                        onReminderSearchQueryChange = viewModel::updateReminderSearchQuery,
                        onNoteSearchQueryChange = viewModel::updateNoteSearchQuery,
                        onToggleArchivedView = viewModel::setShowArchivedNotes,
                        onOpenBackupDialog = { showBackupDialog = true },
                        onToggleTheme = viewModel::toggleTheme,
                        onRetry = viewModel::retry,
                        onOpenNote = { noteId, lineIndex ->
                            val lineArg = lineIndex ?: -1
                            navController.navigate("editor/$noteId?highlightLine=$lineArg")
                        },
                        onCreateNote = {
                            navController.navigate("editor/0?highlightLine=-1")
                        },
                        onTogglePin = viewModel::togglePin,
                        onSetArchived = viewModel::setArchived,
                        onDeleteNote = { id -> viewModel.deleteNote(id) },
                        onOpenReminderEditor = { draft ->
                            allowNotePickerInDialog = draft.noteId == null
                            reminderDraft = draft
                        },
                        onCompleteReminder = viewModel::completeReminder,
                        onReopenReminder = viewModel::reopenReminder,
                        onSnoozeReminder = viewModel::snoozeReminder,
                        onDeleteReminder = viewModel::deleteReminder,
                        onClearCompletedReminders = viewModel::clearCompletedReminders
                    )
                }

                composable(
                    route = "editor/{noteId}?highlightLine={highlightLine}",
                    arguments = listOf(
                        navArgument("noteId") {
                            type = NavType.LongType
                            defaultValue = 0L
                        },
                        navArgument("highlightLine") {
                            type = NavType.IntType
                            defaultValue = -1
                        }
                    )
                ) { entry ->
                    val noteId = entry.arguments?.getLong("noteId") ?: 0L
                    val highlightLine = entry.arguments?.getInt("highlightLine")?.takeIf { it >= 0 }
                    NoteEditorScreen(
                        initialNoteId = noteId,
                        highlightLineIndex = highlightLine,
                        initialSharedDraft = if (noteId <= 0L) pendingSharedDraft else null,
                        onSharedDraftConsumed = { pendingSharedDraft = null },
                        viewModel = viewModel,
                        disintegrationController = disintegrationController,
                        onBack = { navController.popBackStack() },
                        onOpenReminderEditor = { draft ->
                            allowNotePickerInDialog = false
                            reminderDraft = draft
                        }
                    )
                }
            }

            // Transient Editorial Feedback Banner
            AnimatedVisibility(
                visible = uiState.feedback != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = PopTheme.spacing.lg, vertical = PopTheme.spacing.lg)
            ) {
                uiState.feedback?.let { fb ->
                    PopFeedbackBanner(
                        message = fb.message,
                        isError = fb.isError,
                        onDismiss = viewModel::dismissFeedback
                    )
                }
            }

            // Local Data & Backup Dialog
            if (showBackupDialog) {
                PopDataBackupDialog(
                    onDismiss = { showBackupDialog = false },
                    onExportJson = {
                        exportBackupLauncher.launch(PopBackupSerializer.defaultBackupFileName())
                    },
                    onImportJson = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                )
            }

            // Reminder Editor Modal Dialog
            reminderDraft?.let { draft ->
                ReminderEditorDialog(
                    target = draft,
                    availableNotes = uiState.allNotesForPicker,
                    allowNoteSelection = allowNotePickerInDialog,
                    onDismiss = { reminderDraft = null },
                    onSave = { reminderId, noteId, lineIndex, lineSnippet, title, triggerMillis, repeatRule ->
                        viewModel.saveReminder(
                            reminderId = reminderId,
                            noteId = noteId,
                            newNoteTitleFallback = title,
                            lineIndex = lineIndex,
                            lineSnippet = lineSnippet,
                            title = title,
                            triggerAtMillis = triggerMillis,
                            repeatRule = repeatRule,
                            onSaved = { reminderDraft = null }
                        )
                    },
                    onDelete = { id, dialogBounds ->
                        disintegrationController.triggerBurst(dialogBounds, count = 56)
                        reminderDraft = null
                        scope.launch {
                            delay(180L)
                            viewModel.deleteReminder(id)
                        }
                    }
                )
            }
        }

        // Single top-level ASCII disintegration particle overlay (zero idle cost)
        AsciiDisintegrationOverlay(controller = disintegrationController)

        // Signature Monochrome ASCII Splash Overlay (auto-fades ~900ms, tap to skip)
        if (showSplash) {
            PopSplashOverlay(onFinished = { showSplash = false })
        }
    }
}
