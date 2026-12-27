/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.redux.reducer

import mozilla.components.browser.state.state.createTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.tabstray.data.TabsTrayItem
import org.mozilla.fenix.tabstray.navigation.TabManagerNavDestination
import org.mozilla.fenix.tabstray.redux.action.TabSearchAction
import org.mozilla.fenix.tabstray.redux.state.TabSearchState
import org.mozilla.fenix.tabstray.redux.state.TabsTrayState

class TabSearchReducerTest {
    private val normalA = TabsTrayItem.Tab(tab = createTab("https://mozilla.org", id = "normal-a"))
    private val normalB = TabsTrayItem.Tab(tab = createTab("https://developer.mozilla.org", id = "normal-b"))

    private fun searchingState(search: TabSearchState, tabs: List<TabsTrayItem.Tab> = listOf(normalA, normalB)) =
        TabsTrayState(
            normalTabsState = TabsTrayState.NormalTabsState(items = tabs),
            tabSearchState = search,
            backStack = listOf(TabManagerNavDestination.Root, TabManagerNavDestination.TabSearch),
        )

    @Test
    fun `WHEN SearchQueryChanged THEN query advances and previous results cannot be selected`() {
        val initial = searchingState(TabSearchState(query = "old query", searchResults = listOf(normalA)))
        val result = TabSearchActionReducer.reduce(initial, TabSearchAction.SearchQueryChanged("new query"))

        assertEquals("new query", result.tabSearchState.query)
        assertEquals(initial.tabSearchState.requestId + 1, result.tabSearchState.requestId)
        assertTrue(result.tabSearchState.searchResults.isEmpty())
        assertTrue(result.tabSearchState.isSearching)
        assertFalse(result.tabSearchState.showNoResults)
    }

    @Test
    fun `WHEN current SearchResultsUpdated arrives THEN query is preserved and matching tabs are updated`() {
        val initial = searchingState(TabSearchState(query = "mozilla", requestId = 4, isSearching = true))
        val results = listOf(normalA, normalB)
        val result = TabSearchActionReducer.reduce(initial, TabSearchAction.SearchResultsUpdated(results, requestId = 4))

        assertEquals(initial.copy(tabSearchState = initial.tabSearchState.copy(searchResults = results, isSearching = false)), result)
    }

    @Test
    fun `WHEN current search completes with empty results THEN state reflects no results`() {
        val initial = searchingState(TabSearchState(query = "mozilla", requestId = 7, isSearching = true))
        val result = TabSearchActionReducer.reduce(initial, TabSearchAction.SearchResultsUpdated(emptyList(), requestId = 7))

        assertTrue(result.tabSearchState.searchResults.isEmpty())
        assertTrue(result.tabSearchState.showNoResults)
        assertFalse(result.tabSearchState.isSearching)
    }

    @Test
    fun `WHEN older results arrive after new query completes THEN ignore them`() {
        val initial = searchingState(TabSearchState(query = "developer", requestId = 2, isSearching = true))
        val current = TabSearchActionReducer.reduce(initial, TabSearchAction.SearchResultsUpdated(listOf(normalB), 2))
        val late = TabSearchActionReducer.reduce(current, TabSearchAction.SearchResultsUpdated(listOf(normalA), 1))

        assertEquals(current, late)
        assertEquals(listOf(normalB), late.tabSearchState.searchResults)
    }

    @Test
    fun `WHEN matched tab closes before results arrive THEN keep only live matching tabs`() {
        val initial = searchingState(
            TabSearchState(query = "mozilla", requestId = 3, isSearching = true),
            tabs = listOf(normalB),
        )
        val result = TabSearchActionReducer.reduce(
            initial,
            TabSearchAction.SearchResultsUpdated(listOf(normalA, normalB), 3),
        )

        assertEquals(listOf(normalB), result.tabSearchState.searchResults)
    }

    @Test
    fun `WHEN results arrive outside search destination THEN ignore them`() {
        val initial = searchingState(TabSearchState(query = "mozilla", requestId = 3, isSearching = true))
            .copy(backStack = listOf(TabManagerNavDestination.Root))
        val result = TabSearchActionReducer.reduce(initial, TabSearchAction.SearchResultsUpdated(listOf(normalA), 3))

        assertEquals(initial, result)
    }

    @Test
    fun `WHEN SearchResultClicked THEN state is unchanged`() {
        val initial = searchingState(TabSearchState(query = "mozilla", searchResults = listOf(normalA)))
        assertEquals(initial, TabSearchActionReducer.reduce(initial, TabSearchAction.SearchResultClicked(normalA)))
    }
}
