/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.redux.middleware

import kotlinx.coroutines.test.runTest
import mozilla.components.browser.state.state.createTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mozilla.fenix.tabstray.data.TabsTrayItem
import org.mozilla.fenix.tabstray.navigation.TabManagerNavDestination
import org.mozilla.fenix.tabstray.redux.action.TabSearchAction
import org.mozilla.fenix.tabstray.redux.state.Page
import org.mozilla.fenix.tabstray.redux.state.TabSearchState
import org.mozilla.fenix.tabstray.redux.state.TabsTrayState
import org.mozilla.fenix.tabstray.redux.store.TabsTrayStore

class TabSearchNavigationMiddlewareTest {
    private val clickedTab = TabsTrayItem.Tab(tab = createTab(url = "https://mozilla.org", id = "normal"))

    private fun stateWithResult(
        live: List<TabsTrayItem.Tab>,
        visible: TabsTrayItem.Tab = clickedTab,
    ) = TabsTrayState(
        normalTabsState = TabsTrayState.NormalTabsState(items = live),
        tabSearchState = TabSearchState(query = "mozilla", searchResults = listOf(visible)),
        backStack = listOf(TabManagerNavDestination.Root, TabManagerNavDestination.TabSearch),
    )

    private fun store(state: TabsTrayState, callback: (TabsTrayItem.Tab) -> Unit) = TabsTrayStore(
        initialState = state,
        middlewares = listOf(TabSearchNavigationMiddleware(onSearchResultClicked = callback)),
    )

    @Test
    fun `WHEN SearchResultClicked THEN invoke onSearchResultSelected with clicked live tab`() = runTest {
        var receivedTab: TabsTrayItem.Tab? = null
        val store = store(stateWithResult(listOf(clickedTab))) { receivedTab = it }

        store.dispatch(TabSearchAction.SearchResultClicked(clickedTab))

        assertEquals(clickedTab, receivedTab)
    }

    @Test
    fun `WHEN clicked row is stale but tab still matches THEN pass latest live tab record`() = runTest {
        var receivedTab: TabsTrayItem.Tab? = null
        val updatedTab = clickedTab.copy(title = "Mozilla updated")
        val store = store(stateWithResult(listOf(updatedTab))) { receivedTab = it }

        store.dispatch(TabSearchAction.SearchResultClicked(clickedTab))

        assertEquals(updatedTab, receivedTab)
    }

    @Test
    fun `WHEN clicked result no longer exists THEN do not navigate`() = runTest {
        var receivedTab: TabsTrayItem.Tab? = null
        val store = store(stateWithResult(emptyList())) { receivedTab = it }

        store.dispatch(TabSearchAction.SearchResultClicked(clickedTab))

        assertNull(receivedTab)
    }

    @Test
    fun `WHEN stale normal row is clicked on private page THEN do not navigate`() = runTest {
        var receivedTab: TabsTrayItem.Tab? = null
        val privateTab = TabsTrayItem.Tab(tab = createTab(url = "https://mozilla.org", id = "private", private = true))
        val state = stateWithResult(listOf(clickedTab)).copy(
            selectedPage = Page.PrivateTabs,
            privateBrowsing = TabsTrayState.PrivateBrowsingState(tabs = listOf(privateTab)),
        )
        val store = store(state) { receivedTab = it }

        store.dispatch(TabSearchAction.SearchResultClicked(clickedTab))

        assertNull(receivedTab)
    }

    @Test
    fun `WHEN result click arrives after search destination closed THEN do not navigate`() = runTest {
        var receivedTab: TabsTrayItem.Tab? = null
        val state = stateWithResult(listOf(clickedTab)).copy(backStack = listOf(TabManagerNavDestination.Root))
        val store = store(state) { receivedTab = it }

        store.dispatch(TabSearchAction.SearchResultClicked(clickedTab))

        assertNull(receivedTab)
    }
}
