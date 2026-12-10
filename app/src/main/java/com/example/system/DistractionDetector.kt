package com.example.system

import com.example.data.db.DistractionRuleEntity

data class AccessibilityNodeSnapshot(
    val viewIdResourceName: String?,
    val text: String?,
    val contentDescription: String?,
    val isSelected: Boolean,
    val isVisibleToUser: Boolean = true,
)

data class DistractionMatch(
    val ruleKey: String,
    val packageName: String,
    val sectionLabel: String,
)

/**
 * Pure, testable detector for short-form video feeds inside supported social/video apps.
 * Explicitly distinguishes YouTube Shorts from regular educational YouTube videos.
 */
object DistractionDetector {

    fun detectDistraction(
        packageName: String,
        nodes: List<AccessibilityNodeSnapshot>,
        enabledRuleKeys: Set<String>,
    ): DistractionMatch? {
        val visibleNodes = nodes.filter { it.isVisibleToUser }
        if (visibleNodes.isEmpty()) return null

        return when (packageName) {
            "com.google.android.youtube" -> {
                if (!enabledRuleKeys.contains(DistractionRuleEntity.KEY_YOUTUBE_SHORTS)) return null
                if (isYouTubeShortsActive(visibleNodes)) {
                    DistractionMatch(
                        ruleKey = DistractionRuleEntity.KEY_YOUTUBE_SHORTS,
                        packageName = packageName,
                        sectionLabel = "YouTube Shorts",
                    )
                } else null
            }

            "com.instagram.android" -> {
                if (!enabledRuleKeys.contains(DistractionRuleEntity.KEY_INSTAGRAM_REELS)) return null
                if (isInstagramReelsActive(visibleNodes)) {
                    DistractionMatch(
                        ruleKey = DistractionRuleEntity.KEY_INSTAGRAM_REELS,
                        packageName = packageName,
                        sectionLabel = "Instagram Reels",
                    )
                } else null
            }

            "com.facebook.katana", "com.facebook.lite" -> {
                if (!enabledRuleKeys.contains(DistractionRuleEntity.KEY_FACEBOOK_REELS)) return null
                if (isFacebookReelsActive(visibleNodes)) {
                    DistractionMatch(
                        ruleKey = DistractionRuleEntity.KEY_FACEBOOK_REELS,
                        packageName = packageName,
                        sectionLabel = "Facebook Reels",
                    )
                } else null
            }

            "com.snapchat.android" -> {
                if (!enabledRuleKeys.contains(DistractionRuleEntity.KEY_SNAPCHAT_SPOTLIGHT)) return null
                if (isSnapchatSpotlightActive(visibleNodes)) {
                    DistractionMatch(
                        ruleKey = DistractionRuleEntity.KEY_SNAPCHAT_SPOTLIGHT,
                        packageName = packageName,
                        sectionLabel = "Snapchat Spotlight",
                    )
                } else null
            }

            "com.reddit.frontpage" -> {
                if (!enabledRuleKeys.contains(DistractionRuleEntity.KEY_REDDIT_WATCH)) return null
                if (isRedditWatchActive(visibleNodes)) {
                    DistractionMatch(
                        ruleKey = DistractionRuleEntity.KEY_REDDIT_WATCH,
                        packageName = packageName,
                        sectionLabel = "Reddit Watch",
                    )
                } else null
            }

            else -> null
        }
    }

    internal fun isYouTubeShortsActive(nodes: List<AccessibilityNodeSnapshot>): Boolean {
        val shortsViewIds = setOf(
            "reel_watch_fragment_root",
            "reel_recycler",
            "reel_player_page_container",
            "reel_progress_bar",
            "shorts_player_view",
            "reel_watch_player",
        )
        val hasShortsContainer = nodes.any { node ->
            val idTail = node.viewIdResourceName?.substringAfterLast('/')?.lowercase() ?: ""
            idTail in shortsViewIds || idTail.startsWith("reel_watch_")
        }
        if (hasShortsContainer) return true

        // Also check if the bottom Shorts tab itself is actively selected
        val shortsTabSelected = nodes.any { node ->
            val idTail = node.viewIdResourceName?.substringAfterLast('/')?.lowercase() ?: ""
            val desc = node.contentDescription?.trim()?.lowercase() ?: ""
            val txt = node.text?.trim()?.lowercase() ?: ""
            node.isSelected && (
                idTail.contains("shorts") ||
                    desc == "shorts" ||
                    txt == "shorts"
                )
        }
        if (shortsTabSelected) return true

        // Regular educational video watch screen uses watch_player / player_view without Shorts markers
        return false
    }

    internal fun isInstagramReelsActive(nodes: List<AccessibilityNodeSnapshot>): Boolean {
        val reelsIds = setOf(
            "clips_viewer_view_pager",
            "clips_video_container",
            "clips_media_component",
            "clips_viewer_root",
            "reel_viewer_root",
        )
        val hasReelsContainer = nodes.any { node ->
            val idTail = node.viewIdResourceName?.substringAfterLast('/')?.lowercase() ?: ""
            idTail in reelsIds || idTail.startsWith("clips_viewer")
        }
        if (hasReelsContainer) return true

        return nodes.any { node ->
            val idTail = node.viewIdResourceName?.substringAfterLast('/')?.lowercase() ?: ""
            val desc = node.contentDescription?.trim()?.lowercase() ?: ""
            node.isSelected && (idTail.contains("clips_tab") || desc == "reels")
        }
    }

    internal fun isFacebookReelsActive(nodes: List<AccessibilityNodeSnapshot>): Boolean {
        val hasReelsId = nodes.any { node ->
            val idTail = node.viewIdResourceName?.substringAfterLast('/')?.lowercase() ?: ""
            idTail.contains("reels_viewer") || idTail.contains("fb_reels")
        }
        if (hasReelsId) return true

        val hasReelsHeaderAndPlayer = nodes.any {
            val txt = it.text?.trim()?.lowercase() ?: ""
            val desc = it.contentDescription?.trim()?.lowercase() ?: ""
            (txt == "reels" || desc == "reels") && it.isSelected
        }
        return hasReelsHeaderAndPlayer
    }

    internal fun isSnapchatSpotlightActive(nodes: List<AccessibilityNodeSnapshot>): Boolean {
        return nodes.any { node ->
            val idTail = node.viewIdResourceName?.substringAfterLast('/')?.lowercase() ?: ""
            val desc = node.contentDescription?.trim()?.lowercase() ?: ""
            idTail.contains("spotlight") || (node.isSelected && desc.contains("spotlight"))
        }
    }

    internal fun isRedditWatchActive(nodes: List<AccessibilityNodeSnapshot>): Boolean {
        return nodes.any { node ->
            val idTail = node.viewIdResourceName?.substringAfterLast('/')?.lowercase() ?: ""
            val desc = node.contentDescription?.trim()?.lowercase() ?: ""
            idTail.contains("watch_feed") || (node.isSelected && desc == "watch")
        }
    }
}
