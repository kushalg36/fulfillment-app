package com.fulfillment.app.domain

/**
 * Tracks vertical swipe-ups in Reels / Shorts / TikTok feeds with debouncing so
 * one fling / page change equals one counted swipe-up.
 */
class SwipeCounterTracker(
    private val debounceWindowMs: Long = 650L
) {
    private var lastSwipeTimestampMs: Long = 0L
    private var lastScrollY: Int = -1
    private var lastFromIndex: Int = -1
    private var lastToIndex: Int = -1
    private var lastPackageName: String = ""

    fun onScrollEvent(
        packageName: String,
        contentType: ShortFormContentDetector.ContentType,
        scrollY: Int,
        fromIndex: Int,
        toIndex: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (contentType == ShortFormContentDetector.ContentType.NONE) {
            resetIfAppChanged(packageName)
            return false
        }

        if (packageName != lastPackageName) {
            lastPackageName = packageName
            lastScrollY = scrollY
            lastFromIndex = fromIndex
            lastToIndex = toIndex
            return false
        }

        val movedForwardByFromIndex = fromIndex >= 0 && lastFromIndex >= 0 && fromIndex > lastFromIndex
        val movedForwardByToIndex = toIndex >= 0 && lastToIndex >= 0 && toIndex > lastToIndex
        val movedForwardByScroll = scrollY > 0 && lastScrollY >= 0 && (scrollY - lastScrollY) > 150
        val validPageProgress = (fromIndex >= 0 && toIndex > fromIndex && lastFromIndex == -1)

        lastScrollY = if (scrollY >= 0) scrollY else lastScrollY
        lastFromIndex = if (fromIndex >= 0) fromIndex else lastFromIndex
        lastToIndex = if (toIndex >= 0) toIndex else lastToIndex

        if (!(movedForwardByFromIndex || movedForwardByToIndex || movedForwardByScroll || validPageProgress)) {
            return false
        }

        if (nowMs - lastSwipeTimestampMs < debounceWindowMs) {
            return false
        }

        lastSwipeTimestampMs = nowMs
        return true
    }

    fun reset() {
        lastSwipeTimestampMs = 0L
        lastScrollY = -1
        lastFromIndex = -1
        lastToIndex = -1
        lastPackageName = ""
    }

    private fun resetIfAppChanged(packageName: String) {
        if (packageName != lastPackageName) {
            reset()
        }
    }
}
