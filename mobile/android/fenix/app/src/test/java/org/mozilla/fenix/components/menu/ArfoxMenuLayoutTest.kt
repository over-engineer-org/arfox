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
        assertEquals(listOf(ARFOX_MENU_NAV, ARFOX_MENU_ACTIONS, ARFOX_MENU_FIND, ARFOX_MENU_SETTINGS), result.take(4).map { it.id })
        assertEquals(listOf(FenixMenuItem.Back, FenixMenuItem.Forward, FenixMenuItem.Bookmark, FenixMenuItem.Refresh), result.first().items)
        assertTrue(result.first().isSticky)
        assertFalse(result.first().showTitles)
        assertEquals(listOf(FenixMenuItem.ArfoxReaderView, FenixMenuItem.ArfoxCopyLink, FenixMenuItem.Share), result[1].items)
        assertEquals(MenuPresentationMode.Grid, result[1].presentationMode)
        assertEquals(listOf(FenixMenuItem.FindInPage), result[2].items)
        assertEquals(listOf(FenixMenuItem.Settings), result[3].items)
        assertEquals(MenuPresentationMode.Row, result[3].presentationMode)
        assertFalse(result[3].isSticky)
        assertEquals("promo", result.last().id)
    }

    @Test
    fun extensionAndOtherNativeActionsArePreservedWithoutDuplicates() {
        val result = arfoxMenuLayout(
            listOf(
                section(
                    "tools",
                    FenixMenuItem.FindInPage,
                    FenixMenuItem.More(listOf(FenixMenuItem.Extensions, FenixMenuItem.Print, FenixMenuItem.Settings, FenixMenuItem.OpenInApp)),
                ),
                section("library", FenixMenuItem.Bookmarks, FenixMenuItem.Downloads),
                section("accounts", FenixMenuItem.MozillaAccount, FenixMenuItem.Settings),
            ),
            browser = true,
        )
        assertEquals(listOf(FenixMenuItem.Extensions), result.single { it.id == ARFOX_MENU_EXTENSIONS }.items)
        assertEquals(listOf(FenixMenuItem.More(listOf(FenixMenuItem.Print, FenixMenuItem.OpenInApp))), result.single { it.id == "tools" }.items)
        assertEquals(listOf(FenixMenuItem.Bookmarks, FenixMenuItem.Downloads), result.single { it.id == "library" }.items)
        assertEquals(listOf(FenixMenuItem.MozillaAccount), result.single { it.id == "accounts" }.items)
        assertEquals(1, result.sumOf { it.items.count { item -> item == FenixMenuItem.Settings } })
        assertEquals(1, result.sumOf { it.items.count { item -> item == FenixMenuItem.FindInPage } })
        assertEquals(1, result.sumOf { it.items.count { item -> item == FenixMenuItem.Share } })
        assertEquals(1, result.sumOf { it.items.count { item -> item == FenixMenuItem.Extensions } })
    }

    @Test
    fun homeKeepsThreeTilesAndFindWithGlobalSettingsEvenWhenOriginalSettingsIsMissing() {
        val result = arfoxMenuLayout(
            listOf(
                section("ext", FenixMenuItem.Extensions),
                section("library", FenixMenuItem.History),
                section("accounts", FenixMenuItem.MozillaAccount, FenixMenuItem.CustomizeHomepage),
            ),
            browser = false,
        )
        assertEquals(listOf(ARFOX_MENU_ACTIONS, ARFOX_MENU_FIND, ARFOX_MENU_SETTINGS), result.take(3).map { it.id })
        assertFalse(result.any { it.id == ARFOX_MENU_NAV })
        assertEquals(listOf(FenixMenuItem.ArfoxReaderView, FenixMenuItem.ArfoxCopyLink, FenixMenuItem.Share), result[0].items)
        assertEquals(listOf(FenixMenuItem.FindInPage), result[1].items)
        assertEquals(listOf(FenixMenuItem.Settings), result[2].items)
        assertEquals(MenuPresentationMode.Row, result[2].presentationMode)
        assertEquals(listOf(FenixMenuItem.History), result.single { it.id == "library" }.items)
        assertEquals(listOf(FenixMenuItem.MozillaAccount, FenixMenuItem.CustomizeHomepage), result.single { it.id == "accounts" }.items)
        assertEquals(1, result.sumOf { it.items.count { item -> item == FenixMenuItem.Extensions } })
        assertEquals(1, result.sumOf { it.items.count { item -> item == FenixMenuItem.Settings } })
    }

    @Test
    fun globalSettingsCannotBeBuriedByReorderedCustomSections() {
        val original = listOf(
            section("library", FenixMenuItem.History),
            section("account", FenixMenuItem.MozillaAccount, FenixMenuItem.Settings),
            section("tools", FenixMenuItem.Print),
        )
        listOf(true, false).forEach { browser ->
            val result = arfoxMenuLayout(original, browser)
            val findIndex = result.indexOfFirst { it.id == ARFOX_MENU_FIND }
            assertEquals(ARFOX_MENU_SETTINGS, result[findIndex + 1].id)
            assertEquals(listOf("library", "account", "tools"), result.filter { it.id in original.map { section -> section.id } }.map { it.id })
            assertEquals(listOf(FenixMenuItem.MozillaAccount), result.single { it.id == "account" }.items)
        }
    }

    @Test
    fun customizationPreviewShowsTheSameFixedBrowserLayoutWithoutChangingOtherChoices() {
        val original = listOf(
            section("library", FenixMenuItem.History),
            section("account", FenixMenuItem.MozillaAccount),
            section("tools", FenixMenuItem.Print, FenixMenuItem.More(listOf(FenixMenuItem.Extensions, FenixMenuItem.OpenInApp))),
        )
        val preview = arfoxMenuLayoutForAccessPoint(original, MenuAccessPoint.Preview)
        assertEquals(arfoxMenuLayoutForAccessPoint(original, MenuAccessPoint.Browser), preview)
        assertEquals(
            listOf(
                ARFOX_MENU_NAV, ARFOX_MENU_ACTIONS, ARFOX_MENU_FIND, ARFOX_MENU_SETTINGS,
                "library", "account", "tools", ARFOX_MENU_EXTENSIONS,
            ),
            preview.map { it.id },
        )
        assertEquals(
            listOf(FenixMenuItem.ArfoxReaderView, FenixMenuItem.ArfoxCopyLink, FenixMenuItem.Share),
            preview[1].items,
        )
        assertEquals(listOf(FenixMenuItem.FindInPage), preview[2].items)
        assertEquals(listOf(FenixMenuItem.Settings), preview[3].items)
        assertEquals(
            listOf(FenixMenuItem.Print, FenixMenuItem.More(listOf(FenixMenuItem.OpenInApp))),
            preview[6].items,
        )
        assertEquals(listOf(FenixMenuItem.Extensions), preview.last().items)
        assertEquals(listOf("library", "account", "tools"), original.map { it.id })
        assertEquals(
            listOf(FenixMenuItem.Print, FenixMenuItem.More(listOf(FenixMenuItem.Extensions, FenixMenuItem.OpenInApp))),
            original.last().items,
        )
        assertFalse(arfoxMenuLayoutForAccessPoint(original, MenuAccessPoint.Home).any { it.id == ARFOX_MENU_NAV })
        assertTrue(arfoxMenuLayoutForAccessPoint(original, MenuAccessPoint.External) === original)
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
