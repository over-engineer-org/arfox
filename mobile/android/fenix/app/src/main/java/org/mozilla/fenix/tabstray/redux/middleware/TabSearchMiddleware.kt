/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.redux.middleware

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.fenix.tabstray.redux.action.TabSearchAction
import org.mozilla.fenix.tabstray.redux.action.TabsTrayAction
import org.mozilla.fenix.tabstray.redux.state.TabsTrayState
import org.mozilla.fenix.tabstray.redux.state.isLocalTabSearchActive
import org.mozilla.fenix.tabstray.redux.state.searchableLocalTabs

/**
 * [Middleware] that reacts to [TabSearchAction.SearchQueryChanged].
 *
 * @param scope The [CoroutineScope] for running the tab filtering off of the main thread.
 * @param mainScope The [CoroutineScope] used for returning to the main thread.
 */
class TabSearchMiddleware(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default),
    private val mainScope: CoroutineScope = CoroutineScope(Dispatchers.Main),
) : Middleware<TabsTrayState, TabsTrayAction> {

    private var filterJob: Job? = null

    override fun invoke(
        store: Store<TabsTrayState, TabsTrayAction>,
        next: (TabsTrayAction) -> Unit,
        action: TabsTrayAction,
    ) {
        val previousRequest = store.state.tabSearchState.requestId
        next(action)
        val state = store.state
        val request = state.tabSearchState

        if (request.requestId != previousRequest) {
            filterJob?.cancel()
            filterJob = null
        }
        if (action !is TabSearchAction.SearchQueryChanged ||
            request.requestId == previousRequest ||
            !state.isLocalTabSearchActive ||
            !request.isSearching
        ) return

        // Snapshot query and mode together, before crossing coroutine dispatchers.
        filterJob = scope.launch {
            val query = request.query.trim()
            val (matchingHomepage, matchingNonHomepage) = state.searchableLocalTabs()
                .filter { it.contains(text = query) }
                .sortedByDescending { it.lastAccess }
                .partition { it.isHomepageItem }

            // Keep the native single-homepage rule and newest-first order.
            val filteredTabs = matchingHomepage.take(1) + matchingNonHomepage
            mainScope.launch {
                store.dispatch(TabSearchAction.SearchResultsUpdated(filteredTabs, request.requestId))
            }
        }
    }
}
