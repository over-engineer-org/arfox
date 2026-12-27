/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.gecko

import androidx.core.content.edit
import mozilla.components.lib.crash.handler.CrashHandlerService
import mozilla.components.support.test.robolectric.testContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.utils.Settings
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.RuntimeSettings
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ArfoxGeckoLoggingTest {

    private lateinit var settings: Settings
    private val loggingKey get() = testContext.getString(R.string.pref_key_enable_gecko_logs)
    private val remoteDebuggingKey get() = testContext.getString(R.string.pref_key_remote_debugging)

    @Before
    fun setUp() {
        settings = Settings(testContext)
        clearTestPreferences()
    }

    @After
    fun tearDown() {
        clearTestPreferences()
    }

    @Test
    fun `logging is off by default before preferences are inflated`() {
        assertFalse(settings.preferences.contains(loggingKey))
        assertFalse(settings.enableGeckoLogs)
        assertRuntimeLogging(settings, enabled = false)
    }

    @Test
    fun `explicit logging opt in survives recreation`() {
        settings.enableGeckoLogs = true

        val restored = Settings(testContext)
        assertTrue(restored.enableGeckoLogs)
        assertRuntimeLogging(restored, enabled = true)
    }

    @Test
    fun `turning logging off survives recreation`() {
        settings.enableGeckoLogs = true
        settings.enableGeckoLogs = false

        val restored = Settings(testContext)
        assertTrue(restored.preferences.contains(loggingKey))
        assertFalse(restored.enableGeckoLogs)
        assertRuntimeLogging(restored, enabled = false)
    }

    @Test
    fun `remote debugging does not silently enable logging`() {
        settings.preferences.edit { putBoolean(remoteDebuggingKey, true) }
        val restored = Settings(testContext)

        assertTrue(restored.isRemoteDebuggingEnabled)
        assertFalse(restored.enableGeckoLogs)
        assertRuntimeLogging(restored, enabled = false)
        assertTrue(restored.isRemoteDebuggingEnabled)
    }

    private fun assertRuntimeLogging(settings: Settings, enabled: Boolean) {
        val runtimeSettings =
            GeckoRuntimeSettings.Builder()
                .crashHandler(CrashHandlerService::class.java)
                .remoteDebuggingEnabled(settings.isRemoteDebuggingEnabled)
                .withGeckoLogging(settings)
                .build()

        assertEquals(enabled, runtimeSettings.getConsoleOutputEnabled())

        // Gecko exposes the effective native preferences package-private, with no public getter for debug logging.
        val prefs =
            RuntimeSettings::class.java
                .getDeclaredMethod("getPrefsMap")
                .apply { isAccessible = true }
                .invoke(runtimeSettings) as Map<*, *>

        assertEquals(enabled, prefs["devtools.console.stdout.chrome"])
        assertEquals(enabled, prefs["consoleservice.logcat"])
        assertEquals(if (enabled) "Debug" else "Fatal", prefs["geckoview.logging"])
        assertEquals(settings.isRemoteDebuggingEnabled, runtimeSettings.getRemoteDebuggingEnabled())
        assertEquals(CrashHandlerService::class.java, runtimeSettings.getCrashHandler())
    }

    private fun clearTestPreferences() {
        settings.preferences.edit {
            remove(loggingKey)
            remove(remoteDebuggingKey)
        }
    }
}
