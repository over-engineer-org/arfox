/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.toolbar

import mozilla.components.compose.browser.toolbar.concept.Action.TabCounterAction
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mozilla.fenix.R
import org.mozilla.fenix.home.toolbar.TabCounterInteractions as HomeInteractions
import org.mozilla.fenix.home.toolbar.arfoxHomeBottomDock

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
}
