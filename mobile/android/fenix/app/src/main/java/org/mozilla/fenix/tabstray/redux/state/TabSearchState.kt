/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.redux.state

import androidx.compose.runtime.Immutable
import org.mozilla.fenix.tabstray.data.TabsTrayItem
import org.mozilla.fenix.tabstray.navigation.TabManagerNavDestination

/**
 * Value type that represents the state of the Tab Search feature.
 *
 * @property query The text in the search field.
 * @property searchResults The list of open tabs that match the current [query].
 * @property requestId Monotonic within this tray store, invalidating results across queries and search sessions.
 * @property isSearching Whether a nonblank query is waiting for its matching result.
 */
@Immutable
data class TabSearchState(
    val query: String = "",
    val searchResults: List<TabsTrayItem> = emptyList(),
    val requestId: Long = 0L,
    val isSearching: Boolean = false,
) {
    /** Whether to show there are no search results. */
    val showNoResults: Boolean
        get() = query.isNotEmpty() && searchResults.isEmpty() && !isSearching

    /** Reset without reusing the request identifier of any in-flight calculation. */
    internal fun reset(): TabSearchState = TabSearchState(requestId = requestId + 1)
}

/** Tab search is never a route into a locked private tray or non-local tab category. */
internal val TabsTrayState.isLocalTabSearchAllowed: Boolean
    get() = mode is TabsTrayState.Mode.Normal &&
        (selectedPage == Page.NormalTabs || (selectedPage == Page.PrivateTabs && !privateBrowsing.isLocked))

/** Search actions may only operate while the search destination is the current tray screen. */
internal val TabsTrayState.isLocalTabSearchActive: Boolean
    get() = isLocalTabSearchAllowed && backStack.lastOrNull() == TabManagerNavDestination.TabSearch

/** Native visible local tabs: retain inactive tabs and members of normal tab groups. */
internal fun TabsTrayState.searchableLocalTabs(): List<TabsTrayItem.Tab> {
    if (!isLocalTabSearchAllowed) return emptyList()
    val items = if (selectedPage == Page.PrivateTabs) {
        privateBrowsing.tabs
    } else {
        normalTabsState.items + inactiveTabs.tabs
    }
    val private = selectedPage == Page.PrivateTabs
    return items.flatMap { item ->
        when (item) {
            is TabsTrayItem.Tab -> listOf(item)
            is TabsTrayItem.TabGroup -> item.tabs
        }
    }.filter { it.private == private }
}

/** Preserve the computed order, but use current same-mode tab records and discard stale/closed matches. */
internal fun TabsTrayState.currentLocalSearchResults(results: List<TabsTrayItem>): List<TabsTrayItem.Tab> {
    if (!isLocalTabSearchActive) return emptyList()
    val query = tabSearchState.query.trim()
    if (query.isEmpty()) return emptyList()
    val byId = searchableLocalTabs().associateBy { it.id }
    return results.mapNotNull { result ->
        byId[result.id]?.takeIf { it.contains(text = query) }
    }.distinctBy { it.id }
}
