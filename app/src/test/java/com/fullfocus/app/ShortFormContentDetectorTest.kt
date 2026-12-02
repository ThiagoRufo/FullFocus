package com.fullfocus.app

import com.fullfocus.app.domain.AccessibilityNodeSnapshot
import com.fullfocus.app.domain.ShortFormContentDetector
import com.fullfocus.app.model.ShortFormBlockConfig
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortFormContentDetectorTest {

    @Test
    fun blocksInstagramReelsWhileKeepingDirectMessagesAllowed() {
        val config = ShortFormBlockConfig(blockInstagramReels = true, blockInstagramExplore = true)

        val reelsTree = listOf(
            AccessibilityNodeSnapshot(viewIdResourceName = "com.instagram.android:id/clips_viewer_view_pager"),
            AccessibilityNodeSnapshot(contentDescription = "Reels", isSelected = true)
        )
        val reelsMatch = ShortFormContentDetector.detect(ShortFormContentDetector.PKG_INSTAGRAM, reelsTree, config)
        assertNotNull(reelsMatch)
        assertTrue(reelsMatch!!.featureTitle.contains("Reels"))

        val dmTree = listOf(
            AccessibilityNodeSnapshot(viewIdResourceName = "com.instagram.android:id/direct_inbox_list"),
            AccessibilityNodeSnapshot(viewIdResourceName = "com.instagram.android:id/row_thread_composer"),
            // Even if a Reels preview thumbnail appears inside a DM chat, DMs must stay unlocked!
            AccessibilityNodeSnapshot(viewIdResourceName = "com.instagram.android:id/clips_viewer_preview")
        )
        val dmMatch = ShortFormContentDetector.detect(ShortFormContentDetector.PKG_INSTAGRAM, dmTree, config)
        assertNull("Instagram Direct Messages must never be blocked by surgical Reels blocker", dmMatch)
    }

    @Test
    fun blocksYouTubeShortsWhileKeepingNormalVideosAllowed() {
        val config = ShortFormBlockConfig(blockYouTubeShorts = true)

        val shortsTree = listOf(
            AccessibilityNodeSnapshot(viewIdResourceName = "com.google.android.youtube:id/reel_watch_player")
        )
        val shortsMatch = ShortFormContentDetector.detect(ShortFormContentDetector.PKG_YOUTUBE, shortsTree, config)
        assertNotNull(shortsMatch)
        assertTrue(shortsMatch!!.featureTitle.contains("Shorts"))

        val normalVideoTree = listOf(
            AccessibilityNodeSnapshot(viewIdResourceName = "com.google.android.youtube:id/watch_player"),
            AccessibilityNodeSnapshot(contentDescription = "Shorts", isSelected = false)
        )
        val normalMatch = ShortFormContentDetector.detect(ShortFormContentDetector.PKG_YOUTUBE, normalVideoTree, config)
        assertNull("Normal YouTube videos and search should remain allowed", normalMatch)
    }

    @Test
    fun respectsDisabledToggles() {
        val disabled = ShortFormBlockConfig(
            blockInstagramReels = false,
            blockInstagramExplore = false,
            blockYouTubeShorts = false,
            blockFacebookReels = false,
            blockTikTokFeed = false
        )
        val shortsTree = listOf(
            AccessibilityNodeSnapshot(viewIdResourceName = "com.google.android.youtube:id/reel_watch_player")
        )
        assertNull(ShortFormContentDetector.detect(ShortFormContentDetector.PKG_YOUTUBE, shortsTree, disabled))
    }
}
