/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.redux.reducer

import org.mozilla.fenix.tabstray.redux.action.TabSearchAction
import org.mozilla.fenix.tabstray.redux.state.TabsTrayState
import org.mozilla.fenix.tabstray.redux.state.currentLocalSearchResults
import org.mozilla.fenix.tabstray.redux.state.isLocalTabSearchActive

/** Reducer for [TabSearchAction] dispatched from the Tabs Tray store. */
object TabSearchActionReducer {

    /**
     * Reduces [TabSearchAction] into a new [TabsTrayState].
     *
     * @param state The current [TabsTrayState].
     * @param action The [TabSearchAction] to reduce.
     */
    fun reduce(
        state: TabsTrayState,
        action: TabSearchAction,
    ): TabsTrayState {
        return when (action) {
            is TabSearchAction.SearchQueryChanged -> {
                if (!state.isLocalTabSearchActive) {
                    state
                } else {
                    state.copy(
                        tabSearchState = state.tabSearchState.reset().copy(
                            query = action.query,
                            isSearching = action.query.isNotBlank(),
                        ),
                    )
                }
            }

            is TabSearchAction.SearchResultsUpdated -> {
                // Async filtering can finish out of order or after leaving/reopening the search.
                // The reducer, not the worker, is the final authority on the live request.
                if (!state.isLocalTabSearchActive ||
                    !state.tabSearchState.isSearching ||
                    state.tabSearchState.requestId != action.requestId
                ) {
                    state
                } else {
                    state.copy(
                        tabSearchState = state.tabSearchState.copy(
                            searchResults = state.currentLocalSearchResults(action.results),
                            isSearching = false,
                        ),
                    )
                }
            }

            is TabSearchAction.SearchResultClicked -> {
                state
            }
        }
    }
}
