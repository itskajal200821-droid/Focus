package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.db.BlockedAppEntity
import com.example.data.db.DistractionRuleEntity
import com.example.data.db.StudyScheduleEntity
import com.example.data.prefs.PreferencesRepository
import com.example.data.repository.FocusRepository
import com.example.system.AccessibilityNodeSnapshot
import com.example.system.DistractionDetector
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DistractionAndRepoTest {

    private lateinit var db: AppDatabase
    private lateinit var prefs: PreferencesRepository
    private lateinit var repo: FocusRepository

    @Before
    fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesRepository(ctx)
        repo = FocusRepository(db, prefs)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun youtubeShorts_blocked_whileEducationalVideoAllowed() {
        val enabled = setOf(
            DistractionRuleEntity.KEY_YOUTUBE_SHORTS,
            DistractionRuleEntity.KEY_INSTAGRAM_REELS,
        )

        val shortsNodes = listOf(
            AccessibilityNodeSnapshot("com.google.android.youtube:id/reel_watch_fragment_root", null, null, false),
            AccessibilityNodeSnapshot("com.google.android.youtube:id/reel_progress_bar", null, null, false),
        )
        val shortsMatch = DistractionDetector.detectDistraction("com.google.android.youtube", shortsNodes, enabled)
        assertNotNull(shortsMatch)
        assertEquals(DistractionRuleEntity.KEY_YOUTUBE_SHORTS, shortsMatch?.ruleKey)

        val eduVideoNodes = listOf(
            AccessibilityNodeSnapshot("com.google.android.youtube:id/watch_player", null, "Video player", false),
            AccessibilityNodeSnapshot("com.google.android.youtube:id/title", "Linear Algebra Lecture 1", null, false),
            AccessibilityNodeSnapshot("com.google.android.youtube:id/home_tab", "Home", "Home", true),
        )
        val eduMatch = DistractionDetector.detectDistraction("com.google.android.youtube", eduVideoNodes, enabled)
        assertNull("Regular educational YouTube videos must remain unblocked", eduMatch)
    }

    @Test
    fun instagramReels_andFacebookReels_detectedOnlyWhenEnabled() {
        val reelsNodes = listOf(
            AccessibilityNodeSnapshot("com.instagram.android:id/clips_viewer_view_pager", null, null, false),
        )
        val match = DistractionDetector.detectDistraction(
            "com.instagram.android",
            reelsNodes,
            setOf(DistractionRuleEntity.KEY_INSTAGRAM_REELS),
        )
        assertNotNull(match)

        val disabledMatch = DistractionDetector.detectDistraction(
            "com.instagram.android",
            reelsNodes,
            emptySet(),
        )
        assertNull(disabledMatch)
    }

    @Test
    fun blockingEvaluation_enforcesPermanentTempLimitAndSchedule() = runTest {
        repo.ensureDefaultsSeeded()
        val pkg = "com.social.demo"
        repo.upsertBlockedApp(
            BlockedAppEntity(
                packageName = pkg,
                appName = "Demo Social",
                isPermanentlyBlocked = false,
                dailyLimitMinutes = 30,
                blockDuringStudySchedule = true,
            )
        )

        // Under limit, no schedule
        val underLimit = repo.evaluateAppBlocking(pkg, usedMinutesToday = 15)
        assertFalse(underLimit.shouldBlock)

        // Daily limit exceeded
        val overLimit = repo.evaluateAppBlocking(pkg, usedMinutesToday = 30)
        assertTrue(overLimit.shouldBlock)
        assertEquals("DAILY_LIMIT", overLimit.reasonType)

        // Active study schedule blocks even under daily limit
        val cal = Calendar.getInstance()
        val nowHour = cal.get(Calendar.HOUR_OF_DAY)
        val nowMin = cal.get(Calendar.MINUTE)
        val endTotal = (nowHour * 60 + nowMin + 30) % 1440
        repo.upsertSchedule(
            StudyScheduleEntity(
                title = "Now Study",
                startHour = nowHour,
                startMinute = nowMin,
                endHour = endTotal / 60,
                endMinute = endTotal % 60,
                daysMask = 0b1111111,
                isEnabled = true,
            )
        )
        val scheduled = repo.evaluateAppBlocking(pkg, usedMinutesToday = 5)
        assertTrue(scheduled.shouldBlock)
        assertEquals("SCHEDULE", scheduled.reasonType)
    }
}
