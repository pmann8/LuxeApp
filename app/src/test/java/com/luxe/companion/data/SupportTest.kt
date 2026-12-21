package com.luxe.companion.data

import android.content.Intent
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class SupportTest {
    @Test fun validatesHttpAndHttpsUrlsOnly() {
        assertTrue(Support.isValidUrl("https://ko-fi.com/davidmarinangeli"))
        assertTrue(Support.isValidUrl("http://example.com/tip"))
        assertFalse(Support.isValidUrl(""))
        assertFalse(Support.isValidUrl("   "))
        assertFalse(Support.isValidUrl("javascript:alert(1)"))
    }

    @Test fun openInBrowserWorksFromNonActivityLocaleContext() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val cfg = Configuration(app.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        val nonActivity = app.createConfigurationContext(cfg)

        val ok = Support.openInBrowser(nonActivity, "https://ko-fi.com/davidmarinangeli")
        assertTrue(ok)

        val started = shadowOf(app).nextStartedActivity
        assertNotNull(started)
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals("https://ko-fi.com/davidmarinangeli", started.dataString)
        assertTrue((started.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    }

    @Test fun openInBrowserRejectsBlankUrl() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        assertFalse(Support.openInBrowser(app, ""))
    }

    @Test fun milestoneShowsAtThreeBalancedShotsUntilDismissed() {
        val url = "https://ko-fi.com/davidmarinangeli"
        assertFalse(Support.shouldShowMilestone(2, emptyMap(), url))
        assertTrue(Support.shouldShowMilestone(3, emptyMap(), url))
        assertTrue(Support.shouldShowMilestone(8, emptyMap(), url))
        assertFalse(Support.shouldShowMilestone(3, mapOf(Support.NUDGE_KEY to "dismissed"), url))
        assertFalse(Support.shouldShowMilestone(5, emptyMap(), ""))
    }
}
