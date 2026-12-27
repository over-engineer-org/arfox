/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.ui.tabsearch

import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

/**
 * Request that the Android IME not learn private tab search text. Scope the
 * request to this editor only; it is a platform hint, not a guarantee about keyboards.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun ArfoxPrivateTabSearchIme(
    privateMode: Boolean,
    content: @Composable () -> Unit,
) {
    // A different interceptor restarts the active platform text-input session
    // when privacy mode changes. Normal mode passes the original request through.
    val interceptor = remember(privateMode) {
        PlatformTextInputInterceptor { request, nextHandler ->
            nextHandler.startInputMethod(arfoxTabSearchInputRequest(request, privateMode))
        }
    }

    InterceptPlatformTextInput(interceptor = interceptor, content = content)
}

/** Keep the native input connection unchanged and add only the standardized privacy hint. */
internal fun arfoxTabSearchInputRequest(
    request: PlatformTextInputMethodRequest,
    privateMode: Boolean,
): PlatformTextInputMethodRequest =
    if (privateMode) {
        PlatformTextInputMethodRequest { outAttributes ->
            val connection = request.createInputConnection(outAttributes)
            outAttributes.imeOptions = outAttributes.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            connection
        }
    } else {
        request
    }
