package com.luxe.companion.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** Issue #24: "Share recordings" did nothing, because the app's locale context is not an activity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class ShareRecordingsTest {
    @Test fun theChooserStartsFromANonActivityContext() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val zip = File(File(app.cacheDir, "share").apply { mkdirs() }, "luxe-recordings-1.zip").apply { writeBytes(byteArrayOf(1)) }
        // The context the app's screens get: a configuration context, not MainActivity.
        val ctx = app.createConfigurationContext(app.resources.configuration)
        shareZip(ctx, zip)
        val started = shadowOf(app).nextStartedActivity
        assertNotNull(started)
        assertEquals(Intent.ACTION_CHOOSER, started.action)
        assertTrue(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        @Suppress("DEPRECATION")
        val send = started.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        val uri = send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!
        assertEquals("content", uri.scheme)
        assertEquals(uri, send.clipData!!.getItemAt(0).uri)
    }
}
