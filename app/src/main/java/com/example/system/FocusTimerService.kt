package com.example.system

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.FocusLockApp
import com.example.data.prefs.ActiveTimerSnapshot
import com.example.data.repository.FocusRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LiveTimerState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val mode: String = "POMODORO",
    val label: String = "Study Session",
    val plannedMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val strictMode: Boolean = false,
    val startedAtMillis: Long = 0L,
    val lastCompletedMessage: String? = null,
)

class FocusTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickJob: Job? = null

    private val app by lazy { application as FocusLockApp }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val mode = intent.getStringExtra(EXTRA_MODE) ?: "POMODORO"
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 25).coerceIn(1, 240)
                val label = intent.getStringExtra(EXTRA_LABEL) ?: modeLabel(mode)
                val strict = intent.getBooleanExtra(EXTRA_STRICT, false)
                startSession(mode, minutes, label, strict)
            }
            ACTION_PAUSE -> pauseSession()
            ACTION_RESUME -> resumeSession()
            ACTION_STOP -> stopSession(completed = false)
            ACTION_RESTORE -> restoreSessionIfNeeded()
        }
        return START_STICKY
    }

    private fun startSession(mode: String, minutes: Int, label: String, strict: Boolean) {
        val now = System.currentTimeMillis()
        val endMillis = now + minutes * 60_000L
        val snapshot = ActiveTimerSnapshot(
            isRunning = true,
            isPaused = false,
            mode = mode,
            plannedMinutes = minutes,
            endTimeMillis = endMillis,
            pausedRemainingSeconds = minutes * 60,
            label = label,
            strictMode = strict,
            startedAtMillis = now,
        )
        serviceScope.launch {
            app.preferencesRepository.saveActiveTimer(snapshot)
            if (strict) {
                val currentStrict = app.preferencesRepository.getSnapshot().strictModeActiveUntilMillis
                if (endMillis > currentStrict) {
                    app.preferencesRepository.setStrictModeUntil(endMillis)
                }
            }
        }
        _timerState.value = LiveTimerState(
            isRunning = true,
            isPaused = false,
            mode = mode,
            label = label,
            plannedMinutes = minutes,
            remainingSeconds = minutes * 60,
            strictMode = strict,
            startedAtMillis = now,
            lastCompletedMessage = null,
        )
        promoteToForeground(label, minutes * 60, isPaused = false)
        startTicker()
    }

    private fun pauseSession() {
        val current = _timerState.value
        if (!current.isRunning || current.isPaused || current.strictMode) return
        tickJob?.cancel()
        val updated = current.copy(isPaused = true)
        _timerState.value = updated
        serviceScope.launch {
            app.preferencesRepository.saveActiveTimer(
                ActiveTimerSnapshot(
                    isRunning = true,
                    isPaused = true,
                    mode = updated.mode,
                    plannedMinutes = updated.plannedMinutes,
                    endTimeMillis = 0L,
                    pausedRemainingSeconds = updated.remainingSeconds,
                    label = updated.label,
                    strictMode = updated.strictMode,
                    startedAtMillis = updated.startedAtMillis,
                )
            )
        }
        promoteToForeground("${updated.label} (Paused)", updated.remainingSeconds, isPaused = true)
    }

    private fun resumeSession() {
        val current = _timerState.value
        if (!current.isRunning || !current.isPaused) return
        val now = System.currentTimeMillis()
        val endMillis = now + current.remainingSeconds * 1000L
        val updated = current.copy(isPaused = false)
        _timerState.value = updated
        serviceScope.launch {
            app.preferencesRepository.saveActiveTimer(
                ActiveTimerSnapshot(
                    isRunning = true,
                    isPaused = false,
                    mode = updated.mode,
                    plannedMinutes = updated.plannedMinutes,
                    endTimeMillis = endMillis,
                    pausedRemainingSeconds = updated.remainingSeconds,
                    label = updated.label,
                    strictMode = updated.strictMode,
                    startedAtMillis = updated.startedAtMillis,
                )
            )
        }
        promoteToForeground(updated.label, updated.remainingSeconds, isPaused = false)
        startTicker()
    }

    private fun stopSession(completed: Boolean) {
        tickJob?.cancel()
        val current = _timerState.value
        val now = System.currentTimeMillis()
        val elapsedMinutes = if (current.startedAtMillis > 0L) {
            if (completed) {
                current.plannedMinutes
            } else {
                val spentSec = (current.plannedMinutes * 60) - current.remainingSeconds
                (spentSec / 60).coerceAtLeast(0)
            }
        } else 0

        serviceScope.launch {
            val settings = app.preferencesRepository.getSnapshot()
            if (current.isRunning && (completed || elapsedMinutes >= 1)) {
                val achievedGoal = app.focusRepository.recordFocusSession(
                    mode = current.mode,
                    startedAtMillis = if (current.startedAtMillis > 0L) current.startedAtMillis else now,
                    endedAtMillis = now,
                    plannedMinutes = current.plannedMinutes,
                    actualMinutes = elapsedMinutes.coerceAtLeast(if (completed) 1 else 0),
                    completed = completed,
                    label = current.label,
                )
                if (completed) {
                    if (current.mode != "BREAK" && settings.notifyBreakReminders) {
                        app.notificationHelper.postBreakReminder(current.plannedMinutes)
                    }
                    if (achievedGoal && settings.notifyAchievements) {
                        val updatedSettings = app.preferencesRepository.getSnapshot()
                        app.notificationHelper.postAchievement(updatedSettings.currentStreakDays)
                    }
                }
            }
            app.preferencesRepository.clearActiveTimer()
        }

        _timerState.value = LiveTimerState(
            isRunning = false,
            isPaused = false,
            mode = current.mode,
            label = current.label,
            plannedMinutes = current.plannedMinutes,
            remainingSeconds = current.plannedMinutes * 60,
            strictMode = false,
            startedAtMillis = 0L,
            lastCompletedMessage = if (completed) {
                "${current.label} complete (${current.plannedMinutes}m)"
            } else null,
        )

        stopForegroundCompat()
        stopSelf()
    }

    private fun restoreSessionIfNeeded() {
        serviceScope.launch {
            val snap = app.preferencesRepository.getSnapshot().activeTimer
            if (!snap.isRunning) {
                stopForegroundCompat()
                stopSelf()
                return@launch
            }
            if (snap.isPaused) {
                _timerState.value = LiveTimerState(
                    isRunning = true,
                    isPaused = true,
                    mode = snap.mode,
                    label = snap.label,
                    plannedMinutes = snap.plannedMinutes,
                    remainingSeconds = snap.pausedRemainingSeconds.coerceAtLeast(1),
                    strictMode = snap.strictMode,
                    startedAtMillis = snap.startedAtMillis,
                )
                promoteToForeground("${snap.label} (Paused)", snap.pausedRemainingSeconds, isPaused = true)
            } else {
                val remaining = ((snap.endTimeMillis - System.currentTimeMillis()) / 1000L).toInt()
                if (remaining <= 0) {
                    _timerState.value = LiveTimerState(
                        isRunning = true,
                        isPaused = false,
                        mode = snap.mode,
                        label = snap.label,
                        plannedMinutes = snap.plannedMinutes,
                        remainingSeconds = 0,
                        strictMode = snap.strictMode,
                        startedAtMillis = snap.startedAtMillis,
                    )
                    stopSession(completed = true)
                } else {
                    _timerState.value = LiveTimerState(
                        isRunning = true,
                        isPaused = false,
                        mode = snap.mode,
                        label = snap.label,
                        plannedMinutes = snap.plannedMinutes,
                        remainingSeconds = remaining,
                        strictMode = snap.strictMode,
                        startedAtMillis = snap.startedAtMillis,
                    )
                    promoteToForeground(snap.label, remaining, isPaused = false)
                    startTicker()
                }
            }
        }
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            val snap = app.preferencesRepository.getSnapshot().activeTimer
            var targetEnd = snap.endTimeMillis
            if (targetEnd <= 0L) {
                targetEnd = System.currentTimeMillis() + _timerState.value.remainingSeconds * 1000L
            }
            while (isActive) {
                val remSec = ((targetEnd - System.currentTimeMillis()) / 1000L).toInt()
                if (remSec <= 0) {
                    _timerState.value = _timerState.value.copy(remainingSeconds = 0)
                    stopSession(completed = true)
                    break
                }
                val current = _timerState.value
                _timerState.value = current.copy(remainingSeconds = remSec)
                updateNotification(current.label, remSec, isPaused = false)
                delay(1000L)
            }
        }
    }

    private fun promoteToForeground(label: String, remainingSeconds: Int, isPaused: Boolean) {
        val text = "${formatCountdown(remainingSeconds)} remaining • Stay focused"
        val notification = app.notificationHelper.buildTimerNotification(
            title = "FocusLock • $label",
            contentText = text,
            isPaused = isPaused,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.NOTIF_ID_TIMER,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NotificationHelper.NOTIF_ID_TIMER, notification)
        }
    }

    private fun updateNotification(label: String, remainingSeconds: Int, isPaused: Boolean) {
        if (!app.notificationHelper.canPostNotifications()) return
        val notif = app.notificationHelper.buildTimerNotification(
            title = "FocusLock • $label",
            contentText = "${formatCountdown(remainingSeconds)} remaining",
            isPaused = isPaused,
        )
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NotificationHelper.NOTIF_ID_TIMER, notif)
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onDestroy() {
        tickJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.action.TIMER_START"
        const val ACTION_PAUSE = "com.example.action.TIMER_PAUSE"
        const val ACTION_RESUME = "com.example.action.TIMER_RESUME"
        const val ACTION_STOP = "com.example.action.TIMER_STOP"
        const val ACTION_RESTORE = "com.example.action.TIMER_RESTORE"

        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_MINUTES = "extra_minutes"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_STRICT = "extra_strict"

        private val _timerState = MutableStateFlow(LiveTimerState())
        val timerState: StateFlow<LiveTimerState> = _timerState.asStateFlow()

        fun clearCompletedMessage() {
            _timerState.value = _timerState.value.copy(lastCompletedMessage = null)
        }

        fun syncSnapshotIntoState(snap: ActiveTimerSnapshot) {
            if (!snap.isRunning) {
                if (_timerState.value.isRunning) {
                    _timerState.value = LiveTimerState()
                }
                return
            }
            val rem = if (snap.isPaused) {
                snap.pausedRemainingSeconds
            } else {
                ((snap.endTimeMillis - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            }
            _timerState.value = LiveTimerState(
                isRunning = snap.isRunning,
                isPaused = snap.isPaused,
                mode = snap.mode,
                label = snap.label,
                plannedMinutes = snap.plannedMinutes,
                remainingSeconds = rem,
                strictMode = snap.strictMode,
                startedAtMillis = snap.startedAtMillis,
            )
        }

        fun startTimer(context: Context, mode: String, minutes: Int, label: String, strict: Boolean) {
            val intent = Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MODE, mode)
                putExtra(EXTRA_MINUTES, minutes)
                putExtra(EXTRA_LABEL, label)
                putExtra(EXTRA_STRICT, strict)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun pauseTimer(context: Context) {
            context.startService(
                Intent(context, FocusTimerService::class.java).apply { action = ACTION_PAUSE }
            )
        }

        fun resumeTimer(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, FocusTimerService::class.java).apply { action = ACTION_RESUME },
            )
        }

        fun stopTimer(context: Context) {
            context.startService(
                Intent(context, FocusTimerService::class.java).apply { action = ACTION_STOP }
            )
        }

        fun restoreTimer(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, FocusTimerService::class.java).apply { action = ACTION_RESTORE },
            )
        }

        fun formatCountdown(totalSeconds: Int): String {
            val safe = totalSeconds.coerceAtLeast(0)
            val h = safe / 3600
            val m = (safe % 3600) / 60
            val s = safe % 60
            return if (h > 0) {
                String.format("%d:%02d:%02d", h, m, s)
            } else {
                String.format("%02d:%02d", m, s)
            }
        }

        private fun modeLabel(mode: String): String = when (mode) {
            "POMODORO" -> "Pomodoro Focus"
            "DEEP_FOCUS" -> "Deep Focus"
            "BREAK" -> "Mindful Break"
            else -> "Custom Study"
        }
    }
}
