/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.redux.middleware

import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.fenix.tabstray.data.TabsTrayItem
import org.mozilla.fenix.tabstray.redux.action.TabSearchAction
import org.mozilla.fenix.tabstray.redux.action.TabsTrayAction
import org.mozilla.fenix.tabstray.redux.state.TabsTrayState
import org.mozilla.fenix.tabstray.redux.state.currentLocalSearchResults
import org.mozilla.fenix.tabstray.redux.state.isLocalTabSearchActive

/**
 * [Middleware] that produces navigation side effects in response to [TabSearchAction].
 *
 * @param onSearchResultClicked Invoked with the selected [TabsTrayItem] when a search result is clicked.
 */
class TabSearchNavigationMiddleware(private val onSearchResultClicked: (TabsTrayItem.Tab) -> Unit) :
    Middleware<TabsTrayState, TabsTrayAction> {

    override fun invoke(
        store: Store<TabsTrayState, TabsTrayAction>,
        next: (TabsTrayAction) -> Unit,
        action: TabsTrayAction,
    ) {
        next(action)

        when (action) {
            is TabSearchAction.SearchResultClicked -> {
                val state = store.state
                val clicked = action.searchResult as? TabsTrayItem.Tab ?: return
                if (!state.isLocalTabSearchActive || state.tabSearchState.isSearching) return
                // An old row callback must not select a closed tab or a tab from the other mode.
                val visible = state.tabSearchState.searchResults.any {
                    it is TabsTrayItem.Tab && it.id == clicked.id && it.private == clicked.private
                }
                if (visible) {
                    state.currentLocalSearchResults(listOf(clicked))
                        .firstOrNull { it.private == clicked.private }
                        ?.let(onSearchResultClicked)
                }
            }

            else -> {} // no-op
        }
    }
}
