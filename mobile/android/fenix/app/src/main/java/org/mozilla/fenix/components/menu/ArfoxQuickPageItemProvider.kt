/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu

import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import mozilla.components.browser.state.ext.getUrl
import mozilla.components.browser.state.state.TabSessionState
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.compose.base.text.Text
import mozilla.components.compose.menu.data.MenuItem
import mozilla.components.compose.menu.data.MenuItemTitle
import mozilla.components.compose.menu.data.StandardMenuItem
import mozilla.components.compose.menu.store.MenuEvent
import mozilla.components.compose.menu.ui.MenuItemIconRes
import mozilla.components.compose.menu.ui.MenuItemState
import mozilla.components.support.utils.ClipboardHandler
import mozilla.components.ui.icons.R as iconsR
import mozilla.telemetry.glean.private.NoExtras
import org.mozilla.fenix.GleanMetrics.Events
import org.mozilla.fenix.GleanMetrics.ReaderMode
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.ShareMenuItemProvider
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.appstate.AppAction

internal enum class ArfoxQuickPageAction { Reader, Copy }

/** The displayed page identity, not just the selected-tab ID. Never print its potentially private URLs. */
internal data class ArfoxPageActionOwner(
    private val tabId: String,
    private val contentUrl: String,
    private val pageUrl: String?,
    private val privateTab: Boolean,
    private val readerActive: Boolean,
) {
    override fun toString() = "ArfoxPageActionOwner"

    companion object {
        fun from(tab: TabSessionState) = ArfoxPageActionOwner(
            tabId = tab.id,
            contentUrl = tab.content.url,
            pageUrl = tab.getUrl(),
            privateTab = tab.content.private,
            readerActive = tab.readerState.active,
        )
    }
}

internal data class ArfoxQuickPageEvent(
    val action: ArfoxQuickPageAction,
    val owner: ArfoxPageActionOwner,
) : MenuEvent

/** Keeps native event routing and telemetry while binding the rendered row to its page. */
internal data class ArfoxBoundPageEvent(
    val nativeEvent: MenuEvent,
    val owner: ArfoxPageActionOwner,
) : MenuEvent {
    override fun toString() = "ArfoxBoundPageEvent"
}

/** Supplies the two additional controls through the native menu provider/event router. */
internal class ArfoxQuickPageItemProvider(
    private val action: ArfoxQuickPageAction,
    private val target: MenuTarget,
    private val browserStore: BrowserStore,
    private val appStore: AppStore,
    private val clipboard: () -> ClipboardHandler,
    scope: CoroutineScope,
) : MenuItemProvider {
    private fun currentTab() = target.browserSessionFrom(browserStore.state) as? TabSessionState

    private fun item(tab: TabSessionState?): StandardMenuItem {
        val readerActive = tab?.readerState?.active == true
        val pageUrl = arfoxPageUrl(tab?.getUrl())
        val enabled = when (action) {
            ArfoxQuickPageAction.Reader -> arfoxReaderEnabled(pageUrl, tab?.readerState?.readerable == true, readerActive)
            ArfoxQuickPageAction.Copy -> pageUrl != null
        }
        val label = when (action) {
            ArfoxQuickPageAction.Reader ->
                if (readerActive) R.string.browser_menu_read_close else R.string.browser_menu_read
            ArfoxQuickPageAction.Copy -> R.string.arfox_menu_copy_link
        }
        val icon = when (action) {
            ArfoxQuickPageAction.Reader ->
                if (readerActive) iconsR.drawable.mozac_ic_reader_view_fill_24 else iconsR.drawable.mozac_ic_reader_view_24
            ArfoxQuickPageAction.Copy -> iconsR.drawable.mozac_ic_copy_24
        }
        return StandardMenuItem(
            title = MenuItemTitle(Text.Resource(label)),
            icon = MenuItemIconRes(icon),
            onClickEvent = if (enabled && tab != null) {
                ArfoxQuickPageEvent(action, ArfoxPageActionOwner.from(tab))
            } else {
                null
            },
            state = when {
                !enabled -> MenuItemState.DISABLED
                action == ArfoxQuickPageAction.Reader && readerActive -> MenuItemState.ACTIVE
                else -> MenuItemState.DEFAULT
            },
        )
    }

    override val itemsFlow: StateFlow<List<MenuItem>> = browserStore.stateFlow
        .map { listOf(item(target.browserSessionFrom(it) as? TabSessionState)) }
        .stateIn(scope, SharingStarted.Eagerly, listOf(item(currentTab())))

    override fun handles(event: MenuEvent): Boolean = event is ArfoxQuickPageEvent && event.action == action

    override fun onEvent(event: MenuEvent, menu: MenuHost) {
        val clicked = event as? ArfoxQuickPageEvent ?: return
        val tab = currentTab()?.takeIf { ArfoxPageActionOwner.from(it) == clicked.owner } ?: return
        if (clicked.action != action || item(tab).onClickEvent == null) return
        when (action) {
            ArfoxQuickPageAction.Reader -> {
                val active = tab.readerState.active
                menu.dismiss()
                if (active) {
                    ReaderMode.closed.record(NoExtras())
                    appStore.dispatch(AppAction.ReaderViewAction.ReaderViewDismissed)
                } else {
                    ReaderMode.opened.record(NoExtras())
                    appStore.dispatch(AppAction.ReaderViewAction.ReaderViewStarted)
                }
            }
            ArfoxQuickPageAction.Copy -> {
                val url = arfoxPageUrl(tab.getUrl()) ?: return
                Events.copyUrlTapped.record(NoExtras())
                val clipboardHandler = clipboard()
                if (tab.content.private) clipboardHandler.sensitiveText = url else clipboardHandler.text = url
                menu.dismiss()
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                    appStore.dispatch(AppAction.UrlCopiedToClipboard)
                }
            }
        }
    }
}

