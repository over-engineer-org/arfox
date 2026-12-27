/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.components.menu.configuration.FenixMenuItem
import org.mozilla.fenix.components.menu.configuration.MenuPresentationMode
import org.mozilla.fenix.components.menu.configuration.MenuSectionConfiguration

class ArfoxMenuLayoutTest {
    private fun section(id: String, vararg items: FenixMenuItem) =
        MenuSectionConfiguration(id, MenuPresentationMode.Row, items.toList())

    @Test
    fun browserHeaderAndActionsFollowApprovedOrder() {
        val original = listOf(
            section("promo", FenixMenuItem.DefaultBrowserBanner),
            section("controls", FenixMenuItem.Back, FenixMenuItem.Forward, FenixMenuItem.Refresh),
            section("tools", FenixMenuItem.FindInPage, FenixMenuItem.Share, FenixMenuItem.Bookmark),
            section("account", FenixMenuItem.Settings),
        )
        val result = arfoxMenuLayout(original, browser = true)
        assertEquals(listOf(ARFOX_MENU_NAV, ARFOX_MENU_ACTIONS, ARFOX_MENU_FIND), result.take(3).map { it.id })
        assertEquals(listOf(FenixMenuItem.Back, FenixMenuItem.Forward, FenixMenuItem.Bookmark, FenixMenuItem.Refresh), result.first().items)
        assertTrue(result.first().isSticky)
        assertFalse(result.first().showTitles)
        assertEquals(listOf(FenixMenuItem.ArfoxReaderView, FenixMenuItem.ArfoxCopyLink, FenixMenuItem.Share), result[1].items)
        assertEquals(MenuPresentationMode.Grid, result[1].presentationMode)
        assertEquals(listOf(FenixMenuItem.FindInPage), result[2].items)
        assertEquals("promo", result.last().id)
    }

    @Test
    fun extensionAndOtherNativeActionsArePreservedWithoutDuplicates() {
        val result = arfoxMenuLayout(
            listOf(
                section("tools", FenixMenuItem.FindInPage, FenixMenuItem.More(listOf(FenixMenuItem.Extensions, FenixMenuItem.Print, FenixMenuItem.OpenInApp))),
                section("library", FenixMenuItem.Bookmarks, FenixMenuItem.Downloads),
                section("accounts", FenixMenuItem.Settings),
            ),
            browser = true,
        )
        assertEquals(listOf(FenixMenuItem.Extensions), result.single { it.id == ARFOX_MENU_EXTENSIONS }.items)
        assertEquals(listOf(FenixMenuItem.More(listOf(FenixMenuItem.Print, FenixMenuItem.OpenInApp))), result.single { it.id == "tools" }.items)
        assertEquals(listOf(FenixMenuItem.Bookmarks, FenixMenuItem.Downloads), result.single { it.id == "library" }.items)
        assertEquals(listOf(FenixMenuItem.Settings), result.single { it.id == "accounts" }.items)
        assertEquals(1, result.sumOf { it.items.count { item -> item == FenixMenuItem.FindInPage } })
        assertEquals(1, result.sumOf { it.items.count { item -> item == FenixMenuItem.Share } })
        assertEquals(1, result.sumOf { it.items.count { item -> item == FenixMenuItem.Extensions } })
    }

    @Test
    fun homeKeepsTheThreeTilesAndFindButNoFakePageNavigation() {
        val result = arfoxMenuLayout(listOf(section("ext", FenixMenuItem.Extensions), section("library", FenixMenuItem.History)), browser = false)
        assertEquals(listOf(ARFOX_MENU_ACTIONS, ARFOX_MENU_FIND), result.take(2).map { it.id })
        assertFalse(result.any { it.id == ARFOX_MENU_NAV })
        assertEquals(listOf(FenixMenuItem.History), result.single { it.id == "library" }.items)
        assertEquals(1, result.sumOf { it.items.count { item -> item == FenixMenuItem.Extensions } })
    }

    @Test
    fun pageAndReaderEligibilityAreConservative() {
        val web = "https://example.invalid/article"
        assertEquals(web, arfoxPageUrl(web))
        assertNull(arfoxPageUrl(null))
        assertNull(arfoxPageUrl("about:home"))
        assertNull(arfoxPageUrl("javascript:alert(1)"))
        assertNull(arfoxPageUrl("https:bad"))
        assertFalse(arfoxReaderEnabled(web, readable = false, active = false))
        assertTrue(arfoxReaderEnabled(web, readable = true, active = false))
        assertFalse(arfoxReaderEnabled("about:home", readable = true, active = false))
        assertTrue(arfoxReaderEnabled(null, readable = false, active = true))
        assertFalse(arfoxPageActionAvailable("about:blank"))
        assertFalse(arfoxPageActionAvailable(null))
        assertTrue(arfoxPageActionAvailable(web))
    }
}
