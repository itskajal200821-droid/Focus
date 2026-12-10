package com.example.ui.block

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.FocusLockApp
import com.example.MainActivity
import com.example.data.repository.FocusRepository
import com.example.ui.components.EmergencyExitChallengeDialog
import com.example.ui.theme.FocusLockTheme
import kotlinx.coroutines.launch

class BlockOverlayActivity : ComponentActivity() {

    private val app by lazy { application as FocusLockApp }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    goToHomeLauncher()
                }
            },
        )

        val pkgName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: "Distracting App"
        val reasonTitle = intent.getStringExtra(EXTRA_REASON_TITLE) ?: "App Blocked"
        val message = intent.getStringExtra(EXTRA_MESSAGE)
            ?: "Take a breath. Protect your focus and return to what matters."
        val isStrict = intent.getBooleanExtra(EXTRA_STRICT_ACTIVE, false)
        val usedMinutes = intent.getIntExtra(EXTRA_USED_MINUTES, 0)
        val limitMinutes = intent.getIntExtra(EXTRA_LIMIT_MINUTES, 0)

        setContent {
            val settings by app.preferencesRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.prefs.UserSettings()
            )
            var showEmergencyDialog by remember { mutableStateOf(false) }

            FocusLockTheme(
                themeMode = settings.themeMode,
                accentTheme = settings.accentTheme,
            ) {
                BlockShieldContent(
                    appName = appName,
                    reasonTitle = reasonTitle,
                    message = message,
                    isStrict = isStrict,
                    usedMinutes = usedMinutes,
                    limitMinutes = limitMinutes,
                    onGoHome = { goToHomeLauncher() },
                    onOpenFocusLock = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                        )
                        finish()
                    },
                    onRequestEmergencyUnlock = {
                        showEmergencyDialog = true
                    },
                )

                if (showEmergencyDialog) {
                    EmergencyExitChallengeDialog(
                        exitType = settings.emergencyExitType,
                        cooldownSeconds = settings.emergencyCooldownSeconds,
                        expectedPhrase = settings.emergencyPhrase,
                        onDismiss = { showEmergencyDialog = false },
                        onUnlockConfirmed = {
                            showEmergencyDialog = false
                            lifecycleScope.launch {
                                app.preferencesRepository.recordEmergencyExit(FocusRepository.currentEpochDay())
                                app.preferencesRepository.setStrictModeUntil(0L)
                                if (pkgName.isNotBlank()) {
                                    val existing = app.focusRepository.getBlockedAppsSnapshot()
                                        .firstOrNull { it.packageName == pkgName }
                                    if (existing != null) {
                                        app.focusRepository.upsertBlockedApp(
                                            existing.copy(
                                                isPermanentlyBlocked = false,
                                                tempBlockUntilMillis = 0L,
                                                dailyLimitMinutes = 0,
                                            )
                                        )
                                    }
                                }
                                finish()
                            }
                        },
                    )
                }
            }
        }
    }

    private fun goToHomeLauncher() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_pkg_name"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_REASON_TITLE = "extra_reason_title"
        const val EXTRA_MESSAGE = "extra_message"
        const val EXTRA_STRICT_ACTIVE = "extra_strict_active"
        const val EXTRA_USED_MINUTES = "extra_used_minutes"
        const val EXTRA_LIMIT_MINUTES = "extra_limit_minutes"
    }
}

@Composable
private fun BlockShieldContent(
    appName: String,
    reasonTitle: String,
    message: String,
    isStrict: Boolean,
    usedMinutes: Int,
    limitMinutes: Int,
    onGoHome: () -> Unit,
    onOpenFocusLock: () -> Unit,
    onRequestEmergencyUnlock: () -> Unit,
) {
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surface,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            MaterialTheme.colorScheme.surface,
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                Icon(
                    imageVector = if (isStrict) Icons.Rounded.Lock else Icons.Rounded.Shield,
                    contentDescription = "FocusLock Shield",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(44.dp),
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = reasonTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            Text(
                text = "$appName is paused",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
            )

            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (limitMinutes > 0) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = "Today's usage: ${usedMinutes}m / ${limitMinutes}m daily limit",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onGoHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("block_overlay_home_button"),
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Return to Home Screen")
            }

            OutlinedButton(
                onClick = onOpenFocusLock,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("block_overlay_open_app_button"),
            ) {
                Text("Open FocusLock Dashboard")
            }

            if (isStrict) {
                TextButton(
                    onClick = onRequestEmergencyUnlock,
                    modifier = Modifier.testTag("block_overlay_emergency_button"),
                ) {
                    Text(
                        text = "Strict Mode Active • Emergency Exit Challenge",
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
    }
}
