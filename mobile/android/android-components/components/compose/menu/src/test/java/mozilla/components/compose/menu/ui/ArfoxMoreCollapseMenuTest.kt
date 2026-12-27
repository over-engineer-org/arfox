/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.menu.ui

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.compose.base.R as composeBaseR
import mozilla.components.compose.base.text.Text
import mozilla.components.compose.base.theme.AcornTheme
import mozilla.components.compose.menu.data.ExpandableMenuItem
import mozilla.components.compose.menu.data.MenuItemTitle
import mozilla.components.compose.menu.data.StandardMenuItem
import mozilla.components.compose.menu.store.MenuEvent
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp")
class ArfoxMoreCollapseMenuTest {
    @get:Rule val composeTestRule = createComposeRule(config = ComposeUiTestConfig(inputMode = InputMode.Keyboard))

    @Test
    fun `More expands collapses and expands again without a duplicate discovery or hidden action`() {
        val events = mutableListOf<MenuEvent>()
        setMenu(onInteraction = { events += it })

        assertHeader(MORE, expanded = false)
        composeTestRule.onNodeWithText(CHILD).assertDoesNotExist()
        // Exercise the whole native row, near the edge rather than only the chevron.
        composeTestRule.onNodeWithText(MORE).performTouchInput { click(Offset(2f, center.y)) }
        assertHeader(LESS, expanded = true)
        composeTestRule.onNodeWithText(MORE).assertDoesNotExist()
        composeTestRule.onNodeWithText(CHILD).assertIsDisplayed()
        assertEquals(listOf<MenuEvent>(Expanded), events)

        // Accessibility action must remove children even before the native exit animation finishes.
        composeTestRule.mainClock.autoAdvance = false
        try {
            composeTestRule.onNodeWithText(LESS).performSemanticsAction(SemanticsActions.OnClick)
            composeTestRule.runOnUiThread { Snapshot.sendApplyNotifications() }
            composeTestRule.mainClock.advanceTimeBy(32L)
            // Prove the collapse state has committed before checking the unmerged child tree.
            assertHeader(MORE, expanded = false)
            composeTestRule.onNodeWithText(CHILD, useUnmergedTree = true).assertDoesNotExist()
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
        assertEquals(listOf<MenuEvent>(Expanded), events)

        composeTestRule.onNodeWithText(MORE).performClick()
        assertHeader(LESS, expanded = true)
        composeTestRule.onNodeWithText(CHILD).assertHasClickAction().performClick()
        assertEquals(listOf<MenuEvent>(Expanded, Expanded, ChildClicked), events)
    }

    @Test
    fun `keyboard activates the same focused retained header to expand and collapse`() {
        val events = mutableListOf<MenuEvent>()
        setMenu(onInteraction = { events += it })

        composeTestRule.onNodeWithText(MORE).performSemanticsAction(SemanticsActions.RequestFocus)
        composeTestRule.onNodeWithText(MORE).assertIsFocused().performKeyInput { pressKey(Key.Enter) }
        assertHeader(LESS, expanded = true)
        composeTestRule.onNodeWithText(LESS).assertIsFocused().performKeyInput { pressKey(Key.Enter) }
        assertHeader(MORE, expanded = false)
        composeTestRule.onNodeWithText(CHILD).assertDoesNotExist()
        assertEquals(listOf<MenuEvent>(Expanded), events)
    }

    @Test
    fun `layout-only preview can collapse locally even though native interaction is ignored`() {
        setMenu(onInteraction = {})
        composeTestRule.onNodeWithText(MORE).performClick()
        composeTestRule.onNodeWithText(LESS).performClick()
        assertHeader(MORE, expanded = false)
        composeTestRule.onNodeWithText(CHILD).assertDoesNotExist()
    }

    @Test
    fun `non-opt-in native expandable header still hides itself when configured`() {
        composeTestRule.setContent {
            AcornTheme {
                ListMenuItemsGroup(
                    items = listOf(more.copy(hideOnExpand = true, collapseTitle = null)),
                    onClick = {},
                )
            }
        }
        composeTestRule.onNodeWithText(MORE).performClick()
        composeTestRule.onNodeWithText(MORE).assertDoesNotExist()
        composeTestRule.onNodeWithText(LESS).assertDoesNotExist()
        composeTestRule.onNodeWithText(CHILD).assertIsDisplayed()
    }

    private fun setMenu(onInteraction: (MenuEvent) -> Unit) {
        composeTestRule.setContent {
            AcornTheme {
                ListMenuItemsGroup(items = listOf(more), onClick = onInteraction)
            }
        }
    }

    private fun assertHeader(title: String, expanded: Boolean) {
        val description = testContext.getString(
            if (expanded) composeBaseR.string.mozac_compose_base_a11y_state_label_expanded
            else composeBaseR.string.mozac_compose_base_a11y_state_label_collapsed,
        )
        val action = testContext.getString(
            if (expanded) composeBaseR.string.mozac_compose_base_a11y_action_label_collapse
            else composeBaseR.string.mozac_compose_base_a11y_action_label_expand,
        )
        composeTestRule.onNodeWithText(title)
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, description))
            .assert(
                SemanticsMatcher("Native expand or collapse action") { node ->
                    node.config.getOrNull(SemanticsActions.OnClick)?.label == action
                },
            )
    }

    private data object Expanded : MenuEvent
    private data object ChildClicked : MenuEvent

    private companion object {
        const val MORE = "More"
        const val LESS = "Show less"
        const val CHILD = "Print"
        val more = ExpandableMenuItem(
            title = MenuItemTitle(Text.String(MORE)),
            onClickEvent = Expanded,
            subMenuItems = listOf(
                StandardMenuItem(title = MenuItemTitle(Text.String(CHILD)), onClickEvent = ChildClicked),
            ),
            hideOnExpand = false,
            collapseTitle = MenuItemTitle(Text.String(LESS)),
        )
    }
}
