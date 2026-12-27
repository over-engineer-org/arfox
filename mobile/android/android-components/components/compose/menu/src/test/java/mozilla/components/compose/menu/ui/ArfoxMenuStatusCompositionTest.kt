/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.menu.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.v2.createComposeRule
import mozilla.components.compose.base.theme.AcornTheme
import mozilla.components.compose.base.theme.Theme
import mozilla.components.compose.base.theme.ardiaColorSchemeFor
import mozilla.components.compose.base.theme.ardiaColorsFor
import mozilla.components.compose.base.theme.ardiaGradientsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ArfoxMenuStatusCompositionTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `actual menu status text and icons are readable in all ARFOX themes`() {
        data class Checked(val success: Color, val caution: Color, val warning: Color, val surfaces: List<Color>)
        val actual = mutableMapOf<Theme, Checked>()
        compose.setContent {
            Theme.entries.forEach { theme ->
                AcornTheme(
                    colors = ardiaColorsFor(theme),
                    colorScheme = ardiaColorSchemeFor(theme),
                    gradients = ardiaGradientsFor(theme),
                ) {
                    val colors = MaterialTheme.colorScheme
                    val evaluated = Checked(
                        MenuItemState.SUCCESS.secondaryContentColor,
                        MenuItemState.CAUTION.secondaryContentColor,
                        MenuItemState.WARNING.secondaryContentColor,
                        listOf(
                            colors.surface, colors.surfaceBright, colors.surfaceContainerHigh,
                            colors.surfaceVariant, colors.secondaryContainer,
                        ),
                    )
                    SideEffect { actual[theme] = evaluated }
                }
            }
        }
        compose.runOnIdle {
            assertEquals(Theme.entries.size, actual.size)
            actual.forEach { (theme, checked) ->
                checked.surfaces.forEach { background ->
                    for (foreground in listOf(checked.success, checked.caution, checked.warning)) {
                        val l1 = foreground.luminance()
                        val l2 = background.luminance()
                        assertTrue(
                            "$theme: unreadable menu status",
                            (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f) >= 4.5f,
                        )
                    }
                }
            }
        }
    }
}
