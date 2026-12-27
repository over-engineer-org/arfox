/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.ui.tabsearch

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ArfoxPrivateTabSearchImeTest {
    private val connection = mockk<InputConnection>(relaxed = true)
    private val originalFlags = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_FULLSCREEN
    private val nativeRequest = PlatformTextInputMethodRequest { attributes ->
        attributes.imeOptions = originalFlags
        attributes.inputType = InputType.TYPE_CLASS_TEXT
        attributes.privateImeOptions = "fixture-ime-option"
        connection
    }

    @Test
    fun privateSearchAddsNoPersonalizedLearningAfterNativeInitialization() {
        val info = EditorInfo()
        val wrapped = arfoxTabSearchInputRequest(nativeRequest, privateMode = true)

        assertSame(connection, wrapped.createInputConnection(info))
        assertEquals(originalFlags or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING, info.imeOptions)
        assertEquals(InputType.TYPE_CLASS_TEXT, info.inputType)
        assertEquals("fixture-ime-option", info.privateImeOptions)
    }

    @Test
    fun normalSearchReceivesOriginalRequestAfterPrivateSearch() {
        val privateInfo = EditorInfo()
        arfoxTabSearchInputRequest(nativeRequest, privateMode = true).createInputConnection(privateInfo)
        val normalInfo = EditorInfo()
        val normalRequest = arfoxTabSearchInputRequest(nativeRequest, privateMode = false)

        assertSame(nativeRequest, normalRequest)
        assertSame(connection, normalRequest.createInputConnection(normalInfo))
        assertEquals(originalFlags, normalInfo.imeOptions)
    }
}
