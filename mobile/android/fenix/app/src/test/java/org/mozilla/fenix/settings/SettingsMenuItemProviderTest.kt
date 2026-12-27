/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.settings

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import mozilla.components.compose.base.text.Text
import mozilla.components.compose.menu.data.MenuItemTitle
import mozilla.components.compose.menu.data.StandardMenuItem
import mozilla.components.compose.menu.ui.MenuItemIconRes
import mozilla.components.compose.menu.ui.MenuItemState
import mozilla.components.ui.icons.R as iconsR
import org.junit.Test
import org.mozilla.fenix.NavGraphDirections
import org.mozilla.fenix.R
import org.mozilla.fenix.components.menu.MenuTarget
import org.mozilla.fenix.components.menu.fake.FakeMenuHost
import org.mozilla.fenix.components.menu.fake.reachableEvents
import org.mozilla.fenix.components.menu.store.MenuAction

class SettingsMenuItemProviderTest {
    @Test
    fun `GIVEN main Browser or Home menu WHEN providing the item THEN offer global Browser settings`() {
        listOf(MenuTarget.BrowserTab, MenuTarget.Home).forEach { target ->
            val provider = SettingsMenuItemProvider(target = target)

            assertEquals(
                StandardMenuItem(
                    title = MenuItemTitle(Text.Resource(R.string.arfox_menu_browser_settings)),
                    icon = MenuItemIconRes(iconsR.drawable.mozac_ic_settings_24),
                    onClickEvent = MenuAction.Navigate.Settings,
                ),
                provider.itemsFlow.value.single(),
            )
            assertTrue(provider.handles(MenuAction.Navigate.Settings))
        }
    }

    @Test
    fun `GIVEN target is CustomizeMenu WHEN providing the item THEN offer opening settings without click event`() {
        val provider = SettingsMenuItemProvider(target = MenuTarget.CustomizeMenu)

        assertEquals(
            StandardMenuItem(
                title = MenuItemTitle(Text.Resource(R.string.browser_menu_settings)),
                icon = MenuItemIconRes(iconsR.drawable.mozac_ic_settings_24),
                onClickEvent = null,
                state = MenuItemState.DEFAULT,
            ),
            provider.itemsFlow.value.single(),
        )
    }

    @Test
    fun `GIVEN Home or Browser menu WHEN clicking settings THEN navigate to the same global destination`() {
        listOf(MenuTarget.Home, MenuTarget.BrowserTab).forEach { target ->
            val menu = FakeMenuHost()
            val provider = SettingsMenuItemProvider(target = target)

            provider.onEvent(MenuAction.Navigate.Settings, menu)

            assertEquals(NavGraphDirections.actionGlobalSettingsFragment(), menu.directions)
        }
    }

    @Test
    fun `GIVEN preview or external target WHEN providing settings THEN preview has the ARFOX label but no action`() {
        val preview = SettingsMenuItemProvider(target = MenuTarget.Preview)
        val customTab = SettingsMenuItemProvider(target = MenuTarget.CustomTab("external"))
        val expected = StandardMenuItem(
            title = MenuItemTitle(Text.Resource(R.string.browser_menu_settings)),
            icon = MenuItemIconRes(iconsR.drawable.mozac_ic_settings_24),
            onClickEvent = MenuAction.Navigate.Settings,
        )

        assertEquals(
            expected.copy(
                title = MenuItemTitle(Text.Resource(R.string.arfox_menu_browser_settings)),
                onClickEvent = null,
            ),
            preview.itemsFlow.value.single(),
        )
        assertFalse(preview.handles(MenuAction.Navigate.Settings))
        assertEquals(expected, customTab.itemsFlow.value.single())
        assertTrue(customTab.handles(MenuAction.Navigate.Settings))
    }

    @Test
    fun `WHEN building the item THEN handle all events it can dispatch and no others`() {
        val provider = SettingsMenuItemProvider(target = MenuTarget.BrowserTab)

        val events = provider.itemsFlow.value.single().reachableEvents()

        assertTrue(events.all { provider.handles(it) }, "Not all of $events are handled")
        assertFalse(provider.handles(MenuAction.Navigate.History))
    }
}
