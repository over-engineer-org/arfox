/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.browser.toolbar.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ArfoxOriginTextTest {
    @Test
    fun `empty origin always uses the current search hint`() {
        listOf(null, "", "  ").forEach { url ->
            assertEquals("Search", originDisplayText(url, "Search"))
            assertEquals("Search or enter address", originDisplayText(url, "Search or enter address"))
        }
    }

    @Test
    fun `changing title and hint on the same URL updates the complete spoken description`() {
        val url = "example.com"
        assertEquals("Loading example.com. Search", originAccessibilityDescription(url, "Search", "Loading"))
        assertEquals("Loaded example.com. Enter address", originAccessibilityDescription(url, "Enter address", "Loaded"))
        assertEquals("example.com. Search", originAccessibilityDescription(url, "Search", null))
        assertEquals("Search", originAccessibilityDescription("Search", "Search", "Old title"))
    }
}
