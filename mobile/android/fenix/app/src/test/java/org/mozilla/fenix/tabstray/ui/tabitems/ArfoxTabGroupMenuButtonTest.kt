/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.ui.tabitems

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.compose.base.theme.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.tabgroups.TabGroupRow
import org.mozilla.fenix.tabstray.DefaultTabManagementFeatureHelper
import org.mozilla.fenix.tabstray.LocalTabManagementFeatureHelper
import org.mozilla.fenix.tabstray.TabManagementFeatureHelper
import org.mozilla.fenix.tabstray.TabsTrayTestTag
import org.mozilla.fenix.tabstray.data.TabGroupTheme
import org.mozilla.fenix.tabstray.data.TabsTrayItem
import org.mozilla.fenix.theme.FirefoxTheme

@RunWith(AndroidJUnit4::class)
class ArfoxTabGroupMenuButtonTest {
    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `group list ellipsis is a distinct full touch target and routes only visible native actions`() {
        val actions = mutableListOf<String>()
        setGroupRowContent(includeClose = false, includeUngroup = false, onAction = { actions += it })

        assertMenuFitsRow(LayoutDirection.Ltr)
        openByEdge()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.CLOSE_TAB_GROUP).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.UNGROUP_TAB_GROUP).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.EDIT_TAB_GROUP).performClick()
        openByEdge()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.SHARE_TAB_GROUP).performClick()
        openByEdge()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.DELETE_TAB_GROUP).performClick()

        // An edge hit on the nested menu must not open the group itself.
        assertEquals(listOf("edit", "share", "delete"), actions)
        composeTestRule.onNodeWithTag(GROUP_TAG).assertHasClickAction().performClick()
        assertEquals(listOf("edit", "share", "delete", "open-group"), actions)
    }

    @Test
    fun `compact RTL group at large font scale keeps close share edit ungroup and delete reachable`() {
        val actions = mutableListOf<String>()
        setGroupRowContent(
            includeClose = true,
            includeUngroup = true,
            direction = LayoutDirection.Rtl,
            fontScale = 2f,
            onAction = { actions += it },
        )

        assertMenuFitsRow(LayoutDirection.Rtl)
        listOf(
            TabsTrayTestTag.EDIT_TAB_GROUP,
            TabsTrayTestTag.CLOSE_TAB_GROUP,
            TabsTrayTestTag.SHARE_TAB_GROUP,
            TabsTrayTestTag.UNGROUP_TAB_GROUP,
            TabsTrayTestTag.DELETE_TAB_GROUP,
        ).forEach { tag ->
            openByEdge()
            composeTestRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().assertHasClickAction().performClick()
        }

        assertEquals(listOf("edit", "close", "share", "ungroup", "delete"), actions)
    }

    @Test
    fun `ungroup remains gated by native feature configuration`() {
        val actions = mutableListOf<String>()
        setGroupRowContent(
            includeClose = true,
            includeUngroup = true,
            ungroupEnabled = false,
            onAction = { actions += it },
        )
        openByEdge()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.UNGROUP_TAB_GROUP).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.CLOSE_TAB_GROUP).performClick()
        assertEquals(listOf("close"), actions)
    }

    private fun setGroupRowContent(
        includeClose: Boolean,
        includeUngroup: Boolean,
        ungroupEnabled: Boolean = true,
        direction: LayoutDirection = LayoutDirection.Ltr,
        fontScale: Float = 1f,
        onAction: (String) -> Unit,
    ) {
        // An empty thumbnail list isolates the real group row and its menu without loading images.
        val group = TabsTrayItem.TabGroup(
            id = GROUP_ID,
            title = "A long group title for a compact window",
            theme = TabGroupTheme.default,
            tabs = emptyList(),
            closed = !includeClose,
        )
        val featureHelper = object : TabManagementFeatureHelper by DefaultTabManagementFeatureHelper {
            override val ungroupTabGroupEnabled = ungroupEnabled
        }
        composeTestRule.setContent {
            val density = Density(LocalDensity.current.density, fontScale)
            CompositionLocalProvider(
                LocalDensity provides density,
                LocalLayoutDirection provides direction,
                LocalTabManagementFeatureHelper provides featureHelper,
            ) {
                // Real Firefox/ARFOX tokens, without the mocked application's theme provider.
                FirefoxTheme(theme = Theme.Light) {
                    Column(Modifier.width(320.dp)) {
                        TabGroupRow(
                            tabGroup = group,
                            onClick = { onAction("open-group") },
                            trailingContent = {
                                TabGroupMenuButton(
                                    includeCloseOption = includeClose,
                                    includeUngroupOption = includeUngroup,
                                    onDeleteTabGroupClick = { onAction("delete") },
                                    onEditTabGroupClick = { onAction("edit") },
                                    onCloseTabGroupClick = { onAction("close") },
                                    onShareTabGroupClick = { onAction("share") },
                                    onUngroupTabGroupClick = { onAction("ungroup") },
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    private fun assertMenuFitsRow(direction: LayoutDirection) {
        val row = composeTestRule.onNodeWithTag(GROUP_TAG, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val button = composeTestRule.onNodeWithTag(TabsTrayTestTag.TAB_GROUP_THREE_DOT_BUTTON)
            .assertIsDisplayed().assertHasClickAction()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            .getUnclippedBoundsInRoot()
        val thumbnail = composeTestRule.onNodeWithTag(TabsTrayTestTag.TAB_GROUP_THUMBNAIL_FIRST, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue(button.left >= row.left && button.right <= row.right)
        assertTrue(button.top >= row.top && button.bottom <= row.bottom)
        assertTrue(
            if (direction == LayoutDirection.Ltr) {
                thumbnail.right <= button.left
            } else {
                button.right <= thumbnail.left
            },
        )
    }

    private fun openByEdge() {
        composeTestRule.onNodeWithTag(TabsTrayTestTag.TAB_GROUP_THREE_DOT_BUTTON)
            .assertHasClickAction().performTouchInput { click(Offset(2f, center.y)) }
    }

    private companion object {
        const val GROUP_ID = "qa-group"
        val GROUP_TAG = "${TabsTrayTestTag.TAB_GROUP_ROOT}.$GROUP_ID"
    }
}
