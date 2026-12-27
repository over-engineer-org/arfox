/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.menu.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArfoxMenuStatusColorTest {
    private val lightBackgrounds = listOf(Color.White, Color(0xFFECECF0), Color(0xFFF2F2F7), Color(0xFFE1E9F7))
    private val normal = Color(0xFF0F182C)

    @Test
    fun `light vivid warning and success use contrasting semantic foregrounds`() {
        val green = Color(0xFF34C759)
        val yellow = Color(0xFFFFD400)
        val deepGreen = Color(0xFF0B3B14)
        val deepYellow = Color(0xFF3B2F00)
        assertTrue(contrast(green, Color.White) < 4.5f)
        assertTrue(contrast(yellow, Color.White) < 4.5f)
        assertEquals(deepGreen, readableMenuStatusColor(green, deepGreen, normal, lightBackgrounds))
        assertEquals(deepYellow, readableMenuStatusColor(yellow, deepYellow, normal, lightBackgrounds))
        lightBackgrounds.forEach { background ->
            assertTrue(contrast(deepGreen, background) >= 4.5f)
            assertTrue(contrast(deepYellow, background) >= 4.5f)
        }
    }

    @Test
    fun `retain readable colorful status on dark and private backgrounds`() {
        val brightYellow = Color(0xFFFFD400)
        val brightGreen = Color(0xFF30D158)
        val darkForeground = Color(0xFFF5F5F7)
        val backgrounds = listOf(Color(0xFF242426), Color(0xFF343436), Color(0xFF362748), Color(0xFF402E55))
        assertEquals(brightYellow, readableMenuStatusColor(brightYellow, Color.White, darkForeground, backgrounds))
        assertEquals(brightGreen, readableMenuStatusColor(brightGreen, Color.White, darkForeground, backgrounds))
    }

    @Test
    fun `dark warning foreground remains readable across brighter and private surfaces`() {
        val error = Color(0xFFFF453A)
        val tonalError = Color(0xFFFFDAD6)
        val backgrounds = listOf(Color(0xFF242426), Color(0xFF343436), Color(0xFF362748), Color(0xFF402E55))
        assertTrue(contrast(error, Color(0xFF343436)) < 4.5f)
        val foreground = readableMenuStatusColor(error, tonalError, Color(0xFFF5F5F7), backgrounds)
        assertEquals(tonalError, foreground)
        assertTrue(backgrounds.all { contrast(foreground, it) >= 4.5f })
    }

    @Test
    fun `fallback to normal text when both status treatments are illegible`() {
        assertEquals(normal, readableMenuStatusColor(Color.Yellow, Color.White, normal, lightBackgrounds))
    }

    private fun contrast(a: Color, b: Color): Float =
        (maxOf(a.luminance(), b.luminance()) + 0.05f) / (minOf(a.luminance(), b.luminance()) + 0.05f)
}
