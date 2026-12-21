package com.pop.notes

import android.app.Application
import com.pop.notes.alarm.PopNotificationChannels
import com.pop.notes.alarm.ReminderScheduler
import com.pop.notes.data.local.PopDatabase
import com.pop.notes.data.preferences.ThemePreferences
import com.pop.notes.data.repository.PopRepository
import com.pop.notes.widget.PopRemindersWidgetProvider

class PopAppContainer(app: Application) {
    val database: PopDatabase = PopDatabase.getInstance(app)
    val scheduler: ReminderScheduler = ReminderScheduler(app)
    val repository: PopRepository = PopRepository(
        dao = database.popDao(),
        scheduler = scheduler,
        onRemindersChanged = { PopRemindersWidgetProvider.requestRefresh(app) }
    )
    val themePreferences: ThemePreferences = ThemePreferences(app)
}

class PopApplication : Application() {
    lateinit var container: PopAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        PopNotificationChannels.ensureCreated(this)
        container = PopAppContainer(this)
    }
}
