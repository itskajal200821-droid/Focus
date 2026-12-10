package com.example.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.FocusLockApp
import com.example.data.prefs.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class AlarmScheduler(private val context: Context) {

    fun syncAlarms(settings: UserSettings) {
        if (settings.notifyStudyReminders) {
            scheduleDailyAlarm(
                requestCode = REQ_STUDY_REMINDER,
                action = ACTION_STUDY_REMINDER,
                hour = settings.studyReminderHour,
                minute = settings.studyReminderMinute,
            )
        } else {
            cancelAlarm(REQ_STUDY_REMINDER, ACTION_STUDY_REMINDER)
        }

        if (settings.notifyDailyReport) {
            scheduleDailyAlarm(
                requestCode = REQ_DAILY_REPORT,
                action = ACTION_DAILY_REPORT,
                hour = settings.dailyReportHour,
                minute = settings.dailyReportMinute,
            )
        } else {
            cancelAlarm(REQ_DAILY_REPORT, ACTION_DAILY_REPORT)
        }
    }

    private fun scheduleDailyAlarm(requestCode: Int, action: String, hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = buildPendingIntent(requestCode, action)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pending,
        )
    }

    private fun cancelAlarm(requestCode: Int, action: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildPendingIntent(requestCode, action))
    }

    private fun buildPendingIntent(requestCode: Int, action: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_STUDY_REMINDER = "com.example.action.STUDY_REMINDER"
        const val ACTION_DAILY_REPORT = "com.example.action.DAILY_REPORT"
        private const val REQ_STUDY_REMINDER = 4101
        private const val REQ_DAILY_REPORT = 4102
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        val app = context.applicationContext as FocusLockApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.preferencesRepository.getSnapshot()
                when (intent?.action) {
                    AlarmScheduler.ACTION_STUDY_REMINDER -> {
                        if (settings.notifyStudyReminders) {
                            app.notificationHelper.postStudyReminder()
                        }
                    }
                    AlarmScheduler.ACTION_DAILY_REPORT -> {
                        if (settings.notifyDailyReport) {
                            val usage = app.usageStatsHelper.loadUsageReport()
                            val focusedMin = app.focusRepository.getTodayFocusedMinutes()
                            app.notificationHelper.postDailyReport(
                                screenTimeMinutes = usage.todayTotalMinutes,
                                focusedMinutes = focusedMin,
                            )
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED &&
            intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        val pendingResult = goAsync()
        val app = context.applicationContext as FocusLockApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.preferencesRepository.getSnapshot()
                app.alarmScheduler.syncAlarms(settings)
                if (settings.activeTimer.isRunning) {
                    FocusTimerService.restoreTimer(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
