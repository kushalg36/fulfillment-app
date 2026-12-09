package com.fulfillment.app

import com.fulfillment.app.domain.ShortFormContentDetector
import com.fulfillment.app.domain.ShortFormContentDetector.ContentType
import com.fulfillment.app.domain.ShortFormContentDetector.NodeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortFormContentDetectorTest {

    @Test
    fun `detects Instagram Reels via clips_viewer view ID`() {
        val snapshot = NodeSnapshot(
            packageName = "com.instagram.android",
            viewIds = setOf("com.instagram.android:id/clips_viewer_view_pager"),
            contentDescriptions = emptySet(),
            texts = emptySet(),
            selectedLabels = emptySet()
        )
        assertEquals(ContentType.IG_REELS, ShortFormContentDetector.detect(snapshot))
    }

    @Test
    fun `allows Instagram feed posts and DMs`() {
        val feedSnapshot = NodeSnapshot(
            packageName = "com.instagram.android",
            viewIds = setOf("com.instagram.android:id/row_feed_photo_profile"),
            contentDescriptions = setOf("Home"),
            texts = emptySet(),
            selectedLabels = setOf("Home")
        )
        assertEquals(ContentType.NONE, ShortFormContentDetector.detect(feedSnapshot))

        val dmSnapshot = NodeSnapshot(
            packageName = "com.instagram.android",
            viewIds = setOf("com.instagram.android:id/direct_thread_recycler_view"),
            contentDescriptions = emptySet(),
            texts = setOf("Message..."),
            selectedLabels = emptySet()
        )
        assertEquals(ContentType.NONE, ShortFormContentDetector.detect(dmSnapshot))
    }

    @Test
    fun `detects YouTube Shorts while allowing long-form videos`() {
        val shortsSnapshot = NodeSnapshot(
            packageName = "com.google.android.youtube",
            viewIds = setOf("com.google.android.youtube:id/reel_watch_player"),
            contentDescriptions = emptySet(),
            texts = emptySet(),
            selectedLabels = emptySet()
        )
        assertEquals(ContentType.YT_SHORTS, ShortFormContentDetector.detect(shortsSnapshot))

        val longVideoSnapshot = NodeSnapshot(
            packageName = "com.google.android.youtube",
            viewIds = setOf("com.google.android.youtube:id/watch_player", "com.google.android.youtube:id/player_fragment_container"),
            contentDescriptions = emptySet(),
            texts = emptySet(),
            selectedLabels = setOf("Home")
        )
        assertEquals(ContentType.NONE, ShortFormContentDetector.detect(longVideoSnapshot))
    }

    @Test
    fun `detects TikTok unconditionally as short form`() {
        val tiktok = NodeSnapshot(
            packageName = "com.zhiliaoapp.musically",
            viewIds = emptySet(),
            contentDescriptions = emptySet(),
            texts = emptySet(),
            selectedLabels = emptySet()
        )
        assertEquals(ContentType.TIKTOK, ShortFormContentDetector.detect(tiktok))
    }

    @Test
    fun `detects short-form URLs in mobile browsers while allowing normal pages`() {
        val chromeShorts = NodeSnapshot(
            packageName = "com.android.chrome",
            viewIds = setOf("com.android.chrome:id/url_bar"),
            contentDescriptions = emptySet(),
            texts = setOf("m.youtube.com/shorts/abc123"),
            selectedLabels = emptySet(),
            urlTexts = setOf("m.youtube.com/shorts/abc123")
        )
        assertEquals(ContentType.YT_SHORTS, ShortFormContentDetector.detect(chromeShorts))

        val chromeIgReels = NodeSnapshot(
            packageName = "com.android.chrome",
            viewIds = setOf("com.android.chrome:id/url_bar"),
            contentDescriptions = emptySet(),
            texts = setOf("instagram.com/reels/xyz"),
            selectedLabels = emptySet(),
            urlTexts = setOf("instagram.com/reels/xyz")
        )
        assertEquals(ContentType.IG_REELS, ShortFormContentDetector.detect(chromeIgReels))

        val chromeLongYt = NodeSnapshot(
            packageName = "com.android.chrome",
            viewIds = setOf("com.android.chrome:id/url_bar"),
            contentDescriptions = emptySet(),
            texts = setOf("youtube.com/watch?v=dQw4w9WgXcQ"),
            selectedLabels = emptySet(),
            urlTexts = setOf("youtube.com/watch?v=dQw4w9WgXcQ")
        )
        assertEquals(ContentType.NONE, ShortFormContentDetector.detect(chromeLongYt))
    }

    @Test
    fun `detects YouTube Shorts shelf when not in long-form player`() {
        val shelf = NodeSnapshot(
            packageName = "com.google.android.youtube",
            viewIds = setOf("com.google.android.youtube:id/shorts_shelf"),
            contentDescriptions = emptySet(),
            texts = emptySet(),
            selectedLabels = emptySet()
        )
        assertEquals(ContentType.YT_SHORTS, ShortFormContentDetector.detect(shelf))
    }
}
