package com.sharpenfocus.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Watches which app is in front and, for supported browsers, the address shown in the URL bar.
 * When something on the user's block list shows up, it sends the user home and opens the block screen.
 * It reads no other screen content, stores nothing about what it sees, and sends nothing anywhere.
 */
class BlockerService : AccessibilityService() {

    private val store by lazy { Store(this) }
    private var lastCheck = 0L
    private var lastBlockAt = 0L
    private var browsers: Set<String> = emptySet()
    private var browsersLoadedAt = 0L

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return
        val now = SystemClock.uptimeMillis()
        // Content-changed events arrive in bursts; check at most every 400 ms.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED && now - lastCheck < 400) return
        lastCheck = now
        if (now - lastBlockAt < 1500) return

        val reason = findReason(pkg) ?: return
        lastBlockAt = now
        store.recordBlock()
        if (reason == SHORTS || reason == REELS) {
            // Step back out of the short-video feed only, so the rest of the app stays usable.
            performGlobalAction(GLOBAL_ACTION_BACK)
            android.widget.Toast.makeText(this, "$reason blocked by SharpenFocus", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        // Cover the blocked app with the block screen. Leaving it goes to the home screen, never back to the app.
        startActivity(Intent(this, BlockActivity::class.java)
            .putExtra(BlockActivity.EXTRA_TARGET, reason)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }

    private fun findReason(pkg: String): String? {
        val blocking = store.blocking()

        // 1. Blocked apps.
        if (blocking && pkg in store.apps) return appLabel(pkg)

        // 2. Short-video feeds inside YouTube and Instagram (always on when switched on).
        if (store.blockShorts && pkg == YOUTUBE && hasAnyView(SHORTS_IDS)) return SHORTS
        if (store.blockReels && pkg == INSTAGRAM && hasAnyView(REELS_IDS)) return REELS

        // 3. Websites and keywords in supported browsers.
        URL_BAR_IDS[pkg]?.let { ids ->
            val url = readUrl(ids) ?: return null
            val host = normalizeDomain(url)
            val lower = url.lowercase()
            if (store.adultFilter) {
                if (host != null && ADULT_DOMAINS.any { hostMatches(host, it) }) return "adult content"
                if (ADULT_WORDS.any { lower.contains(it.replace(" ", "")) || lower.contains(it.replace(" ", "+")) || lower.contains(it.replace(" ", "%20")) }) return "adult content"
            }
            if (store.keywords.any { k -> k.isNotBlank() && lower.contains(k.lowercase()) }) return "a blocked keyword"
            if (blocking && host != null) store.sites.firstOrNull { hostMatches(host, it) }?.let { return it }
            return null
        }

        // 4. Browsers SharpenFocus can't read, so the website list can't be dodged by switching browser.
        if (blocking && store.blockOtherBrowsers && pkg in installedBrowsers()) return appLabel(pkg) + " (unsupported browser)"

        // 5. Optional: during nuclear mode, keep the user out of SharpenFocus's own settings pages.
        if (store.settingsGuard && store.nuclear() && pkg in SETTINGS_PKGS && screenMentionsUs()) return "SharpenFocus settings (nuclear mode)"

        return null
    }

    private fun readUrl(ids: List<String>): String? {
        val root = rootInActiveWindow ?: return null
        for (id in ids) {
            val node = root.findAccessibilityNodeInfosByViewId(id).firstOrNull() ?: continue
            if (node.isFocused) return null // the user is still typing in the address bar
            val text = node.text?.toString()
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    private fun hasAnyView(ids: List<String>): Boolean {
        val root = rootInActiveWindow ?: return false
        return ids.any { root.findAccessibilityNodeInfosByViewId(it).isNotEmpty() }
    }

    private fun screenMentionsUs(): Boolean {
        val root = rootInActiveWindow ?: return false
        return root.findAccessibilityNodeInfosByText(getString(R.string.app_name)).isNotEmpty()
    }

    private fun installedBrowsers(): Set<String> {
        val now = SystemClock.uptimeMillis()
        if (now - browsersLoadedAt > 60_000 || browsers.isEmpty()) {
            browsers = browserPackages(this) - URL_BAR_IDS.keys
            browsersLoadedAt = now
        }
        return browsers
    }

    private fun appLabel(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }

    companion object {
        const val SHORTS = "YouTube Shorts"
        const val REELS = "Instagram Reels"
        const val YOUTUBE = "com.google.android.youtube"
        const val INSTAGRAM = "com.instagram.android"
        // View ids seen in current app versions. These apps change ids now and then, so this is best effort.
        val SHORTS_IDS = listOf("$YOUTUBE:id/reel_player_page_container", "$YOUTUBE:id/reel_recycler", "$YOUTUBE:id/reel_watch_player")
        val REELS_IDS = listOf("$INSTAGRAM:id/clips_viewer_view_pager", "$INSTAGRAM:id/clips_viewer_container", "$INSTAGRAM:id/clips_video_container")
        val SETTINGS_PKGS = setOf("com.android.settings", "com.google.android.packageinstaller", "com.android.packageinstaller", "com.samsung.android.packageinstaller")

        val URL_BAR_IDS: Map<String, List<String>> = mapOf(
            "com.android.chrome" to listOf("com.android.chrome:id/url_bar"),
            "com.chrome.beta" to listOf("com.chrome.beta:id/url_bar"),
            "com.brave.browser" to listOf("com.brave.browser:id/url_bar"),
            "com.microsoft.emmx" to listOf("com.microsoft.emmx:id/url_bar"),
            "com.kiwibrowser.browser" to listOf("com.kiwibrowser.browser:id/url_bar"),
            "com.vivaldi.browser" to listOf("com.vivaldi.browser:id/url_bar"),
            "org.mozilla.firefox" to listOf("org.mozilla.firefox:id/mozac_browser_toolbar_url_view", "org.mozilla.firefox:id/url_bar_title"),
            "org.mozilla.focus" to listOf("org.mozilla.focus:id/display_url", "org.mozilla.focus:id/mozac_browser_toolbar_url_view"),
            "com.sec.android.app.sbrowser" to listOf("com.sec.android.app.sbrowser:id/location_bar_edit_text"),
            "com.opera.browser" to listOf("com.opera.browser:id/url_field"),
            "com.opera.mini.native" to listOf("com.opera.mini.native:id/url_field"),
            "com.duckduckgo.mobile.android" to listOf("com.duckduckgo.mobile.android:id/omnibarTextInput"),
            "com.mi.globalbrowser" to listOf("com.mi.globalbrowser:id/url"),
        )

        fun browserPackages(ctx: Context): Set<String> {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
            return ctx.packageManager.queryIntentActivities(intent, android.content.pm.PackageManager.MATCH_ALL)
                .map { it.activityInfo.packageName }.toSet()
        }

        fun isEnabled(ctx: Context): Boolean {
            val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':').apply { setString(enabled) }
            return splitter.any { it.startsWith(ctx.packageName + "/") }
        }
    }
}
