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
import mozilla.components.browser.state.action.ContentAction
import mozilla.components.browser.state.action.ReaderAction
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
import org.mozilla.fenix.NavGraphDirections
import org.mozilla.fenix.browser.ShareMenuItemProvider
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.FindInPageMenuItemProvider
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.components.menu.fake.FakeMenuHost
import org.mozilla.fenix.components.menu.store.MenuAction
import org.mozilla.fenix.components.share.ShareSource
import org.mozilla.fenix.components.usecases.ShareUseCases
import org.mozilla.fenix.settings.SettingsMenuItemProvider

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
        val shareEvent = assertNotNull(item(share).onClickEvent)
        val findEvent = assertNotNull(item(find).onClickEvent)
        assertTrue(share.handles(shareEvent))
        assertFalse(share.handles(findEvent))
        assertTrue(find.handles(findEvent))
        assertFalse(find.handles(shareEvent))
        assertFalse(share.handles(MenuAction.Navigate.Share))
        assertFalse(find.handles(MenuAction.FindInPage))

        val shareMenu = FakeMenuHost()
        val findMenu = FakeMenuHost()
        share.onEvent(shareEvent, shareMenu)
        find.onEvent(findEvent, findMenu)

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
    fun `unbound native actions cannot bypass the guarded rows on eligible pages`() = runTest {
        val store = selectedStore(createTab(url = ARTICLE, id = TAB_ID))
        val shareMenu = FakeMenuHost()
        val findMenu = FakeMenuHost()
        share(store).onEvent(MenuAction.Navigate.Share, shareMenu)
        find(store).onEvent(MenuAction.FindInPage, findMenu)
        assertFalse(shareMenu.isUsed)
        assertFalse(findMenu.isUsed)
        assertNoNativeActions()
    }

    @Test
    fun `queued Share and Find do not act on another eligible normal or private tab`() = runTest {
        for (originalPrivate in listOf(false, true)) {
            // Even an identical URL in another tab is not the displayed page owner.
            val old = createTab(url = ARTICLE, id = TAB_ID, private = originalPrivate)
            val replacement = createTab(url = ARTICLE, id = "replacement", private = !originalPrivate)
            val store = BrowserStore(BrowserState(tabs = listOf(old, replacement), selectedTabId = old.id))
            val share = share(store)
            val find = find(store)
            val shareEvent = assertNotNull(item(share).onClickEvent)
            val findEvent = assertNotNull(item(find).onClickEvent)
            store.dispatch(TabListAction.SelectTabAction(replacement.id))
            assertEquals(replacement.id, store.state.selectedTabId)

            val shareMenu = FakeMenuHost()
            val findMenu = FakeMenuHost()
            share.onEvent(shareEvent, shareMenu)
            find.onEvent(findEvent, findMenu)
            assertFalse(shareMenu.isUsed)
            assertFalse(findMenu.isUsed)
        }
        assertNoNativeActions()
    }

    @Test
    fun `queued Share and Find do not act after a same-tab URL or Reader transition`() = runTest {
        for (readerTransition in listOf(false, true)) {
            val old = createTab(
                url = ARTICLE,
                id = TAB_ID,
                readerState = ReaderState(readerable = true, active = false, activeUrl = ARTICLE),
            )
            val store = selectedStore(old)
            val share = share(store)
            val find = find(store)
            val shareEvent = assertNotNull(item(share).onClickEvent)
            val findEvent = assertNotNull(item(find).onClickEvent)
            if (readerTransition) {
                store.dispatch(ReaderAction.UpdateReaderActiveAction(TAB_ID, true))
                assertTrue(store.state.tabs.single().readerState.active)
            } else {
                store.dispatch(ContentAction.UpdateUrlAction(TAB_ID, NEW_PAGE))
                assertEquals(NEW_PAGE, store.state.tabs.single().content.url)
            }

            val shareMenu = FakeMenuHost()
            val findMenu = FakeMenuHost()
            share.onEvent(shareEvent, shareMenu)
            find.onEvent(findEvent, findMenu)
            assertFalse(shareMenu.isUsed)
            assertFalse(findMenu.isUsed)
        }
        assertNoNativeActions()
    }

    @Test
    fun `fresh emitted rows still route after a selection change`() = runTest {
        val old = createTab(url = ARTICLE, id = TAB_ID)
        val replacement = createTab(url = NEW_PAGE, id = "replacement", private = true)
        val store = BrowserStore(BrowserState(tabs = listOf(old, replacement), selectedTabId = old.id))
        val share = share(store)
        val find = find(store)
        val oldShare = assertNotNull(item(share).onClickEvent)
        store.dispatch(TabListAction.SelectTabAction(replacement.id))
        testScheduler.runCurrent()

        val newShare = assertNotNull(item(share).onClickEvent)
        assertTrue(oldShare != newShare)
        val shareMenu = FakeMenuHost()
        val findMenu = FakeMenuHost()
        share.onEvent(newShare, shareMenu)
        find.onEvent(assertNotNull(item(find).onClickEvent), findMenu)
        verify(exactly = 1) {
            shareUseCases.shareUrl(
                id = replacement.id,
                url = NEW_PAGE,
                title = replacement.content.title,
                source = ShareSource.BROWSER_MENU,
                isPrivate = true,
                isCustomTab = false,
                navigateToShareFragment = any(),
            )
        }
        verify(exactly = 1) { appStore.dispatch(AppAction.FindInPageAction.FindInPageStarted) }
        assertTrue(shareMenu.isDismissed)
        assertTrue(findMenu.isDismissed)
    }

    @Test
    fun `native Share accepts a validated immutable session without resolving a newer selection`() = runTest {
        val old = createTab(url = ARTICLE, title = "Original", id = TAB_ID, private = true)
        val next = createTab(url = NEW_PAGE, id = "replacement")
        val store = BrowserStore(BrowserState(tabs = listOf(old, next), selectedTabId = old.id))
        val provider = ShareMenuItemProvider(store, MenuTarget.BrowserTab, shareUseCases)
        store.dispatch(TabListAction.SelectTabAction(next.id))
        val menu = FakeMenuHost()

        provider.shareSession(old, menu)

        verify(exactly = 1) {
            shareUseCases.shareUrl(
                id = TAB_ID,
                url = ARTICLE,
                title = "Original",
                source = ShareSource.BROWSER_MENU,
                isPrivate = true,
                isCustomTab = false,
                navigateToShareFragment = any(),
            )
        }
        assertTrue(menu.isDismissed)
    }

    @Test
    fun `page owner and bound events do not print private identifiers or URLs`() = runTest {
        val tab = createTab(url = ARTICLE, id = TAB_ID, private = true)
        val share = share(selectedStore(tab))
        val event = assertNotNull(item(share).onClickEvent)
        val owner = ArfoxPageActionOwner.from(tab)
        assertEquals("ArfoxPageActionOwner", owner.toString())
        assertEquals("ArfoxBoundPageEvent", event.toString())
        assertFalse(item(share).toString().contains(ARTICLE))
        assertFalse(item(share).toString().contains(TAB_ID))
    }

    @Test
    fun `global Browser settings remains independent from selected page and guarded events`() = runTest {
        val old = createTab(url = ARTICLE, id = TAB_ID)
        val replacement = createTab(url = NEW_PAGE, id = "replacement", private = true)
        val store = BrowserStore(BrowserState(tabs = listOf(old, replacement), selectedTabId = old.id))
        val share = share(store)
        val find = find(store)
        val settings = SettingsMenuItemProvider(MenuTarget.BrowserTab)
        val settingsEvent = assertNotNull(item(settings).onClickEvent)
        store.dispatch(TabListAction.SelectTabAction(replacement.id))

        assertFalse(share.handles(settingsEvent))
        assertFalse(find.handles(settingsEvent))
        val menu = FakeMenuHost()
        settings.onEvent(settingsEvent, menu)
        assertEquals(NavGraphDirections.actionGlobalSettingsFragment(), menu.directions)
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
        const val NEW_PAGE = "https://example.invalid/other?fixture=beta"
    }
}
