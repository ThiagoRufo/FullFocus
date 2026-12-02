package com.fullfocus.app.domain

import com.fullfocus.app.model.ShortFormBlockConfig

/**
 * Lightweight node snapshot extracted from AccessibilityNodeInfo for pure, unit-testable
 * surgical detection of addictive short-form feeds (Reels, Shorts, Explore) without
 * blocking DMs, Search, or regular long-form content.
 */
data class AccessibilityNodeSnapshot(
    val viewIdResourceName: String? = null,
    val contentDescription: String? = null,
    val text: String? = null,
    val isSelected: Boolean = false
)

data class SurgicalBlockMatch(
    val featureTitle: String,
    val featureSubtitle: String,
    val packageName: String
)

object ShortFormContentDetector {

    const val PKG_INSTAGRAM = "com.instagram.android"
    const val PKG_YOUTUBE = "com.google.android.youtube"
    const val PKG_FACEBOOK = "com.facebook.katana"
    const val PKG_TIKTOK_GLOBAL = "com.zhiliaoapp.musically"
    const val PKG_TIKTOK_ALT = "com.ss.android.ugc.trill"

    val watchedPackages = setOf(
        PKG_INSTAGRAM,
        PKG_YOUTUBE,
        PKG_FACEBOOK,
        PKG_TIKTOK_GLOBAL,
        PKG_TIKTOK_ALT
    )

    private val instagramReelsViewIdTokens = listOf(
        "clips_viewer",
        "clips_video_container",
        "clips_tab_container",
        "reel_viewer_root",
        "clips_media_component"
    )

    private val instagramDmSafeTokens = listOf(
        "direct_inbox",
        "thread_fragment",
        "message_list",
        "row_thread_composer",
        "direct_thread"
    )

    private val instagramExploreViewIdTokens = listOf(
        "explore_grid",
        "search_grid",
        "discovery_surface",
        "explore_scroll_view"
    )

    private val youtubeShortsViewIdTokens = listOf(
        "reel_recycler",
        "reel_watch_player",
        "reel_player_page_container",
        "shorts_player",
        "reel_progress_bar"
    )

    private val facebookReelsViewIdTokens = listOf(
        "reels_viewer",
        "fb_shorts_viewer",
        "short_form_video_player"
    )

    fun shouldInspectPackage(packageName: String, config: ShortFormBlockConfig): Boolean {
        if (!config.anyEnabled) return false
        return when (packageName) {
            PKG_INSTAGRAM -> config.blockInstagramReels || config.blockInstagramExplore
            PKG_YOUTUBE -> config.blockYouTubeShorts
            PKG_FACEBOOK -> config.blockFacebookReels
            PKG_TIKTOK_GLOBAL, PKG_TIKTOK_ALT -> config.blockTikTokFeed
            else -> false
        }
    }

    fun detect(
        packageName: String,
        nodes: List<AccessibilityNodeSnapshot>,
        config: ShortFormBlockConfig
    ): SurgicalBlockMatch? {
        if (!shouldInspectPackage(packageName, config)) return null

        return when (packageName) {
            PKG_INSTAGRAM -> detectInstagram(nodes, config)
            PKG_YOUTUBE -> detectYouTube(nodes, config)
            PKG_FACEBOOK -> detectFacebook(nodes, config)
            PKG_TIKTOK_GLOBAL, PKG_TIKTOK_ALT -> {
                if (config.blockTikTokFeed) {
                    SurgicalBlockMatch(
                        featureTitle = "Feed de Vídeos Curtos Bloqueado",
                        featureSubtitle = "O bloqueio cirúrgico de vídeos curtos está ativo para o TikTok.",
                        packageName = packageName
                    )
                } else null
            }
            else -> null
        }
    }

    private fun detectInstagram(
        nodes: List<AccessibilityNodeSnapshot>,
        config: ShortFormBlockConfig
    ): SurgicalBlockMatch? {
        // Explicit safety guard: NEVER block Direct Messages / Inbox
        val isInsideDirectMessages = nodes.any { node ->
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            instagramDmSafeTokens.any { token -> id.contains(token) }
        }
        if (isInsideDirectMessages) return null

        if (config.blockInstagramReels) {
            val onReels = nodes.any { node ->
                val id = node.viewIdResourceName?.lowercase().orEmpty()
                val desc = node.contentDescription?.lowercase().orEmpty()
                val txt = node.text?.lowercase().orEmpty()
                val matchesPlayerId = instagramReelsViewIdTokens.any { id.contains(it) }
                val matchesSelectedTab = node.isSelected && (
                    id.contains("clips_tab") ||
                        desc == "reels" ||
                        txt == "reels"
                    )
                matchesPlayerId || matchesSelectedTab
            }
            if (onReels) {
                return SurgicalBlockMatch(
                    featureTitle = "Instagram Reels Bloqueado",
                    featureSubtitle = "A aba Reels foi bloqueada cirurgicamente. Suas mensagens (DMs) e busca continuam liberadas.",
                    packageName = PKG_INSTAGRAM
                )
            }
        }

        if (config.blockInstagramExplore) {
            val onExplore = nodes.any { node ->
                val id = node.viewIdResourceName?.lowercase().orEmpty()
                val desc = node.contentDescription?.lowercase().orEmpty()
                val matchesExploreId = instagramExploreViewIdTokens.any { id.contains(it) }
                val matchesSelectedExploreTab = node.isSelected && (
                    id.contains("search_tab") ||
                        desc.contains("explorar") ||
                        desc.contains("explore")
                    )
                matchesExploreId || matchesSelectedExploreTab
            }
            if (onExplore) {
                return SurgicalBlockMatch(
                    featureTitle = "Instagram Explorar Bloqueado",
                    featureSubtitle = "A aba Explorar foi bloqueada para evitar rolagem infinita. Suas DMs continuam liberadas.",
                    packageName = PKG_INSTAGRAM
                )
            }
        }

        return null
    }

    private fun detectYouTube(
        nodes: List<AccessibilityNodeSnapshot>,
        config: ShortFormBlockConfig
    ): SurgicalBlockMatch? {
        if (!config.blockYouTubeShorts) return null

        val onShorts = nodes.any { node ->
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            val desc = node.contentDescription?.lowercase().orEmpty()
            val txt = node.text?.lowercase().orEmpty()
            val matchesPlayer = youtubeShortsViewIdTokens.any { id.contains(it) }
            val matchesSelectedShortsTab = node.isSelected && (desc == "shorts" || txt == "shorts")
            matchesPlayer || matchesSelectedShortsTab
        }

        return if (onShorts) {
            SurgicalBlockMatch(
                featureTitle = "YouTube Shorts Bloqueado",
                featureSubtitle = "Os vídeos curtos foram bloqueados. Vídeos normais, aulas e busca continuam liberados.",
                packageName = PKG_YOUTUBE
            )
        } else null
    }

    private fun detectFacebook(
        nodes: List<AccessibilityNodeSnapshot>,
        config: ShortFormBlockConfig
    ): SurgicalBlockMatch? {
        if (!config.blockFacebookReels) return null

        val onReels = nodes.any { node ->
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            val desc = node.contentDescription?.lowercase().orEmpty()
            facebookReelsViewIdTokens.any { id.contains(it) } || (node.isSelected && desc == "reels")
        }

        return if (onReels) {
            SurgicalBlockMatch(
                featureTitle = "Facebook Reels Bloqueado",
                featureSubtitle = "Vídeos curtos no Facebook foram bloqueados para preservar sua atenção.",
                packageName = PKG_FACEBOOK
            )
        } else null
    }
}
