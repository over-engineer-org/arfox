/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.compose

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.compose.base.favicon.FaviconLoader
import mozilla.components.compose.base.favicon.FaviconProvider
import mozilla.components.concept.engine.utils.ABOUT_HOME_URL
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = ThumbnailFallbackTestApplication::class)
class ThumbnailFallbackContentTest {
    @get:Rule val composeTestRule = createComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<ThumbnailFallbackTestApplication>()

    @Test
    fun `missing private icon replaces normal favicon request with offline image`() {
        val normalTab = TabThumbnailImageData(
            tabId = "tab",
            isPrivate = false,
            tabUrl = "https://normal.invalid",
            tabIcon = null,
        )
        var tab by mutableStateOf(normalTab)
        composeTestRule.setContent {
            MaterialTheme {
                ThumbnailFallbackContent(
                    tabThumbnailImageData = tab,
                    modifier = Modifier.size(96.dp),
                    contentDescription = DESCRIPTION,
                )
            }
        }
        composeTestRule.runOnIdle {
            assertNormalRequests()
            app.requests.clear()
            // Same cell and URL; changing ownership to private must suppress the normal loader.
            tab = normalTab.copy(isPrivate = true)
        }
        composeTestRule.onNodeWithContentDescription(DESCRIPTION).assertIsDisplayed()
        composeTestRule.runOnIdle {
            assertTrue(app.requests.isEmpty())
            tab = normalTab
        }
        composeTestRule.runOnIdle {
            assertNormalRequests()
        }
    }

    @Test
    fun `private tab with local icon keeps that icon without requesting another`() {
        val image = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).asImageBitmap()
        composeTestRule.setContent {
            MaterialTheme {
                ThumbnailFallbackContent(
                    tabThumbnailImageData = TabThumbnailImageData(
                        tabId = "private",
                        isPrivate = true,
                        tabUrl = "https://private.invalid",
                        tabIcon = image,
                    ),
                    modifier = Modifier.size(96.dp),
                    contentDescription = DESCRIPTION,
                )
            }
        }
        composeTestRule.onNodeWithContentDescription(DESCRIPTION).assertIsDisplayed()
        composeTestRule.runOnIdle {
            assertTrue(app.requests.isEmpty())
        }
    }

    @Test
    fun `home placeholder never requests favicons`() {
        var privateMode by mutableStateOf(false)
        composeTestRule.setContent {
            MaterialTheme {
                ThumbnailFallbackContent(
                    tabThumbnailImageData = TabThumbnailImageData(
                        tabId = "home",
                        isPrivate = privateMode,
                        tabUrl = ABOUT_HOME_URL,
                        tabIcon = null,
                    ),
                    modifier = Modifier.size(96.dp),
                )
            }
        }
        composeTestRule.runOnIdle {
            assertTrue(app.requests.isEmpty())
            privateMode = true
        }
        composeTestRule.runOnIdle {
            assertTrue(app.requests.isEmpty())
        }
    }

    private fun assertNormalRequests() {
        assertTrue(app.requests.isNotEmpty())
        assertTrue(app.requests.all { it == ("https://normal.invalid" to false) })
    }

    private companion object {
        const val DESCRIPTION = "Thumbnail fallback"
    }
}

/** Records the real Favicon composable's loader inputs without accessing the network or disk. */
class ThumbnailFallbackTestApplication : Application(), FaviconProvider, FaviconLoader {
    val requests = mutableListOf<Pair<String, Boolean>>()

    override fun provideFaviconLoader(): FaviconLoader = this

    @Composable
    override fun LoadableFavicon(
        url: String,
        imageUrl: String?,
        size: Dp,
        isPrivate: Boolean,
        placeholder: @Composable () -> Unit,
        content: @Composable (painter: Painter) -> Unit,
    ) {
        SideEffect {
            requests += url to isPrivate
        }
        placeholder()
    }
}
