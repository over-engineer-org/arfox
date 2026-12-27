/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.compose

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import mozilla.components.browser.icons.BrowserIcons
import mozilla.components.browser.icons.Icon
import mozilla.components.browser.icons.IconRequest
import mozilla.components.browser.icons.compose.IconLoaderState
import mozilla.components.browser.icons.generator.IconGenerator
import mozilla.components.concept.fetch.Client
import mozilla.components.concept.fetch.Request
import mozilla.components.concept.fetch.Response
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ArfoxFaviconCompositionLoadTest {
    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `cache miss recompositions start only one owned load`() {
        val dispatcher = StandardTestDispatcher()
        val requests = mutableListOf<IconRequest>()
        val icons = createIcons(dispatcher, requests)
        val url = "https://same-request.invalid"
        var epoch by mutableIntStateOf(0)

        composeTestRule.setContent {
            // Capture a changing value in the supplied content so LoadableImage cannot skip
            // these invocations even though the IconRequest remains equal.
            val renderedEpoch = epoch
            icons.LoadableImage(url) {
                BasicText("$renderedEpoch:${state.value is IconLoaderState.Icon}")
            }
        }

        composeTestRule.onNodeWithText("0:false").assertExists()
        repeat(4) { index ->
            composeTestRule.runOnIdle { epoch = index + 1 }
            composeTestRule.onNodeWithText("${index + 1}:false").assertExists()
        }
        // All worker requests have deliberately been held until after the recompositions.
        dispatcher.scheduler.runCurrent()
        composeTestRule.onNodeWithText("4:true").assertExists()
        dispatcher.scheduler.runCurrent()

        assertEquals(listOf(IconRequest(url = url)), requests)
    }

    @Test
    fun `private request change cancels an obsolete queued public load`() {
        val dispatcher = StandardTestDispatcher()
        val requests = mutableListOf<IconRequest>()
        val icons = createIcons(dispatcher, requests)
        val url = "https://private-transition.invalid"
        var privateMode by mutableStateOf(false)

        composeTestRule.setContent {
            val currentMode = privateMode
            icons.LoadableImage(url = url, isPrivate = currentMode) {
                BasicText("$currentMode:${state.value is IconLoaderState.Icon}")
            }
        }

        composeTestRule.onNodeWithText("false:false").assertExists()
        composeTestRule.runOnIdle { privateMode = true }
        composeTestRule.onNodeWithText("true:false").assertExists()
        dispatcher.scheduler.runCurrent()
        composeTestRule.onNodeWithText("true:true").assertExists()
        dispatcher.scheduler.runCurrent()

        assertEquals(listOf(IconRequest(url = url, isPrivate = true)), requests)
    }

    @Test
    fun `disposal cancels pending work and replacement owner reloads the same URL`() {
        val dispatcher = StandardTestDispatcher()
        val firstRequests = mutableListOf<IconRequest>()
        val secondRequests = mutableListOf<IconRequest>()
        val first = createIcons(dispatcher, firstRequests)
        val second = createIcons(dispatcher, secondRequests)
        val url = "https://owner-change.invalid"
        var visible by mutableStateOf(true)
        var owner by mutableStateOf(first)

        composeTestRule.setContent {
            if (visible) {
                owner.LoadableImage(url) {
                    BasicText(if (state.value is IconLoaderState.Icon) "loaded" else "loading")
                }
            } else {
                BasicText("hidden")
            }
        }

        composeTestRule.onNodeWithText("loading").assertExists()
        composeTestRule.runOnIdle { visible = false }
        composeTestRule.onNodeWithText("hidden").assertExists()
        dispatcher.scheduler.runCurrent()
        assertEquals(emptyList<IconRequest>(), firstRequests)

        composeTestRule.runOnIdle { visible = true }
        composeTestRule.onNodeWithText("loading").assertExists()
        dispatcher.scheduler.runCurrent()
        composeTestRule.onNodeWithText("loaded").assertExists()
        assertEquals(listOf(IconRequest(url = url)), firstRequests)

        composeTestRule.runOnIdle { owner = second }
        composeTestRule.onNodeWithText("loading").assertExists()
        dispatcher.scheduler.runCurrent()
        composeTestRule.onNodeWithText("loaded").assertExists()
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf(IconRequest(url = url)), secondRequests)
    }

    private fun createIcons(
        dispatcher: TestDispatcher,
        requests: MutableList<IconRequest>,
    ): BrowserIcons = BrowserIcons(
        context = testContext,
        httpClient = object : Client() {
            override fun fetch(request: Request): Response =
                throw AssertionError("Favicon composition fixture must not fetch from the network")
        },
        // Keep every request a deterministic cache miss without network, disk or shared writes.
        preparers = emptyList(),
        loaders = emptyList(),
        processors = emptyList(),
        generator = object : IconGenerator {
            override fun generate(context: Context, request: IconRequest): Icon {
                requests += request
                return Icon(
                    Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888),
                    source = Icon.Source.GENERATOR,
                )
            }
        },
        jobDispatcher = dispatcher,
    )
}
