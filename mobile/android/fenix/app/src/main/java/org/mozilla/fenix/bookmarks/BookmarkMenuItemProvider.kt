/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.bookmarks

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.compose.base.text.Text
import mozilla.components.compose.menu.data.MenuItem
import mozilla.components.compose.menu.data.MenuItemTitle
import mozilla.components.compose.menu.data.StandardMenuItem
import mozilla.components.compose.menu.store.MenuEvent
import mozilla.components.compose.menu.ui.MenuItemIconRes
import mozilla.components.compose.menu.ui.MenuItemState
import mozilla.components.concept.storage.BookmarksStorage
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.NavGraphDirections
import org.mozilla.fenix.R
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.appstate.AppAction.BookmarkAction
import org.mozilla.fenix.components.bookmarks.BookmarksUseCase
import org.mozilla.fenix.components.menu.MenuHost
import org.mozilla.fenix.components.menu.MenuItemProvider
import org.mozilla.fenix.components.menu.MenuTarget
import org.mozilla.fenix.components.menu.middleware.getTabUrl
import org.mozilla.fenix.components.menu.store.MenuAction
import org.mozilla.fenix.components.metrics.MetricsUtils

/**
 * [MenuItemProvider] for the menu item allowing to bookmark the current page, or to edit the bookmark it already has.
 *
 * @param browserStore [BrowserStore] allowing to integrate with the current open tabs.
 * @param target [MenuTarget] for which this menu item would be shown for.
 * @param bookmarksStorage [BookmarksStorage] used to check whether that page is already bookmarked.
 * @param addBookmark [BookmarksUseCase.AddBookmarksUseCase] for bookmarking the current page.
 * @param appStore [AppStore] for informing the rest of the application about a new bookmark.
 * @param scope [CoroutineScope] tied to the lifetime of the menu, on which to observe the page and await storage work.
 * @param applicationScope [CoroutineScope] tied to the lifetime of the application, on which to query and add the
 *   bookmarks, since that cannot be interrupted.
 */
class BookmarkMenuItemProvider(
    private val browserStore: BrowserStore,
    private val target: MenuTarget,
    bookmarksStorage: BookmarksStorage,
    private val addBookmark: BookmarksUseCase.AddBookmarksUseCase,
    private val appStore: AppStore,
    private val scope: CoroutineScope,
    private val applicationScope: CoroutineScope,
) : MenuItemProvider {
    private data class BookmarkPage(
        val sessionId: String,
        val url: String,
        val privateMode: Boolean,
    )

    private data class ResolvedBookmark(val page: BookmarkPage, val guid: String)

    private val pages = browserStore.stateFlow.map(::bookmarkPage).distinctUntilChanged()
    private val resolvedBookmark = MutableStateFlow<ResolvedBookmark?>(null)

    // Offer bookmarking without waiting for disk, but only show an Edit action for the live page.
    override val itemsFlow: StateFlow<List<MenuItem>> =
        when (target) {
            MenuTarget.CustomizeMenu -> MutableStateFlow<List<MenuItem>>(listOf(DEFAULT_MENU_ITEM)).asStateFlow()
            MenuTarget.Preview ->
                MutableStateFlow<List<MenuItem>>(
                    listOf(DEFAULT_MENU_ITEM.copy(onClickEvent = MenuAction.AddBookmark))
                ).asStateFlow()
            MenuTarget.Home -> MutableStateFlow<List<MenuItem>>(emptyList()).asStateFlow()
            MenuTarget.BrowserTab, is MenuTarget.CustomTab ->
                combine(pages, resolvedBookmark, ::itemsForPage).stateIn(
                    scope = scope,
                    started = SharingStarted.Eagerly,
                    initialValue = itemsForPage(bookmarkPage(browserStore.state), null),
                )
        }

    init {
        if (target == MenuTarget.BrowserTab || target is MenuTarget.CustomTab) {
            scope.launch {
                pages.collect { page ->
                    resolvedBookmark.value = null
                    if (page == null) return@collect

                    // Keep non-interruptible storage work on the application scope, without retaining
                    // this menu/provider. The menu-scoped serial collector lets StateFlow conflate redirects.
                    val url = page.url
                    val guid = applicationScope.async {
                        bookmarksStorage.getBookmarksWithUrl(url).getOrDefault(emptyList())
                            .firstOrNull { it.url == url }?.guid
                    }.await()
                    if (guid != null && bookmarkPage(browserStore.state) == page) {
                        resolvedBookmark.value = ResolvedBookmark(page, guid)
                    }
                }
            }
        }
    }

    private fun bookmarkPage(state: BrowserState): BookmarkPage? {
        val tab = target.browserSessionFrom(state) ?: return null
        val url = tab.getTabUrl() ?: return null
        return BookmarkPage(tab.id, url, tab.content.private)
    }

    private fun itemsForPage(page: BookmarkPage?, resolved: ResolvedBookmark?): List<MenuItem> =
        when {
            page == null -> emptyList()
            resolved?.page == page -> listOf(editBookmarkItem(resolved.guid))
            else -> listOf(DEFAULT_MENU_ITEM.copy(onClickEvent = MenuAction.AddBookmark))
        }

    override fun handles(event: MenuEvent) =
        target != MenuTarget.Preview && (event == MenuAction.AddBookmark || event is MenuAction.Navigate.EditBookmark)

    override fun onEvent(event: MenuEvent, menu: MenuHost) {
        when (event) {
            MenuAction.AddBookmark -> bookmarkCurrentPage(menu)
            is MenuAction.Navigate.EditBookmark -> {
                val guidToEdit = event.guidToEdit ?: return
                val resolved = resolvedBookmark.value ?: return
                // The row/event can outlive a state update or redirect; never edit another page's bookmark.
                if (resolved.guid != guidToEdit || resolved.page != bookmarkPage(browserStore.state)) return
                menu.navigate(
                    NavGraphDirections.actionGlobalBookmarkEditFragment(
                        guidToEdit = guidToEdit,
                        requiresSnackbarPaddingForToolbar = true,
                    )
                )
            }
            else -> Unit
        }
    }

    private fun bookmarkCurrentPage(menu: MenuHost) {
        val tab = target.browserSessionFrom(browserStore.state) ?: return
        val url = tab.getTabUrl() ?: return
        val title = tab.content.title

        scope.launch {
            // Saving a bookmark will run until completion even if the coroutine is canceled, so the work outliving the
            // menu must not reference this provider, which would otherwise be leaked while waiting for it.
            val addBookmark = addBookmark
            val result = applicationScope.async { addBookmark(url = url, title = title) }.await()

            appStore.dispatch(
                BookmarkAction.BookmarkAdded(
                    guidToEdit = result.guidToEdit,
                    parentNode = result.parentNode,
                    source = MetricsUtils.BookmarkAction.Source.MENU_DIALOG,
                )
            )
            menu.dismiss()
        }
    }

    companion object {
        private val DEFAULT_MENU_ITEM =
            StandardMenuItem(
                title = MenuItemTitle(Text.Resource(R.string.browser_menu_bookmark_this_page_2)),
                icon = MenuItemIconRes(iconsR.drawable.mozac_ic_bookmark_24),
            )
    }
}

private fun editBookmarkItem(guidToEdit: String) =
    StandardMenuItem(
        title = MenuItemTitle(Text.Resource(R.string.browser_menu_edit_bookmark)),
        icon = MenuItemIconRes(iconsR.drawable.mozac_ic_bookmark_fill_24),
        onClickEvent = MenuAction.Navigate.EditBookmark(guidToEdit = guidToEdit),
        state = MenuItemState.ACTIVE,
    )
