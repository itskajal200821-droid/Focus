package com.example

import com.example.data.db.DistractionRuleEntity
import com.example.data.db.StudyScheduleEntity
import com.example.data.repository.FocusRepository
import com.example.system.AccessibilityNodeSnapshot
import com.example.system.DistractionDetector
import com.example.system.FocusTimerService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DistractionLogicTest {

    @Test
    fun youtubeShorts_detected_whileEducationalVideoRemainsUnblocked() {
        val enabled = setOf(
            DistractionRuleEntity.KEY_YOUTUBE_SHORTS,
            DistractionRuleEntity.KEY_INSTAGRAM_REELS,
            DistractionRuleEntity.KEY_FACEBOOK_REELS,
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
            AccessibilityNodeSnapshot("com.google.android.youtube:id/title", "MIT Calculus Lecture", null, false),
            AccessibilityNodeSnapshot("com.google.android.youtube:id/home_tab", "Home", "Home", true),
        )
        val eduMatch = DistractionDetector.detectDistraction("com.google.android.youtube", eduVideoNodes, enabled)
        assertNull("Regular educational YouTube videos must remain accessible", eduMatch)
    }

    @Test
    fun instagramAndFacebookReels_respectEnabledRules() {
        val igReelsNodes = listOf(
            AccessibilityNodeSnapshot("com.instagram.android:id/clips_viewer_view_pager", null, null, false),
        )
        assertNotNull(
            DistractionDetector.detectDistraction(
                "com.instagram.android",
                igReelsNodes,
                setOf(DistractionRuleEntity.KEY_INSTAGRAM_REELS),
            )
        )
        assertNull(
            DistractionDetector.detectDistraction(
                "com.instagram.android",
                igReelsNodes,
                emptySet(),
            )
        )

        val fbReelsNodes = listOf(
            AccessibilityNodeSnapshot("com.facebook.katana:id/fb_reels_container", null, null, false),
        )
        assertNotNull(
            DistractionDetector.detectDistraction(
                "com.facebook.katana",
                fbReelsNodes,
                setOf(DistractionRuleEntity.KEY_FACEBOOK_REELS),
            )
        )
    }

    @Test
    fun studySchedule_evaluatesDayMaskAndOvernightWindows() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 9) // Dec 9, 2026 is Wednesday (dayBit = 2)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 30)
        }
        val wedMorning = StudyScheduleEntity(
            title = "Morning Block",
            startHour = 9,
            startMinute = 0,
            endHour = 12,
            endMinute = 0,
            daysMask = 1 shl 2, // Wednesday
            isEnabled = true,
        )
        assertTrue(FocusRepository.isScheduleActiveNow(wedMorning, cal.timeInMillis))

        val disabled = wedMorning.copy(isEnabled = false)
        assertFalse(FocusRepository.isScheduleActiveNow(disabled, cal.timeInMillis))

        val overnight = StudyScheduleEntity(
            title = "Night Wind-Down",
            startHour = 22,
            startMinute = 0,
            endHour = 6,
            endMinute = 0,
            daysMask = 0b1111111,
            isEnabled = true,
        )
        val lateNight = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 15)
        }
        assertTrue(FocusRepository.isScheduleActiveNow(overnight, lateNight.timeInMillis))
        assertFalse(FocusRepository.isScheduleActiveNow(overnight, cal.timeInMillis))
    }

    @Test
    fun countdownFormatting_formatsMinutesAndHoursCorrectly() {
        assertEquals("25:00", FocusTimerService.formatCountdown(25 * 60))
        assertEquals("1:05:09", FocusTimerService.formatCountdown(3600 + 5 * 60 + 9))
        assertEquals("00:00", FocusTimerService.formatCountdown(-5))
    }
}
