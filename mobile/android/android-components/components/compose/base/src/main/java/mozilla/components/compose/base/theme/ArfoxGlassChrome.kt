/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.base.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * Original Arfox chrome paint. Translucency uses source-over composition; it does not sample
 * Gecko's separate surface or claim to blur it. A solid fallback preserves foreground contrast.
 */
@Immutable
data class ArfoxGlassPalette(val fill: Color, val rim: Color, val sheen: Color)

/** Choose chrome paint using the active Firefox theme, including OLED and private palettes. */
@Composable
fun arfoxGlassPalette(translucent: Boolean = false): ArfoxGlassPalette {
    val colors = MaterialTheme.colorScheme
    return remember(colors.surface, colors.onSurface, colors.onSurfaceVariant, colors.secondary, translucent) {
        arfoxGlassPalette(colors.surface, colors.onSurface, colors.onSurfaceVariant, colors.secondary, translucent)
    }
}

/** Pure paint calculation shared by the dock and menu, and by contrast tests. */
@Suppress("MagicNumber")
fun arfoxGlassPalette(surface: Color, primary: Color, secondary: Color, accent: Color, translucent: Boolean): ArfoxGlassPalette {
    val dark = surface.luminance() < 0.5f
    val toned = if (dark) {
        Color.White.copy(alpha = 0.06f).compositeOver(surface)
    } else {
        Color.Black.copy(alpha = 0.035f).compositeOver(surface)
    }
    fun readable(color: Color) = contrastRatio(primary, color) >= 4.5f &&
        contrastRatio(secondary, color) >= 4.5f && contrastRatio(accent, color) >= 4.5f
    val base = if (readable(toned)) toned else surface
    val highlight = Color.White.copy(alpha = if (dark) 0.025f else 0.50f)
    val sheen = if (readable(highlight.compositeOver(base))) highlight else Color.Transparent
    val candidate = base.copy(alpha = if (dark) 0.96f else 0.92f)

    // Check both backdrop extremes, including the upper sheen, before permitting alpha.
    fun safeBackdrop(backdrop: Color): Boolean {
        val painted = candidate.compositeOver(backdrop)
        return readable(painted) && readable(sheen.compositeOver(painted))
    }
    return ArfoxGlassPalette(
        fill = if (translucent && safeBackdrop(Color.Black) && safeBackdrop(Color.White)) candidate else base,
        rim = if (dark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.18f),
        sheen = sheen,
    )
}

@Suppress("MagicNumber")
private fun contrastRatio(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}

/** Paint a low-cost glass-inspired plate; the original foreground remains unfiltered. */
fun Modifier.arfoxGlassPlate(palette: ArfoxGlassPalette, shape: Shape): Modifier =
    background(palette.fill, shape)
        .background(Brush.verticalGradient(listOf(palette.sheen, Color.Transparent)), shape)
        .border(1.dp, palette.rim, shape)
