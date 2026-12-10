package com.example.system

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.FocusLockApp
import com.example.data.db.DistractionRuleEntity
import com.example.data.repository.FocusRepository
import com.example.ui.block.BlockOverlayActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class FocusLockAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var lastCheckedPackage: String = ""
    private var lastPackageCheckMillis: Long = 0L
    private var lastSectionCheckMillis: Long = 0L
    private var lastSectionActionMillis: Long = 0L
    private var lastOverlayLaunchMillis: Long = 0L

    private val app by lazy { application as FocusLockApp }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceConnectedFlag = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        val now = System.currentTimeMillis()
        val isWindowChange = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED

        // Battery optimization: only run full app block check on window change or >= 1500ms interval
        if (isWindowChange || pkg != lastCheckedPackage || (now - lastPackageCheckMillis) >= 1500L) {
            lastCheckedPackage = pkg
            lastPackageCheckMillis = now
            checkFullAppBlockAndLimits(pkg, now)
        }

        // Only inspect view tree when active package is a supported short-video platform
        if (pkg in SUPPORTED_DISTRACTION_PACKAGES && (isWindowChange || (now - lastSectionCheckMillis) >= 600L)) {
            lastSectionCheckMillis = now
            val root = rootInActiveWindow ?: return
            val snapshots = collectNodeSnapshots(root, maxNodes = 120)
            checkDistractionSection(pkg, snapshots, now)
        }
    }

    private fun checkFullAppBlockAndLimits(pkg: String, now: Long) {
        serviceScope.launch {
            val usedMinutes = app.usageStatsHelper.getPackageTodayMinutes(pkg)
            val appRule = app.focusRepository.getBlockedAppsSnapshot().firstOrNull { it.packageName == pkg }
            val settings = app.preferencesRepository.getSnapshot()

            // Usage Limit approaching (80%) / exceeded notification
            if (appRule != null && appRule.dailyLimitMinutes > 0 && settings.notifyUsageAlerts) {
                val epochDay = FocusRepository.currentEpochDay(now)
                val threshold80 = (appRule.dailyLimitMinutes * 0.8f).toInt().coerceAtLeast(1)
                if (usedMinutes >= appRule.dailyLimitMinutes) {
                    if (app.preferencesRepository.markPackageAlerted(epochDay, "$pkg:100")) {
                        app.notificationHelper.postUsageLimitAlert(
                            appName = appRule.appName,
                            usedMinutes = usedMinutes,
                            limitMinutes = appRule.dailyLimitMinutes,
                            isExceeded = true,
                        )
                    }
                } else if (usedMinutes >= threshold80) {
                    if (app.preferencesRepository.markPackageAlerted(epochDay, "$pkg:80")) {
                        app.notificationHelper.postUsageLimitAlert(
                            appName = appRule.appName,
                            usedMinutes = usedMinutes,
                            limitMinutes = appRule.dailyLimitMinutes,
                            isExceeded = false,
                        )
                    }
                }
            }

            val decision = app.focusRepository.evaluateAppBlocking(pkg, usedMinutes, now)
            if (decision.shouldBlock && (now - lastOverlayLaunchMillis) >= 1200L) {
                lastOverlayLaunchMillis = now
                app.focusRepository.logBlockEvent(pkg, decision.appName, decision.reasonType)
                launchBlockOverlay(
                    packageName = pkg,
                    appName = decision.appName,
                    reasonTitle = decision.reasonTitle,
                    message = decision.message,
                    isStrictActive = decision.isStrictActive,
                    usedMinutes = decision.usedMinutesToday,
                    limitMinutes = decision.dailyLimitMinutes,
                )
            }
        }
    }

    private fun checkDistractionSection(
        pkg: String,
        snapshots: List<AccessibilityNodeSnapshot>,
        now: Long,
    ) {
        if ((now - lastSectionActionMillis) < 1100L) return
        serviceScope.launch {
            val rules = app.focusRepository.getDistractionRulesSnapshot()
            val enabledKeys = rules.filter { it.isEnabled }.map { it.platformKey }.toSet()
            val match = DistractionDetector.detectDistraction(pkg, snapshots, enabledKeys) ?: return@launch
            val matchedRule = rules.firstOrNull { it.platformKey == match.ruleKey } ?: return@launch

            lastSectionActionMillis = System.currentTimeMillis()
            val appLabel = app.appCatalogHelper.getAppName(pkg)
            app.focusRepository.recordDistractionBlock(match.ruleKey, pkg, appLabel)

            if (matchedRule.actionMode == DistractionRuleEntity.ACTION_SHOW_OVERLAY) {
                launchBlockOverlay(
                    packageName = pkg,
                    appName = match.sectionLabel,
                    reasonTitle = "${match.sectionLabel} Blocked",
                    message = "Short-form video feed paused. Regular educational videos remain available.",
                    isStrictActive = false,
                    usedMinutes = 0,
                    limitMinutes = 0,
                )
            } else {
                // Step back cleanly so the user can stay in regular YouTube / Instagram without Shorts/Reels
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
        }
    }

    private fun launchBlockOverlay(
        packageName: String,
        appName: String,
        reasonTitle: String,
        message: String,
        isStrictActive: Boolean,
        usedMinutes: Int,
        limitMinutes: Int,
    ) {
        val intent = Intent(this, BlockOverlayActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(BlockOverlayActivity.EXTRA_PACKAGE_NAME, packageName)
            putExtra(BlockOverlayActivity.EXTRA_APP_NAME, appName)
            putExtra(BlockOverlayActivity.EXTRA_REASON_TITLE, reasonTitle)
            putExtra(BlockOverlayActivity.EXTRA_MESSAGE, message)
            putExtra(BlockOverlayActivity.EXTRA_STRICT_ACTIVE, isStrictActive)
            putExtra(BlockOverlayActivity.EXTRA_USED_MINUTES, usedMinutes)
            putExtra(BlockOverlayActivity.EXTRA_LIMIT_MINUTES, limitMinutes)
        }
        startActivity(intent)
    }

    private fun collectNodeSnapshots(
        root: AccessibilityNodeInfo,
        maxNodes: Int,
    ): List<AccessibilityNodeSnapshot> {
        val list = ArrayList<AccessibilityNodeSnapshot>(32)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty() && list.size < maxNodes) {
            val node = queue.removeFirst()
            list.add(
                AccessibilityNodeSnapshot(
                    viewIdResourceName = node.viewIdResourceName,
                    text = node.text?.toString(),
                    contentDescription = node.contentDescription?.toString(),
                    isSelected = node.isSelected,
                    isVisibleToUser = node.isVisibleToUser,
                )
            )
            for (i in 0 until node.childCount) {
                val child = node.getChild(i)
                if (child != null) {
                    queue.add(child)
                }
            }
        }
        return list
    }

    override fun onInterrupt() {
        isServiceConnectedFlag = false
    }

    override fun onDestroy() {
        isServiceConnectedFlag = false
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        @Volatile
        var isServiceConnectedFlag: Boolean = false
            private set

        private val SUPPORTED_DISTRACTION_PACKAGES = setOf(
            "com.google.android.youtube",
            "com.instagram.android",
            "com.facebook.katana",
            "com.facebook.lite",
            "com.snapchat.android",
            "com.reddit.frontpage",
        )

        fun isAccessibilityEnabled(context: Context): Boolean {
            if (isServiceConnectedFlag) return true
            val expectedComponent = ComponentName(context, FocusLockAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val componentName = ComponentName.unflattenFromString(splitter.next())
                if (componentName != null && componentName == expectedComponent) {
                    return true
                }
            }
            return false
        }
    }
}
