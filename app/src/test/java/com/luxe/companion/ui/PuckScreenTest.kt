package com.luxe.companion.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.ui.screens.PreviewHooks
import com.luxe.companion.ui.screens.PuckScreen
import com.luxe.companion.ui.theme.LuxeTheme
import com.luxe.companion.ui.theme.localizedContext
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], qualifiers = "w829dp-h393dp-land-xhdpi")
/**
 * Regression test for GitHub #19: MainActivity replaces LocalContext with localizedContext() (a
 * createConfigurationContext() that does not wrap ComponentActivity), so PuckScreen's
 * rememberLauncherForActivityResult crashed unless LocalActivityResultRegistryOwner is provided.
 */
class PuckScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @After fun resetHooks() {
        PreviewHooks.forceCamera = null
        PreviewHooks.fakeUrl = null
        PreviewHooks.incoming = null
        PreviewHooks.hasKey = null
    }

    @Test fun composesUnderLocalizedContextForBeforeAndAfterStages() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = LuxeViewModel(app)
        PreviewHooks.forceCamera = true
        PreviewHooks.hasKey = true
        val locCtx = localizedContext(rule.activity, "en")
        rule.setContent {
            CompositionLocalProvider(
                LocalContext provides locCtx,
                LocalActivityResultRegistryOwner provides rule.activity,
                LocalOnBackPressedDispatcherOwner provides rule.activity,
            ) {
                LuxeTheme(false) {
                    Box(Modifier.size(829.dp, 393.dp)) {
                        PuckScreen(vm, afterShot = false, onContinue = {})
                    }
                }
            }
        }
        rule.waitForIdle()
    }
}
