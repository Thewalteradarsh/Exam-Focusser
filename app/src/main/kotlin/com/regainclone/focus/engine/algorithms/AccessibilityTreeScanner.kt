package com.regainclone.focus.engine.algorithms

import android.view.accessibility.AccessibilityNodeInfo

data class ScannableNode(
    val viewId: String?,
    val text: String?,
    val contentDescription: String?,
    val isSelected: Boolean,
    val isFocused: Boolean,
    val childProvider: () -> List<ScannableNode>
)

sealed interface AccessibilityScanFinding {
    data object None : AccessibilityScanFinding
    data class ShortFormDetected(val platformLabel: String) : AccessibilityScanFinding
    data class YoutubeVideoChannelDetected(val channelName: String) : AccessibilityScanFinding
    data class BrowserUrlDetected(val urlText: String) : AccessibilityScanFinding
}

data class ScanCacheEntry(
    val finding: AccessibilityScanFinding,
    val timestampMs: Long
)

/**
 * Depth-Bounded Iterative BFS Scanner (maxDepth = 8, maxVisitedNodes = 60)
 * paired with 120ms debounce throttling and a bounded LRU cache keyed by (packageName, windowSignature).
 */
class AccessibilityTreeScanner(
    private val maxDepth: Int = 8,
    private val maxVisitedNodes: Int = 60,
    private val debounceMs: Long = 280L,
    private val cacheCapacity: Int = 64,
    private val cacheTtlMs: Long = 450L
) {
    private val lruCache = object : LinkedHashMap<String, ScanCacheEntry>(cacheCapacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ScanCacheEntry>?): Boolean {
            return size > cacheCapacity
        }
    }

    private var lastScanTimestampMs: Long = 0L

    @Synchronized
    fun scanIfNotDebounced(
        packageName: String,
        windowSignature: String,
        nowMs: Long = System.currentTimeMillis(),
        checkYoutubeShorts: Boolean,
        checkInstagramReels: Boolean,
        checkSnapchatSpotlight: Boolean,
        checkFacebookReels: Boolean,
        checkYoutubeStudyMode: Boolean,
        isSupportedBrowser: Boolean,
        rootProvider: () -> ScannableNode?
    ): AccessibilityScanFinding? {
        val cacheKey = "$packageName|$windowSignature"
        val cached = lruCache[cacheKey]
        if (cached != null && (nowMs - cached.timestampMs) <= cacheTtlMs) {
            return cached.finding
        }

        if (nowMs - lastScanTimestampMs < debounceMs) {
            return null
        }
        lastScanTimestampMs = nowMs

        val root = rootProvider() ?: return AccessibilityScanFinding.None
        val finding = scanBoundedBfs(
            root = root,
            packageName = packageName,
            checkYoutubeShorts = checkYoutubeShorts,
            checkInstagramReels = checkInstagramReels,
            checkSnapchatSpotlight = checkSnapchatSpotlight,
            checkFacebookReels = checkFacebookReels,
            checkYoutubeStudyMode = checkYoutubeStudyMode,
            isSupportedBrowser = isSupportedBrowser
        )
        lruCache[cacheKey] = ScanCacheEntry(finding, nowMs)
        return finding
    }

    fun scanBoundedBfs(
        root: ScannableNode,
        packageName: String,
        checkYoutubeShorts: Boolean,
        checkInstagramReels: Boolean,
        checkSnapchatSpotlight: Boolean,
        checkFacebookReels: Boolean,
        checkYoutubeStudyMode: Boolean,
        isSupportedBrowser: Boolean
    ): AccessibilityScanFinding {
        data class QueueEntry(val node: ScannableNode, val depth: Int)

        val queue = ArrayDeque<QueueEntry>()
        queue.addLast(QueueEntry(root, 0))
        var visited = 0

        var youtubeWatchDetected = false
        var youtubeChannelCandidate: String? = null
        var browserUrlCandidate: String? = null

        while (queue.isNotEmpty() && visited < maxVisitedNodes) {
            val (node, depth) = queue.removeFirst()
            visited++

            val viewId = node.viewId?.lowercase().orEmpty()
            val text = node.text?.trim().orEmpty()
            val desc = node.contentDescription?.trim().orEmpty()
            val lowerDesc = desc.lowercase()
            val lowerText = text.lowercase()

            when (packageName) {
                "com.google.android.youtube" -> {
                    if (checkYoutubeShorts && (
                            viewId.contains("reel_watch") ||
                                viewId.contains("reel_player") ||
                                viewId.contains("reel_recycler") ||
                                viewId.contains("shorts_video_view") ||
                                (node.isSelected && lowerDesc == "shorts")
                            )
                    ) {
                        return AccessibilityScanFinding.ShortFormDetected("YouTube Shorts")
                    }
                    if (checkYoutubeStudyMode) {
                        if (viewId.contains("watch_player") ||
                            viewId.contains("player_view") ||
                            viewId.contains("video_metadata_layout")
                        ) {
                            youtubeWatchDetected = true
                        }
                        if (youtubeChannelCandidate == null && text.isNotEmpty() && (
                                viewId.endsWith(":id/channel_name") ||
                                    viewId.endsWith(":id/owner_text") ||
                                    viewId.endsWith(":id/byline")
                                )
                        ) {
                            youtubeChannelCandidate = text
                        }
                    }
                }

                "com.instagram.android" -> {
                    if (checkInstagramReels && (
                            viewId.contains("clips_viewer") ||
                                viewId.contains("clips_video_container") ||
                                viewId.contains("reel_viewer") ||
                                (node.isSelected && lowerDesc.contains("reels"))
                            )
                    ) {
                        return AccessibilityScanFinding.ShortFormDetected("Instagram Reels")
                    }
                }

                "com.snapchat.android" -> {
                    if (checkSnapchatSpotlight && (
                            viewId.contains("spotlight") ||
                                (node.isSelected && (lowerText == "spotlight" || lowerDesc.contains("spotlight")))
                            )
                    ) {
                        return AccessibilityScanFinding.ShortFormDetected("Snapchat Spotlight")
                    }
                }

                "com.facebook.katana" -> {
                    if (checkFacebookReels && (
                            viewId.contains("reels_viewer") ||
                                viewId.contains("fb_shorts") ||
                                lowerDesc.contains("reels player")
                            )
                    ) {
                        return AccessibilityScanFinding.ShortFormDetected("Facebook Reels")
                    }
                }
            }

            if (isSupportedBrowser && browserUrlCandidate == null && !node.isFocused && text.isNotEmpty()) {
                val isUrlBarId = viewId.endsWith(":id/url_bar") ||
                    viewId.endsWith(":id/location_bar_edit_text") ||
                    viewId.endsWith(":id/mozac_browser_toolbar_url_view") ||
                    viewId.endsWith(":id/location_bar")
                if (isUrlBarId) {
                    browserUrlCandidate = text
                }
            }

            if (depth < maxDepth) {
                for (child in node.childProvider()) {
                    queue.addLast(QueueEntry(child, depth + 1))
                }
            }
        }

        if (packageName == "com.google.android.youtube" && checkYoutubeStudyMode &&
            youtubeWatchDetected && !youtubeChannelCandidate.isNullOrBlank()
        ) {
            return AccessibilityScanFinding.YoutubeVideoChannelDetected(youtubeChannelCandidate)
        }

        if (isSupportedBrowser && !browserUrlCandidate.isNullOrBlank()) {
            return AccessibilityScanFinding.BrowserUrlDetected(browserUrlCandidate)
        }

        return AccessibilityScanFinding.None
    }

    @Synchronized
    fun clearCache() {
        lruCache.clear()
    }
}

fun AccessibilityNodeInfo.toScannableNode(): ScannableNode {
    return ScannableNode(
        viewId = viewIdResourceName,
        text = text?.toString(),
        contentDescription = contentDescription?.toString(),
        isSelected = isSelected,
        isFocused = isFocused,
        childProvider = {
            val count = childCount
            if (count <= 0) emptyList() else buildList(count) {
                for (i in 0 until count) {
                    getChild(i)?.let { add(it.toScannableNode()) }
                }
            }
        }
    )
}

