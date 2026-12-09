package com.fulfillment.app.domain

/**
 * Pure-Kotlin classifier for distinguishing short-form "brainrot" feeds (Instagram Reels,
 * YouTube Shorts, TikTok, Facebook Reels, Snapchat Spotlight, Reddit Watch) from productive
 * long-form content (Instagram feed/posts/DMs, YouTube long-form videos).
 *
 * Extracted from AccessibilityService so it can be unit-tested thoroughly on the JVM.
 */
object ShortFormContentDetector {

    enum class ContentType {
        NONE,
        IG_REELS,
        YT_SHORTS,
        TIKTOK,
        FB_REELS,
        SNAP_SPOTLIGHT,
        REDDIT_WATCH
    }

    data class NodeSnapshot(
        val packageName: String,
        val viewIds: Set<String>,
        val contentDescriptions: Set<String>,
        val texts: Set<String>,
        val selectedLabels: Set<String>,
        val urlTexts: Set<String> = emptySet()
    )

    private val BROWSER_PACKAGES = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.brave.browser",
        "com.sec.android.app.sbrowser",
        "org.mozilla.firefox",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.duckduckgo.mobile.android"
    )

    private val IG_REELS_VIEW_ID_HINTS = listOf(
        "clips_viewer_view_pager",
        "clips_video_container",
        "clips_viewer",
        "reel_viewer_root",
        "clips_author_info",
        "clips_ufi",
        "clips_caption",
        "clips_audio",
        "clips_item",
        "clips_tab_icon" // only when selected
    )

    private val IG_SAFE_POST_VIEW_ID_HINTS = listOf(
        "row_feed_photo_profile",
        "feed_tab",
        "direct_thread",
        "direct_inbox"
    )

    private val YT_SHORTS_VIEW_ID_HINTS = listOf(
        "reel_watch_player",
        "reel_recycler",
        "reel_player_page_container",
        "shorts_player",
        "reel_progress_bar",
        "reel_dyn_like_button",
        "reel_dyn_comment_button",
        "reel_channel_bar"
    )

    private val YT_LONG_FORM_VIEW_ID_HINTS = listOf(
        "watch_player",
        "player_fragment_container",
        "next_gen_watch_layout",
        "watch_while_time_bar_view",
        "video_metadata_layout"
    )

    private val FB_REELS_VIEW_ID_HINTS = listOf(
        "reels_viewer",
        "fb_shorts",
        "reels_player",
        "video_reels"
    )

    private val SNAP_SPOTLIGHT_VIEW_ID_HINTS = listOf(
        "spotlight_card",
        "spotlight_player",
        "spotlight_feed",
        "opera_view_pager"
    )

    private val REDDIT_WATCH_VIEW_ID_HINTS = listOf(
        "video_player_pager",
        "watch_feed",
        "short_video_pager"
    )

    fun detect(snapshot: NodeSnapshot): ContentType {
        val pkg = snapshot.packageName
        val loweredIds = snapshot.viewIds.map { it.lowercase() }
        val loweredSelected = snapshot.selectedLabels.map { it.lowercase() }
        val loweredDescs = snapshot.contentDescriptions.map { it.lowercase() }

        if (pkg in BROWSER_PACKAGES) {
            val candidates = (snapshot.urlTexts.ifEmpty { snapshot.texts }).map { it.lowercase() }
            return detectBrowserShortForm(candidates)
        }

        return when (pkg) {
            "com.instagram.android" -> detectInstagramReels(loweredIds, loweredSelected, loweredDescs)
            "com.google.android.youtube" -> detectYouTubeShorts(loweredIds, loweredSelected, loweredDescs)
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> ContentType.TIKTOK
            "com.facebook.katana" -> detectFacebookReels(loweredIds, loweredSelected)
            "com.snapchat.android" -> detectSnapchatSpotlight(loweredIds, loweredSelected)
            "com.reddit.frontpage" -> detectRedditWatch(loweredIds, loweredSelected)
            else -> ContentType.NONE
        }
    }

    private fun detectBrowserShortForm(urlCandidates: List<String>): ContentType {
        for (raw in urlCandidates) {
            val url = raw.trim()
            if (url.isEmpty()) continue
            when {
                url.contains("youtube.com/shorts") || url.contains("youtu.be/shorts") ->
                    return ContentType.YT_SHORTS
                url.contains("instagram.com/reels") || url.contains("instagram.com/reel/") ->
                    return ContentType.IG_REELS
                url.contains("tiktok.com/") ->
                    return ContentType.TIKTOK
                url.contains("facebook.com/reel") || url.contains("fb.watch/") ->
                    return ContentType.FB_REELS
            }
        }
        return ContentType.NONE
    }

    private fun detectInstagramReels(
        viewIds: List<String>,
        selectedLabels: List<String>,
        descs: List<String>
    ): ContentType {
        // Active full-screen Reels player IDs take highest precedence
        val hasReelsPlayerId = viewIds.any { id ->
            id.contains("clips_viewer") ||
                id.contains("clips_video_container") ||
                id.contains("clips_ufi") ||
                id.contains("clips_caption") ||
                id.contains("clips_item") ||
                id.contains("reel_viewer_root")
        }
        if (hasReelsPlayerId) return ContentType.IG_REELS

        // Check if Reels bottom tab is actively selected
        val reelsTabSelected = selectedLabels.any { it == "reels" || it.contains("reels tab") }
        if (reelsTabSelected) return ContentType.IG_REELS

        // Guard: if clearly in DM thread or normal feed post without clips viewer, allow it
        val isFeedOrDm = viewIds.any { id ->
            IG_SAFE_POST_VIEW_ID_HINTS.any { hint -> id.contains(hint) }
        }
        if (isFeedOrDm) return ContentType.NONE

        // Fallback: Reels audio/remix indicators visible on screen
        val hasReelsUiCue = descs.any {
            it.contains("original audio") || it.contains("remix this reel")
        }
        return if (hasReelsUiCue) ContentType.IG_REELS else ContentType.NONE
    }

    private fun detectYouTubeShorts(
        viewIds: List<String>,
        selectedLabels: List<String>,
        descs: List<String>
    ): ContentType {
        val hasShortsPlayer = viewIds.any { id ->
            YT_SHORTS_VIEW_ID_HINTS.any { hint -> id.contains(hint) }
        }
        if (hasShortsPlayer) return ContentType.YT_SHORTS

        val shortsTabSelected = selectedLabels.any { it == "shorts" || it.contains("shorts") }
        if (shortsTabSelected) return ContentType.YT_SHORTS

        // If user is watching a standard long-form video, explicitly allow it
        val isLongFormPlayer = viewIds.any { id ->
            YT_LONG_FORM_VIEW_ID_HINTS.any { hint -> id.contains(hint) }
        }
        if (isLongFormPlayer) return ContentType.NONE

        val hasShortsAction = descs.any {
            it.contains("remix this short") ||
                it.contains("dislike this short") ||
                it.contains("like this short") ||
                it.contains("shorts_player")
        }
        if (hasShortsAction) return ContentType.YT_SHORTS

        // Shorts shelf visible while actively interacting with Shorts cards (without long-form player)
        val hasShortsShelf = viewIds.any { it.contains("shorts_shelf") || it.contains("reel_shelf") }
        return if (hasShortsShelf) ContentType.YT_SHORTS else ContentType.NONE
    }

    private fun detectFacebookReels(
        viewIds: List<String>,
        selectedLabels: List<String>
    ): ContentType {
        val hasReelsView = viewIds.any { id ->
            FB_REELS_VIEW_ID_HINTS.any { hint -> id.contains(hint) }
        }
        val reelsSelected = selectedLabels.any { it.contains("reels") }
        return if (hasReelsView || reelsSelected) ContentType.FB_REELS else ContentType.NONE
    }

    private fun detectSnapchatSpotlight(
        viewIds: List<String>,
        selectedLabels: List<String>
    ): ContentType {
        val hasSpotlightView = viewIds.any { id ->
            SNAP_SPOTLIGHT_VIEW_ID_HINTS.any { hint -> id.contains(hint) }
        }
        val spotlightSelected = selectedLabels.any { it.contains("spotlight") }
        return if (hasSpotlightView || spotlightSelected) ContentType.SNAP_SPOTLIGHT else ContentType.NONE
    }

    private fun detectRedditWatch(
        viewIds: List<String>,
        selectedLabels: List<String>
    ): ContentType {
        val hasWatchView = viewIds.any { id ->
            REDDIT_WATCH_VIEW_ID_HINTS.any { hint -> id.contains(hint) }
        }
        val watchSelected = selectedLabels.any { it == "watch" }
        return if (hasWatchView || watchSelected) ContentType.REDDIT_WATCH else ContentType.NONE
    }

    fun labelFor(type: ContentType): String = when (type) {
        ContentType.NONE -> ""
        ContentType.IG_REELS -> "Instagram Reels"
        ContentType.YT_SHORTS -> "YouTube Shorts"
        ContentType.TIKTOK -> "TikTok"
        ContentType.FB_REELS -> "Facebook Reels"
        ContentType.SNAP_SPOTLIGHT -> "Snapchat Spotlight"
        ContentType.REDDIT_WATCH -> "Reddit Watch"
    }
}