/** The native Share and Find providers remain responsible for actions and telemetry.
 * Their fixed new positions also appear disabled on the empty home screen. */
internal class ArfoxPageAvailabilityProvider(
    private val delegate: MenuItemProvider,
    private val browserStore: BrowserStore,
    private val target: MenuTarget,
    scope: CoroutineScope,
) : MenuItemProvider {
    private fun canAct(tab: TabSessionState?): Boolean {
        val url = tab?.getUrl()
        return arfoxPageActionAvailable(url)
    }

    private fun guardItems(items: List<MenuItem>, tab: TabSessionState?): List<MenuItem> =
        items.map { item ->
            if (item !is StandardMenuItem) return@map item
            if (tab == null || !canAct(tab)) {
                item.copy(onClickEvent = null, state = MenuItemState.DISABLED)
            } else {
                item.copy(
                    onClickEvent = item.onClickEvent?.let { event ->
                        ArfoxBoundPageEvent(event, ArfoxPageActionOwner.from(tab))
                    },
                )
            }
        }

    override val itemsFlow: StateFlow<List<MenuItem>> = combine(delegate.itemsFlow, browserStore.stateFlow) { items, state ->
        guardItems(items, target.browserSessionFrom(state) as? TabSessionState)
    }.stateIn(
        scope,
        SharingStarted.Eagerly,
        guardItems(delegate.itemsFlow.value, target.browserSessionFrom(browserStore.state) as? TabSessionState),
    )

    override fun handles(event: MenuEvent): Boolean =
        event is ArfoxBoundPageEvent && delegate.handles(event.nativeEvent)

    override fun onEvent(event: MenuEvent, menu: MenuHost) {
        val clicked = event as? ArfoxBoundPageEvent ?: return
        val tab = target.browserSessionFrom(browserStore.state) as? TabSessionState ?: return
        if (!delegate.handles(clicked.nativeEvent) || !canAct(tab) ||
            ArfoxPageActionOwner.from(tab) != clicked.owner
        ) return

        // Native Share normally resolves the selected tab at event time. Pass our validated
        // immutable snapshot instead of reading selection a second time. Find still starts
        // the native current-page feature; this guard covers its menu dispatch boundary.
        if (delegate is ShareMenuItemProvider) {
            delegate.shareSession(tab, menu)
        } else {
            delegate.onEvent(clicked.nativeEvent, menu)
        }
    }
}
