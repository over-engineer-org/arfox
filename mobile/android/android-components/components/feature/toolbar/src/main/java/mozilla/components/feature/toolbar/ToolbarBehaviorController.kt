/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.feature.toolbar

import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map
import mozilla.components.browser.state.action.ContentAction
import mozilla.components.browser.state.selector.findCustomTabOrSelectedTab
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.toolbar.ScrollableToolbar
import mozilla.components.lib.state.ext.flowScoped

/**
 * Controls how a dynamic toolbar should behave based on the current tab state.
 *
 * Responsible to enforce the following:
 * - toolbar should not be scrollable if the page has not finished loading
 */
class ToolbarBehaviorController(
    private val toolbar: ScrollableToolbar,
    private val store: BrowserStore,
    private val customTabId: String? = null,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main,
) {
    @VisibleForTesting internal var updatesScope: CoroutineScope? = null

    /** Starts listening for changes in the current tab and updates how the toolbar should behave. */
    fun start() {
        updatesScope =
            store.flowScoped(dispatcher = mainDispatcher) { flow ->
                var expandedLoadingTabId: String? = null
                flow
                    .map { state ->
                        state.findCustomTabOrSelectedTab(customTabId)
                    }
                    .collect { state ->
                        if (state == null) {
                            expandedLoadingTabId = null
                            return@collect
                        }

                        val loading = state.content.loading
                        if (state.content.showToolbarAsExpanded) {
                            expandToolbar()
                            // An explicit request also fulfils expansion for the current loading episode.
                            expandedLoadingTabId = state.id.takeIf { loading }
                            store.dispatch(ContentAction.UpdateExpandedToolbarStateAction(state.id, false))
                            return@collect
                        }

                        if (loading) {
                            // Progress/title emissions during the same load must not restart the animation.
                            if (expandedLoadingTabId != state.id) {
                                expandedLoadingTabId = state.id
                                expandToolbar()
                            }
                            disableScrolling()
                        } else {
                            expandedLoadingTabId = null
                            // Retry the cheap native scrolling state: enabling can be deferred by the IME
                            // or a newly created toolbar behavior, independently of BrowserState.
                            enableScrolling()
                        }
                    }
            }
    }

    /** Stop listening for changes in the current tab. */
    fun stop() {
        updatesScope?.cancel()
    }

    @VisibleForTesting
    internal fun expandToolbar() {
        toolbar.expand()
    }

    @VisibleForTesting
    internal fun disableScrolling() {
        toolbar.disableScrolling()
    }

    @VisibleForTesting
    internal fun enableScrolling() {
        toolbar.enableScrolling()
    }
}
