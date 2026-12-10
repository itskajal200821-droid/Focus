package com.example

import android.app.Application
import com.example.data.db.AppDatabase
import com.example.data.prefs.PreferencesRepository
import com.example.data.repository.FocusRepository
import com.example.system.AlarmScheduler
import com.example.system.AppCatalogHelper
import com.example.system.NotificationHelper
import com.example.system.UsageStatsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FocusLockApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { AppDatabase.getInstance(this) }
    val preferencesRepository by lazy { PreferencesRepository(this) }
    val focusRepository by lazy { FocusRepository(database, preferencesRepository) }
    val appCatalogHelper by lazy { AppCatalogHelper(this) }
    val usageStatsHelper by lazy { UsageStatsHelper(this, appCatalogHelper) }
    val notificationHelper by lazy { NotificationHelper(this) }
    val alarmScheduler by lazy { AlarmScheduler(this) }

    override fun onCreate() {
        super.onCreate()
        notificationHelper.ensureChannels()
        applicationScope.launch {
            focusRepository.ensureDefaultsSeeded()
            val settings = preferencesRepository.getSnapshot()
            alarmScheduler.syncAlarms(settings)
        }
    }
}
