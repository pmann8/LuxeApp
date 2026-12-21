package com.luxe.companion.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.luxe.companion.R

/**
 * Optional voluntary tip link ("Buy me a bag of coffee").
 *
 * Change [URL] here to point to your live Ko-fi, Buy Me a Coffee, GitHub Sponsors, or PayPal.me page,
 * then run `./gradlew testDebugUnitTest -Pwebdata` so the web app picks up the exact same link.
 * Set [URL] to "" to hide all support entry points on both Android and Web.
 */
object Support {
    const val URL: String = "https://ko-fi.com/davidmarinangeli"
    const val NUDGE_KEY: String = "support.nudge"
    const val MILESTONE_BALANCED: Int = 3

    fun isValidUrl(url: String): Boolean =
        url.startsWith("https://") || url.startsWith("http://")

    val enabled: Boolean get() = isValidUrl(URL)

    /**
     * Show the gentle milestone pill on Coach Verdict once the user has reached at least
     * [MILESTONE_BALANCED] balanced shots, until dismissed or opened once.
     */
    fun shouldShowMilestone(balancedCount: Int, settings: Map<String, String>, url: String = URL): Boolean =
        isValidUrl(url) && balancedCount >= MILESTONE_BALANCED && settings[NUDGE_KEY] != "dismissed"

    /**
     * Opens [url] in the system browser. [ctx] may be the locale-wrapped context from
     * createConfigurationContext (not an Activity), so [Intent.FLAG_ACTIVITY_NEW_TASK] is always set.
     */
    fun openInBrowser(ctx: Context, url: String = URL): Boolean {
        if (!isValidUrl(url)) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            ctx.startActivity(intent)
            true
        }.getOrElse {
            Toast.makeText(ctx, ctx.getString(R.string.support_open_failed), Toast.LENGTH_SHORT).show()
            false
        }
    }
}
