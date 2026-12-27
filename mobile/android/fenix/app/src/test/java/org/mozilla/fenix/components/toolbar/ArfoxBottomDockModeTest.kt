/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.toolbar

import mozilla.components.compose.browser.toolbar.BrowsingTrayStyle
import mozilla.components.compose.browser.toolbar.concept.Action.TabCounterAction
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.R
import org.mozilla.fenix.home.toolbar.TabCounterInteractions as HomeInteractions
import org.mozilla.fenix.home.toolbar.arfoxHomeBottomDock
import org.mozilla.fenix.tabgroups.strip.redux.TabGroupsStripAction
import org.mozilla.fenix.tabgroups.strip.redux.TabGroupsStripState
import org.mozilla.fenix.tabgroups.strip.redux.TabGroupsStripStore

class ArfoxBottomDockModeTest {
    @Test
    fun `browser plus preserves the selected mode and source`() {
        val source = Source.AddressBar.BrowserEnd
        val counter = TabCounterAction(2, "Tabs", false, TabCounterInteractions.TabCounterClicked(source))
        val normal = requireNotNull(arfoxBrowserBottomDock.createNewTabAction(counter))
        assertEquals(R.string.home_screen_shortcut_open_new_tab_2, normal.contentDescription)
        assertEquals(TabCounterInteractions.AddNewTab(source), normal.onClick)
        val private = requireNotNull(arfoxBrowserBottomDock.createNewTabAction(counter.copy(showPrivacyMask = true)))
        assertEquals(R.string.home_screen_shortcut_open_new_private_tab_2, private.contentDescription)
        assertEquals(TabCounterInteractions.AddNewPrivateTab(source), private.onClick)
    }

    @Test
    fun `homepage plus uses native homepage routing and refuses an incompatible event`() {
        val source = Source.NavigationBar
        val counter = TabCounterAction(2, "Tabs", true, HomeInteractions.TabCounterClicked(source))
        val private = requireNotNull(arfoxHomeBottomDock.createNewTabAction(counter))
        assertEquals(HomeInteractions.AddNewPrivateTab(source), private.onClick)
        val normal = requireNotNull(arfoxHomeBottomDock.createNewTabAction(counter.copy(showPrivacyMask = false)))
        assertEquals(HomeInteractions.AddNewTab(source), normal.onClick)
        assertNull(arfoxBrowserBottomDock.createNewTabAction(counter))
        assertNull(arfoxHomeBottomDock.createNewTabAction(counter.copy(onClick = TabCounterInteractions.TabCounterClicked(source))))
    }

    @Test
    fun `debug group feature enabled with no visible group keeps floating browsing`() {
        // This is the actual store's default on a regular tab, even when the debug feature is enabled.
        val store = TabGroupsStripStore()
        assertEquals(TabGroupsStripState.TabGroupStripHidden, store.stateFlow.value)
        assertFalse(hasBottomStrip(store))
        assertEquals(BrowsingTrayStyle.Adaptive, style(hasBottomStrip(store)))
    }

    @Test
    fun `actual group strip visibility switches dock and restores floating after leaving group`() {
        val store = TabGroupsStripStore()
        store.dispatch(
            TabGroupsStripAction.TabGroupChanged(
                groupId = "fixture-group",
                groupTitle = "Fixture",
                tabs = listOf(
                    TabGroupsStripState.Tab(
                        id = "fixture-tab",
                        url = "https://fixture.example.invalid/",
                        title = "Fixture",
                        isFocused = true,
                    ),
                ),
            ),
        )

        assertTrue(hasBottomStrip(store))
        assertNull(style(hasBottomStrip(store)))
        // A disabled feature must not reserve a strip, even if its store has retained state.
        assertFalse(hasBottomStrip(store, showTabGroupsStrip = false))

        store.dispatch(TabGroupsStripAction.TabGroupCleared)
        assertFalse(hasBottomStrip(store))
        assertEquals(BrowsingTrayStyle.Adaptive, style(hasBottomStrip(store)))
    }

    @Test
    fun `real bottom tab strip and unknown group store preserve safe route`() {
        val hidden = TabGroupsStripStore()
        assertTrue(hasBottomStrip(hidden, showBottomTabStrip = true))
        assertNull(style(hasBottomStrip(hidden, showBottomTabStrip = true)))
        // The native ordinary tab strip is hidden while search is active.
        assertFalse(hasBottomStrip(hidden, showBottomTabStrip = true, isSearchActive = true))
        assertTrue(hasBottomStrip(null))
        assertFalse(hasBottomStrip(null, showTabGroupsStrip = false))
    }

    @Test
    fun `custom private and fixed toolbar styles preserve native policy`() {
        assertNull(style(hasBottomStrip = false, isCustomTab = true))
        assertNull(style(hasBottomStrip = true, knownNormalTab = false))
        assertEquals(BrowsingTrayStyle.Solid, style(hasBottomStrip = false, knownNormalTab = false))
        assertEquals(BrowsingTrayStyle.Solid, style(hasBottomStrip = false, dynamic = false))
        assertEquals(BrowsingTrayStyle.Solid, style(hasBottomStrip = false, fixedTop = true))
    }

    private fun hasBottomStrip(
        store: TabGroupsStripStore?,
        showBottomTabStrip: Boolean = false,
        isSearchActive: Boolean = false,
        showTabGroupsStrip: Boolean = true,
    ): Boolean = arfoxHasVisibleBottomStrip(
        showBottomTabStrip = showBottomTabStrip,
        isSearchActive = isSearchActive,
        showTabGroupsStrip = showTabGroupsStrip,
        tabGroupsStripState = store?.stateFlow?.value,
    )

    private fun style(
        hasBottomStrip: Boolean,
        isCustomTab: Boolean = false,
        knownNormalTab: Boolean = true,
        dynamic: Boolean = true,
        fixedTop: Boolean = false,
    ): BrowsingTrayStyle? = arfoxBrowsingTrayStyle(
        isCustomTab = isCustomTab,
        hasBottomStrip = hasBottomStrip,
        knownNormalTab = knownNormalTab,
        isDynamicToolbarEnabled = dynamic,
        shouldUseFixedTopToolbar = fixedTop,
    )
}
