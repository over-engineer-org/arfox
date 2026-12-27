/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.browser.toolbar

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import mozilla.components.compose.base.theme.AcornTheme
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_URL_BOX
import mozilla.components.compose.browser.toolbar.concept.PageOrigin
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent
import mozilla.components.compose.browser.toolbar.store.ToolbarGravity
import mozilla.components.compose.browser.toolbar.ui.Origin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h800dp")
class ArfoxOriginAccessibilityTest {
    @get:Rule val compose = createComposeRule()
    private data object Edit : BrowserToolbarEvent
    private data object OpenLongPress : BrowserToolbarEvent

    @Test
    fun `ordinary top and bottom fallback address field exposes native click and long press`() {
        val gravity = mutableStateOf<ToolbarGravity>(ToolbarGravity.Bottom)
        val events = mutableListOf<BrowserToolbarEvent>()
        compose.setContent {
            AcornTheme {
                Box(Modifier.width(320.dp)) {
                    BrowserDisplayToolbar(
                        pageOrigin = PageOrigin(
                            url = "https://example.org",
                            title = null,
                            onClick = Edit,
                            onLongClick = OpenLongPress,
                        ),
                        gravity = gravity.value,
                        progressBarConfig = null,
                        onInteraction = { events.add(it) },
                    )
                }
            }
        }
        val origin = compose.onNodeWithTag(ADDRESSBAR_URL_BOX, useUnmergedTree = true)
        origin.assertHasClickAction().performClick()
        compose.runOnIdle {
            assertEquals(listOf(Edit), events)
            gravity.value = ToolbarGravity.Top
        }
        origin.assertHasClickAction().performClick()
        origin.performSemanticsAction(SemanticsActions.OnLongClick) { assertTrue(it()) }
        compose.runOnIdle { assertEquals(listOf(Edit, Edit, OpenLongPress), events) }
    }

    @Test
    fun `semantic title and hint update when a page finishes loading on the same URL`() {
        val title = mutableStateOf("Loading")
        val hint = mutableStateOf(android.R.string.ok)
        val context = ApplicationProvider.getApplicationContext<Context>()
        compose.setContent {
            AcornTheme {
                Origin(
                    hint = hint.value,
                    modifier = Modifier.width(320.dp).testTag(ADDRESSBAR_URL_BOX),
                    url = "example.org",
                    title = title.value,
                    onClick = Edit,
                    onLongClick = null,
                    onInteraction = {},
                )
            }
        }
        val origin = compose.onNodeWithTag(ADDRESSBAR_URL_BOX, useUnmergedTree = true)
        origin.assertContentDescriptionEquals("Loading example.org. " + context.getString(android.R.string.ok))
        compose.runOnIdle {
            title.value = "Loaded"
            hint.value = android.R.string.cancel
        }
        origin.assertContentDescriptionEquals("Loaded example.org. " + context.getString(android.R.string.cancel))
    }
}
