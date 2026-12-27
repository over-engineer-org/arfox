/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import mozilla.components.compose.base.theme.ardiaDarkColorScheme
import mozilla.components.compose.base.theme.ardiaLightColorScheme
import mozilla.components.compose.base.theme.ardiaOledColorScheme
import mozilla.components.compose.base.theme.ardiaPrivateColorScheme
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class ArfoxThemeContrastTest {
    @Test
    fun `essential labels and filled controls have readable contrast in every mode`() {
        mapOf(
            "Light" to ardiaLightColorScheme(),
            "Dark" to ardiaDarkColorScheme(),
            "OLED" to ardiaOledColorScheme(),
            "Private" to ardiaPrivateColorScheme(),
        ).forEach { (name, scheme) ->
            contrastPairs(scheme).forEach { (role, colors) ->
                val ratio = contrast(colors.first, colors.second)
                assertTrue("$name $role contrast is $ratio", ratio >= 4.5f)
            }
        }
    }

    private fun contrastPairs(scheme: ColorScheme) = mapOf(
        "Primary button" to (scheme.onPrimary to scheme.primary),
        "Secondary button" to (scheme.onSecondary to scheme.secondary),
        "Tertiary button" to (scheme.onTertiary to scheme.tertiary),
        "Error" to (scheme.onError to scheme.error),
        "Elevated text" to (scheme.onSurface to scheme.surfaceContainerHigh),
        "Elevated supporting text" to (scheme.onSurfaceVariant to scheme.surfaceContainerHigh),
        "Rail selection" to (scheme.onSecondaryContainer to scheme.secondaryContainer),
        "Supporting accent" to (scheme.secondary to scheme.surfaceContainerHigh),
    )

    private fun contrast(first: Color, second: Color): Float {
        val a = first.luminance()
        val b = second.luminance()
        return (max(a, b) + 0.05f) / (min(a, b) + 0.05f)
    }
}
