/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.menu.ui

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import mozilla.components.compose.base.text.Text
import mozilla.components.compose.base.theme.AcornTheme
import mozilla.components.compose.menu.data.MenuItemTitle
import mozilla.components.compose.menu.data.StandardMenuItem
import mozilla.components.compose.menu.store.MenuEvent
import mozilla.components.ui.icons.R as iconsR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w720dp-h1280dp")
// Legacy Paint reports one pixel per character; real font measurement is essential for this grid.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArfoxSecondaryGridMenuTest {
    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun `column thresholds respect full title width including spacing`() {
        assertEquals(4, arfoxSecondaryGridColumns(338, 80, 6))
        assertEquals(2, arfoxSecondaryGridColumns(337, 80, 6))
        assertEquals(2, arfoxSecondaryGridColumns(166, 80, 6))
        assertEquals(1, arfoxSecondaryGridColumns(165, 80, 6))
    }

    @Test
    fun `wide secondary titles remain one row with original actions`() {
        val events = mutableListOf<MenuEvent>()
        setGrid(ENGLISH, width = 600, onInteraction = { events += it })

        assertGrid(1, 4)
        ENGLISH.forEachIndexed { index, label ->
            assertTile(label, 0, index)
            assertFullLabel(label, singleLine = true)
            composeTestRule.onNodeWithText(label).performClick()
        }
        assertEquals(ENGLISH.indices.map(::Clicked), events)
    }

    @Test
    fun `compact English library labels remain fully visible`() {
        val events = mutableListOf<MenuEvent>()
        setGrid(ENGLISH, width = 300, onInteraction = { events += it })

        ENGLISH.forEach { label ->
            assertFullLabel(label, singleLine = true)
            composeTestRule.onNodeWithText(label)
                .assertHasClickAction()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
                .performClick()
        }
        assertEquals(ENGLISH.indices.map(::Clicked), events)
    }

    @Test
    fun `compact localized titles reflow without broken words or lost destinations`() {
        val labels = listOf("Lesezeichen", "Browserverlauf", "Downloads", "Passwörter verwalten")
        val events = mutableListOf<MenuEvent>()
        setGrid(labels, width = 320, onInteraction = { events += it })

        assertGrid(2, 2)
        labels.forEachIndexed { index, label ->
            assertTile(label, index / 2, index % 2)
            assertFullLabel(label, singleLine = true)
            composeTestRule.onNodeWithText(label).performClick()
        }
        assertEquals(labels.indices.map(::Clicked), events)
    }

    @Test
    fun `compact large text can use full width and grow instead of truncating`() {
        val labels = listOf("Lesezeichen", "Browserverlauf", "Heruntergeladene Dateien", "Gespeicherte Passwörter")
        val events = mutableListOf<MenuEvent>()
        setGrid(labels, width = 320, fontScale = 2f, onInteraction = { events += it })

        assertGrid(4, 1)
        labels.forEachIndexed { index, label ->
            assertTile(label, index, 0)
            assertFullLabel(label, singleLine = false)
            composeTestRule.onNodeWithText(label).performClick()
        }
        assertEquals(labels.indices.map(::Clicked), events)
    }

    @Test
    fun `three primary actions stay in their original group`() {
        val labels = listOf("Reader", "Copy", "Share")
        setGrid(labels, width = 320, primary = true)

        composeTestRule.onNodeWithTag(SECONDARY_TAG).assertDoesNotExist()
        labels.forEachIndexed { index, label ->
            assertTile(label, 0, index)
        }
    }

    private fun assertGrid(rows: Int, columns: Int) {
        composeTestRule.onNodeWithTag(SECONDARY_TAG).assert(
            SemanticsMatcher("Grid has $rows rows and $columns columns") { node ->
                node.config.getOrNull(SemanticsProperties.CollectionInfo)?.let {
                    it.rowCount == rows && it.columnCount == columns
                } == true
            },
        )
    }

    private fun assertTile(label: String, row: Int, column: Int) {
        composeTestRule.onNodeWithText(label)
            .assertHasClickAction()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assert(
                SemanticsMatcher("Tile is at row $row column $column") { node ->
                    node.config.getOrNull(SemanticsProperties.CollectionItemInfo)?.let {
                        it.rowIndex == row && it.columnIndex == column
                    } == true
                },
            )
    }

    private fun assertFullLabel(label: String, singleLine: Boolean) {
        val node = composeTestRule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
        composeTestRule.runOnIdle {
            val layouts = mutableListOf<TextLayoutResult>()
            val obtained = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
            assertEquals("Layout action for '$label'", true, obtained)
            assertEquals("Layout count for '$label'", 1, layouts.size)
            val layout = layouts.single()
            val bounds = node.boundsInRoot
            val lastLine = layout.lineCount - 1
            val description = "'$label': size=${layout.size}, bounds=$bounds, lines=${layout.lineCount}, " +
                "paragraph=${layout.multiParagraph.width}x${layout.multiParagraph.height}"
            assertEquals(description, label, layout.layoutInput.text.text)
            assertTrue(description, !layout.hasVisualOverflow)
            assertTrue(description, lastLine >= 0 && (!singleLine || layout.lineCount == 1))
            assertTrue(description, bounds.width >= layout.size.width && bounds.height >= layout.size.height)
            assertTrue(description, (0..lastLine).none { layout.isLineEllipsized(it) })
            assertEquals(description, label.length, layout.getLineEnd(lastLine, visibleEnd = true))
        }
    }

    private fun setGrid(
        labels: List<String>,
        width: Int,
        fontScale: Float = 1f,
        primary: Boolean = false,
        onInteraction: (MenuEvent) -> Unit = {},
    ) {
        composeTestRule.setContent {
            val density = Density(LocalDensity.current.density, fontScale)
            CompositionLocalProvider(
                LocalDensity provides density,
                LocalLayeredMenuChrome provides true,
                LocalFloatingMenuChrome provides true,
                LocalArfoxPrimaryActions provides primary,
            ) {
                AcornTheme {
                    MenuGridContainer(
                        items = labels.mapIndexed { index, label ->
                            StandardMenuItem(
                                title = MenuItemTitle(Text.String(label)),
                                icon = MenuItemIconRes(iconsR.drawable.mozac_ic_settings_24),
                                onClickEvent = Clicked(index),
                            )
                        },
                        onInteraction = onInteraction,
                        modifier = Modifier.width(width.dp),
                    )
                }
            }
        }
    }

    private data class Clicked(val index: Int) : MenuEvent

    private companion object {
        const val SECONDARY_TAG = "ARFOX_MENU_SECONDARY_GRID"
        val ENGLISH = listOf("Bookmarks", "History", "Downloads", "Passwords")
    }
}
