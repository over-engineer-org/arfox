/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import mozilla.components.browser.state.action.TabListAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.ReaderState
import mozilla.components.browser.state.state.TabSessionState
import mozilla.components.browser.state.state.createTab
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.compose.menu.data.StandardMenuItem
import mozilla.components.compose.menu.ui.MenuItemState
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.browser.ShareMenuItemProvider
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.FindInPageMenuItemProvider
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.components.menu.fake.FakeMenuHost
import org.mozilla.fenix.components.menu.store.MenuAction
import org.mozilla.fenix.components.share.ShareSource
import org.mozilla.fenix.components.usecases.ShareUseCases

@RunWith(AndroidJUnit4::class)
class ArfoxPageAvailabilityProviderTest {
    private val appStore: AppStore = mockk(relaxed = true)
    private val shareUseCases: ShareUseCases = mockk(relaxed = true)

    @Test
    fun `Home or a missing selected page shows disabled Share and Find without invoking native delegates`() = runTest {
        val tab = createTab(url = ARTICLE, id = TAB_ID)
        val homeStore = selectedStore(tab)
        assertBothDisabled(homeStore, MenuTarget.Home)
        assertBothDisabled(BrowserStore(), MenuTarget.BrowserTab)
        assertBothDisabled(selectedStore(createTab(url = "about:blank", id = TAB_ID)), MenuTarget.BrowserTab)
    }

    @Test
    fun `layout-only Preview keeps Share and Find disabled even if a normal or private article is selected`() = runTest {
        for (isPrivate in listOf(false, true)) {
            assertBothDisabled(
                selectedStore(createTab(url = ARTICLE, id = TAB_ID, private = isPrivate)),
                MenuTarget.Preview,
            )
        }
    }

    @Test
    fun `normal link preserves native Share and Find event routing and current article identity`() = runTest {
        val tab = createTab(url = ARTICLE, title = "QA article", id = TAB_ID)
        val store = selectedStore(tab)
        val share = share(store)
        val find = find(store)
        assertEquals(MenuItemState.DEFAULT, item(share).state)
        assertEquals(MenuItemState.DEFAULT, item(find).state)
        assertTrue(share.handles(MenuAction.Navigate.Share))
        assertFalse(share.handles(MenuAction.FindInPage))
        assertTrue(find.handles(MenuAction.FindInPage))
        assertFalse(find.handles(MenuAction.Navigate.Share))

        val shareMenu = FakeMenuHost()
        val findMenu = FakeMenuHost()
        share.onEvent(assertNotNull(item(share).onClickEvent), shareMenu)
        find.onEvent(assertNotNull(item(find).onClickEvent), findMenu)

        verify(exactly = 1) {
            shareUseCases.shareUrl(
                id = TAB_ID,
                url = ARTICLE,
                title = "QA article",
                source = ShareSource.BROWSER_MENU,
                isPrivate = false,
                isCustomTab = false,
                navigateToShareFragment = any(),
            )
        }
        assertTrue(shareMenu.isDismissed)
        assertTrue(findMenu.isDismissed)
        verify(exactly = 1) { appStore.dispatch(AppAction.FindInPageAction.FindInPageStarted) }
    }

    @Test
    fun `private Reader Share passes the underlying article and private flag natively`() = runTest {
        val tab = createTab(
            url = "moz-extension://reader/reader.html",
            title = "Private QA article",
            private = true,
            id = TAB_ID,
            readerState = ReaderState(active = true, activeUrl = ARTICLE),
        )
        val share = share(selectedStore(tab))
        val menu = FakeMenuHost()
        share.onEvent(assertNotNull(item(share).onClickEvent), menu)

        verify(exactly = 1) {
            shareUseCases.shareUrl(
                id = TAB_ID,
                url = ARTICLE,
                title = "Private QA article",
                source = ShareSource.BROWSER_MENU,
                isPrivate = true,
                isCustomTab = false,
                navigateToShareFragment = any(),
            )
        }
        assertTrue(menu.isDismissed)
    }

