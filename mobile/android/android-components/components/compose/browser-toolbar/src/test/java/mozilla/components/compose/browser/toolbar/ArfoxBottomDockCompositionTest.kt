/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.browser.toolbar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import mozilla.components.compose.base.theme.AcornTheme
import mozilla.components.compose.browser.toolbar.concept.Action.ActionButtonRes
import mozilla.components.compose.browser.toolbar.concept.Action.TabCounterAction
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_URL_BOX
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.TABS_COUNTER
import mozilla.components.compose.browser.toolbar.concept.PageOrigin
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent
import mozilla.components.compose.browser.toolbar.store.DisplayState
import mozilla.components.ui.icons.R as iconsR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h800dp")
class ArfoxBottomDockCompositionTest {
    @get:Rule val compose = createComposeRule()

    private data object OpenTabs : BrowserToolbarEvent
    private data object LongTabs : BrowserToolbarEvent
    private data object EditOrigin : BrowserToolbarEvent
    private data object OpenMenu : BrowserToolbarEvent
    private data object OpenNew : BrowserToolbarEvent
    private data object SiteInfo : BrowserToolbarEvent
    private data object Reader : BrowserToolbarEvent

    private fun action(description: Int, tag: String, event: BrowserToolbarEvent) = ActionButtonRes(
        drawableResId = iconsR.drawable.mozac_ic_globe_24,
        contentDescription = description,
        testTag = tag,
        onClick = event,
    )

    @Test
    fun `dock preserves actual click routes and accessible minimum targets in simple mode`() {
        val events = mutableListOf<BrowserToolbarEvent>()
        val state = DisplayState(
            pageOrigin = PageOrigin(title = null, url = "https://example.com", onClick = EditOrigin),
            pageActionsStart = listOf(action(android.R.string.ok, "site-info", SiteInfo)),
            pageActionsEnd = listOf(action(android.R.string.copy, "reader", Reader)),
            navigationActions = listOf(
                TabCounterAction(3, "Tabs", false, OpenTabs, LongTabs),
                action(android.R.string.cancel, "menu", OpenMenu),
                action(android.R.string.paste, "plus", OpenNew),
            ),
        )
        compose.setContent {
            AcornTheme {
                Box(Modifier.width(400.dp)) {
                    DockAwareDisplayToolbar(
                        displayState = state,
                        spec = BrowserBottomDockSpec(android.R.string.cancel, setOf(android.R.string.paste)) { null },
                        onInteraction = { events.add(it) },
                        backgroundColor = MaterialTheme.colorScheme.surface,
                        outlineColor = MaterialTheme.colorScheme.outline,
                        showDivider = true,
                        fallback = { Box(Modifier.testTag("old-layout")) },
                        navigationFallback = null,
                    )
                }
            }
        }

        val surface = compose.onNodeWithTag("ARFOX_DOCK_SURFACE", useUnmergedTree = true)
        assertEquals(64.dp, surface.getUnclippedBoundsInRoot().height)
        val left = compose.onNodeWithTag("ARFOX_DOCK_TABS_WELL", useUnmergedTree = true)
        val right = compose.onNodeWithTag("ARFOX_DOCK_PLUS_WELL", useUnmergedTree = true)
        left.assertWidthIsAtLeast(48.dp)
        right.assertWidthIsAtLeast(48.dp)
        val origin = compose.onNodeWithTag(ADDRESSBAR_URL_BOX, useUnmergedTree = true)
        assertTrue(left.getUnclippedBoundsInRoot().right <= origin.getUnclippedBoundsInRoot().left)
        assertTrue(origin.getUnclippedBoundsInRoot().right <= right.getUnclippedBoundsInRoot().left)
        compose.onNodeWithTag("old-layout").assertDoesNotExist()
        assertTrue(origin.getUnclippedBoundsInRoot().width >= 96.dp)
        compose.onNodeWithTag(TABS_COUNTER).performClick()
        origin.performTouchInput { click() }
        compose.onNodeWithTag("site-info").performClick()
        compose.onNodeWithTag("reader").performClick()
        compose.onNodeWithTag("menu").performClick()
        compose.onNodeWithTag("plus").performClick()
        compose.runOnIdle {
            assertEquals(listOf(OpenTabs, EditOrigin, SiteInfo, Reader, OpenMenu, OpenNew), events)
        }
    }
    @Test
    fun `expanded mode reserves native 104dp and keeps supplemental row actions`() {
        val state = DisplayState(
            pageOrigin = PageOrigin(title = null, url = "https://example.com", onClick = EditOrigin),
            pageActionsStart = listOf(action(android.R.string.ok, "site-info", SiteInfo)),
            pageActionsEnd = listOf(action(android.R.string.copy, "reader", Reader)),
            navigationActions = listOf(
                TabCounterAction(3, "Tabs", false, OpenTabs, LongTabs),
                action(android.R.string.cancel, "menu", OpenMenu),
                action(android.R.string.paste, "plus", OpenNew),
                action(android.R.string.untitled, "extra", Reader),
            ),
        )
        val seen = mutableListOf<BrowserToolbarEvent>()
        compose.setContent {
            AcornTheme {
                Box(Modifier.width(400.dp)) {
                    DockAwareDisplayToolbar(
                        displayState = state,
                        spec = BrowserBottomDockSpec(android.R.string.cancel, setOf(android.R.string.paste)) { null },
                        onInteraction = { seen.add(it) },
                        backgroundColor = MaterialTheme.colorScheme.surface,
                        outlineColor = MaterialTheme.colorScheme.outline,
                        showDivider = true,
                        fallback = { Box(Modifier.testTag("old-layout")) },
                        navigationFallback = null,
                        expandedNavigation = true,
                    )
                }
            }
        }
        assertEquals(104.dp, compose.onNodeWithTag("ARFOX_DOCK_SURFACE", useUnmergedTree = true)
            .getUnclippedBoundsInRoot().height)
        val origin = compose.onNodeWithTag(ADDRESSBAR_URL_BOX, useUnmergedTree = true)
        val reader = compose.onNodeWithTag("reader", useUnmergedTree = true)
        assertTrue(reader.getUnclippedBoundsInRoot().bottom <= origin.getUnclippedBoundsInRoot().top)
        compose.onNodeWithTag("reader").performClick()
        compose.onNodeWithTag("extra").performClick()
        compose.runOnIdle { assertEquals(listOf(Reader, Reader), seen) }
    }
}
