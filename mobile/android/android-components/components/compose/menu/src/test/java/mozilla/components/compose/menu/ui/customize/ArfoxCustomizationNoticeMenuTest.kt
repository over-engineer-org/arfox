/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.menu.ui.customize

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text as ComposeText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.compose.base.text.Text
import mozilla.components.compose.base.theme.AcornTheme
import mozilla.components.compose.menu.R
import mozilla.components.compose.menu.data.CustomizableMenuItem
import mozilla.components.compose.menu.data.MenuItemTitle
import mozilla.components.compose.menu.data.MenuItemsGroup
import mozilla.components.compose.menu.data.StandardMenuItem
import mozilla.components.compose.menu.store.CustomizableMenuAction
import mozilla.components.compose.menu.store.CustomizableMenuItemsAction
import mozilla.components.compose.menu.store.CustomizableMenuItemsState
import mozilla.components.compose.menu.store.CustomizableMenuItemsStore
import mozilla.components.compose.menu.store.CustomizableMenuState
import mozilla.components.compose.menu.store.CustomizableMenuStore
import mozilla.components.compose.menu.ui.MenuItemIconRes
import mozilla.components.support.test.robolectric.testContext
import mozilla.components.ui.icons.R as iconsR
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp")
class ArfoxCustomizationNoticeMenuTest {
    @get:Rule val composeTestRule = createComposeRule()

    private val preview = testContext.getString(R.string.mozac_menu_customize_preview)
    private val moveDown = testContext.getString(R.string.mozac_menu_customize_move_down)
    private val quietHaptics = object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
    }

    @Test
    fun `section editor explains fixed controls and still previews and reorders native sections`() {
        val initial = CustomizableMenuState(menuGroups = listOf(row("First"), row("Second"), row("Third")))
        val actions = mutableListOf<CustomizableMenuAction>()
        val store = CustomizableMenuStore(
            initialState = initial,
            middleware = listOf { _, next, action ->
                actions += action
                next(action)
            },
        )
        composeTestRule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides quietHaptics) {
                AcornTheme {
                    CustomizeMenuContent(store = store, fixedControlsNotice = NOTICE)
                }
            }
        }

        composeTestRule.onNodeWithText(NOTICE).assertIsDisplayed().assertHasNoClickAction()
        composeTestRule.onNodeWithText(preview).performClick()
        assertEquals(
            listOf(CustomizableMenuAction.PreviewClicked),
            actions.filterIsInstance<CustomizableMenuAction.PreviewClicked>(),
        )
        assertEquals(initial.menuGroups, store.state.menuGroups)
        longPressHandle("First")
        composeTestRule.onNodeWithText(moveDown).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("Second", "First", "Third"), store.state.menuGroups.map { it.id })
    }

    @Test
    fun `tools editor explains pinned items and still previews and reorders native tools`() {
        val initial = CustomizableMenuItemsState(items = listOf(item("Print"), item("Translate"), item("Desktop site")))
        val actions = mutableListOf<CustomizableMenuItemsAction>()
        val store = CustomizableMenuItemsStore(
            initialState = initial,
            middleware = listOf { _, next, action ->
                actions += action
                next(action)
            },
        )
        composeTestRule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides quietHaptics) {
                AcornTheme {
                    EditMenuItemsContent(store = store, fixedControlsNotice = NOTICE)
                }
            }
        }

        composeTestRule.onNodeWithText(NOTICE).assertIsDisplayed().assertHasNoClickAction()
        composeTestRule.onNodeWithText(preview).performClick()
        assertEquals(
            listOf(CustomizableMenuItemsAction.PreviewClicked),
            actions.filterIsInstance<CustomizableMenuItemsAction.PreviewClicked>(),
        )
        assertEquals(initial.items, store.state.items)
        longPressHandle("Print", item = true)
        composeTestRule.onNodeWithText(moveDown).performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("Translate", "Print", "Desktop site"), store.state.items.map { it.id })
    }

    // Legacy text layout reports a single line regardless of its width.
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test
    fun `large type policy notice wraps without truncation or click action`() {
        composeTestRule.setContent {
            val density = Density(LocalDensity.current.density, fontScale = 2f)
            CompositionLocalProvider(LocalDensity provides density) {
                AcornTheme {
                    Box(Modifier.width(320.dp)) {
                        CustomizeMenuPolicyNotice(NOTICE) { ComposeText("Preview") }
                    }
                }
            }
        }
        composeTestRule.onNodeWithText(NOTICE, useUnmergedTree = true)
            .assertHasNoClickAction()
            .assert(
                SemanticsMatcher("Notice wraps without truncation") { node ->
                    val layouts = mutableListOf<TextLayoutResult>()
                    node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts) == true &&
                        layouts.singleOrNull()?.let { it.lineCount > 1 && !it.hasVisualOverflow } == true
                },
            )
    }

    private fun longPressHandle(title: String, item: Boolean = false) {
        val listBounds = composeTestRule.onRoot().fetchSemanticsNode().boundsInRoot
        val distanceFromEnd = with(composeTestRule.density) { 30.dp.toPx() }
        val row = if (item) {
            composeTestRule.onNode(
                SemanticsMatcher("Row of $title") { node ->
                    val description = node.config.getOrElse(SemanticsProperties.ContentDescription) {
                        emptyList()
                    }.singleOrNull()
                    description == title || description?.startsWith("$title. Position ") == true
                },
            )
        } else {
            composeTestRule.onNodeWithText(title, useUnmergedTree = true)
        }
        val y = row.fetchSemanticsNode().boundsInRoot.center.y
        val from = Offset(listBounds.right - distanceFromEnd, y)
        composeTestRule.onRoot().performTouchInput {
            down(from)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis * 2)
            move()
            up()
        }
        composeTestRule.waitForIdle()
    }

    private fun row(title: String) = MenuItemsGroup.Row(
        id = title,
        items = listOf(
            StandardMenuItem(
                title = MenuItemTitle(Text.String(title)),
                icon = MenuItemIconRes(iconsR.drawable.mozac_ic_settings_24),
            ),
        ),
    )

    private fun item(title: String) =
        CustomizableMenuItem(id = title, item = StandardMenuItem(title = MenuItemTitle(Text.String(title))))

    private companion object {
        const val NOTICE = "ARFOX keeps page controls and page actions fixed. Other tools can still be customized."
    }
}
