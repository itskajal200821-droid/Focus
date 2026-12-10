package com.example.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_TIMER = "focuslock_timer"
        const val CHANNEL_ALERTS = "focuslock_alerts"

        const val NOTIF_ID_TIMER = 1001
        const val NOTIF_ID_STUDY_REMINDER = 2001
        const val NOTIF_ID_BREAK_REMINDER = 2002
        const val NOTIF_ID_DAILY_REPORT = 2003
        const val NOTIF_ID_USAGE_ALERT = 2004
        const val NOTIF_ID_ACHIEVEMENT = 2005
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val timerChannel = NotificationChannel(
                CHANNEL_TIMER,
                context.getString(R.string.notif_channel_timer_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.notif_channel_timer_desc)
                setShowBadge(false)
            }
            val alertsChannel = NotificationChannel(
                CHANNEL_ALERTS,
                context.getString(R.string.notif_channel_alerts_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_alerts_desc)
            }
            manager.createNotificationChannel(timerChannel)
            manager.createNotificationChannel(alertsChannel)
        }
    }

    fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildTimerNotification(
        title: String,
        contentText: String,
        isPaused: Boolean,
    ): android.app.Notification {
        ensureChannels()
        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(openAppIntent)
            .setOngoing(!isPaused)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .build()
    }

    fun postStudyReminder() {
        postAlert(
            id = NOTIF_ID_STUDY_REMINDER,
            title = "Time to Focus",
            body = "Ready for a distraction-free study block? Start a FocusLock session.",
        )
    }

    fun postBreakReminder(completedMinutes: Int) {
        postAlert(
            id = NOTIF_ID_BREAK_REMINDER,
            title = "Focus Session Complete ($completedMinutes min)",
            body = "Great work! Step away from your screen and take a mindful break.",
        )
    }

    fun postDailyReport(screenTimeMinutes: Int, focusedMinutes: Int) {
        val screenHours = screenTimeMinutes / 60
        val screenRem = screenTimeMinutes % 60
        val screenStr = if (screenHours > 0) "${screenHours}h ${screenRem}m" else "${screenRem}m"
        postAlert(
            id = NOTIF_ID_DAILY_REPORT,
            title = "Daily Screen-Time Report",
            body = "Today: $screenStr total screen time • ${focusedMinutes}m focused in FocusLock.",
        )
    }

    fun postUsageLimitAlert(appName: String, usedMinutes: Int, limitMinutes: Int, isExceeded: Boolean) {
        val title = if (isExceeded) {
            "$appName Daily Limit Reached"
        } else {
            "$appName Approaching Daily Limit"
        }
        val body = if (isExceeded) {
            "You've used $appName for ${usedMinutes}m today (limit: ${limitMinutes}m). App is now locked."
        } else {
            "You've used ${usedMinutes}m of your ${limitMinutes}m daily budget for $appName."
        }
        postAlert(id = NOTIF_ID_USAGE_ALERT + appName.hashCode(), title = title, body = body)
    }

    fun postAchievement(streakDays: Int) {
        postAlert(
            id = NOTIF_ID_ACHIEVEMENT,
            title = "Daily Study Goal Achieved!",
            body = "You hit your focus goal today. Current study streak: $streakDays day${if (streakDays == 1) "" else "s"}!",
        )
    }

    private fun postAlert(id: Int, title: String, body: String) {
        if (!canPostNotifications()) return
        ensureChannels()
        val openIntent = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }
}