    @Test
    fun `queued Share and Find from an article cannot act after selection changes to a blank tab`() = runTest {
        val article = createTab(url = ARTICLE, id = TAB_ID)
        val blank = createTab(url = "about:blank", id = "blank")
        val store = BrowserStore(BrowserState(tabs = listOf(article, blank), selectedTabId = TAB_ID))
        val share = share(store)
        val find = find(store)
        val originalShare = assertNotNull(item(share).onClickEvent)
        val originalFind = assertNotNull(item(find).onClickEvent)
        store.dispatch(TabListAction.SelectTabAction(blank.id))
        assertEquals(blank.id, store.state.selectedTabId)

        val shareMenu = FakeMenuHost()
        val findMenu = FakeMenuHost()
        share.onEvent(originalShare, shareMenu)
        find.onEvent(originalFind, findMenu)

        assertFalse(shareMenu.isUsed)
        assertFalse(findMenu.isUsed)
        assertNoNativeActions()
    }

    @Test
    fun `inactive stale Reader original URL does not enable page actions on an internal page`() = runTest {
        val tab = createTab(
            url = "about:blank",
            id = TAB_ID,
            readerState = ReaderState(active = false, activeUrl = ARTICLE),
        )
        assertBothDisabled(selectedStore(tab), MenuTarget.BrowserTab)
    }

    @Test
    fun `active Reader without an original URL cannot share or find an extension placeholder`() = runTest {
        val tab = createTab(
            url = "moz-extension://reader/reader.html",
            id = TAB_ID,
            readerState = ReaderState(active = true, activeUrl = null),
        )
        assertBothDisabled(selectedStore(tab), MenuTarget.BrowserTab)
    }

    private fun TestScope.assertBothDisabled(store: BrowserStore, target: MenuTarget) {
        val share = share(store, target)
        val find = find(store, target)
        assertEquals(MenuItemState.DISABLED, item(share).state)
        assertEquals(MenuItemState.DISABLED, item(find).state)
        assertNull(item(share).onClickEvent)
        assertNull(item(find).onClickEvent)
        val shareMenu = FakeMenuHost()
        val findMenu = FakeMenuHost()
        share.onEvent(MenuAction.Navigate.Share, shareMenu)
        find.onEvent(MenuAction.FindInPage, findMenu)
        assertFalse(shareMenu.isUsed)
        assertFalse(findMenu.isUsed)
        assertNoNativeActions()
    }

    private fun assertNoNativeActions() {
        verify(exactly = 0) {
            shareUseCases.shareUrl(
                id = any(),
                url = any(),
                title = any(),
                source = any(),
                isPrivate = any(),
                isCustomTab = any(),
                navigateToShareFragment = any(),
            )
        }
        verify(exactly = 0) { appStore.dispatch(AppAction.FindInPageAction.FindInPageStarted) }
    }

    private fun TestScope.share(store: BrowserStore, target: MenuTarget = MenuTarget.BrowserTab) =
        ArfoxPageAvailabilityProvider(
            delegate = ShareMenuItemProvider(store, target, shareUseCases),
            browserStore = store,
            target = target,
            scope = backgroundScope,
        )

    private fun TestScope.find(store: BrowserStore, target: MenuTarget = MenuTarget.BrowserTab) =
        ArfoxPageAvailabilityProvider(
            delegate = FindInPageMenuItemProvider(appStore, target),
            browserStore = store,
            target = target,
            scope = backgroundScope,
        )

    private fun selectedStore(tab: TabSessionState) =
        BrowserStore(BrowserState(tabs = listOf(tab), selectedTabId = tab.id))

    private fun item(provider: MenuItemProvider) = provider.itemsFlow.value.single() as StandardMenuItem

    private companion object {
        const val TAB_ID = "arfox-qa-tab"
        const val ARTICLE = "https://example.invalid/article?fixture=alpha#section"
    }
}
