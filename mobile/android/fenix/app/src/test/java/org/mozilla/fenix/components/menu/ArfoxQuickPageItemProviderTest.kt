/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu

import android.content.ClipboardManager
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
import mozilla.components.compose.base.text.Text
import mozilla.components.compose.menu.data.MenuItemTitle
import mozilla.components.compose.menu.data.StandardMenuItem
import mozilla.components.compose.menu.ui.MenuItemState
import mozilla.components.support.test.robolectric.testContext
import mozilla.components.support.utils.ClipboardHandler
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.GleanMetrics.Events
import org.mozilla.fenix.GleanMetrics.ReaderMode
import org.mozilla.fenix.R
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.components.menu.fake.FakeMenuHost
import org.mozilla.fenix.helpers.FenixGleanTestRule
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class ArfoxQuickPageItemProviderTest {
    @get:Rule val gleanRule = FenixGleanTestRule(testContext)

    private val appStore: AppStore = mockk(relaxed = true)
    private val mockClipboard: ClipboardHandler = mockk(relaxed = true)

    @Test
    fun `empty Home and unsupported pages keep the two tiles disabled`() = runTest {
        val validTab = createTab(url = ARTICLE, id = TAB_ID, readerState = ReaderState(readerable = true))
        val homeStore = selectedStore(validTab)
        for (action in ArfoxQuickPageAction.entries) {
            val homeProvider = provider(action, homeStore, target = MenuTarget.Home)
            assertDisabled(homeProvider)
            assertDisabled(provider(action, BrowserStore()))

            for (url in listOf("about:blank", "about:home", "javascript:void(0)", "https:broken")) {
                val invalidTab = createTab(url = url, id = TAB_ID, readerState = ReaderState(readerable = true))
                assertDisabled(provider(action, selectedStore(invalidTab)))
            }
        }
    }

    @Test
    fun `Preview Reader and Copy never act on a selected normal or private article`() = runTest {
        var clipboardRequests = 0
        for (isPrivate in listOf(false, true)) {
            val tab = createTab(
                url = ARTICLE,
                id = TAB_ID,
                private = isPrivate,
                readerState = ReaderState(readerable = true),
            )
            for (action in ArfoxQuickPageAction.entries) {
                val preview = provider(action, selectedStore(tab), target = MenuTarget.Preview, clipboard = {
                    clipboardRequests++
                    mockClipboard
                })
                assertDisabled(preview)
                val menu = FakeMenuHost()
                preview.onEvent(ArfoxQuickPageEvent(action, ArfoxPageActionOwner.from(tab)), menu)
                assertFalse(menu.isUsed)
            }
        }
        assertEquals(0, clipboardRequests)
        verify(exactly = 0) { appStore.dispatch(AppAction.ReaderViewAction.ReaderViewStarted) }
        verify(exactly = 0) { appStore.dispatch(AppAction.UrlCopiedToClipboard) }
    }

    @Test
    fun `native Reader opens only on an eligible current article`() = runTest {
        val unreadable = createTab(url = ARTICLE, id = TAB_ID)
        assertDisabled(provider(ArfoxQuickPageAction.Reader, selectedStore(unreadable)))

        val readable = unreadable.copy(readerState = ReaderState(readerable = true))
        val quickReader = provider(ArfoxQuickPageAction.Reader, selectedStore(readable))
        val item = item(quickReader)
        assertEquals(MenuItemState.DEFAULT, item.state)
        assertEquals(MenuItemTitle(Text.Resource(R.string.browser_menu_read)), item.title)
        val event = assertNotNull(item.onClickEvent)
        assertTrue(quickReader.handles(event))
        assertFalse(quickReader.handles(ArfoxQuickPageEvent(ArfoxQuickPageAction.Copy, ArfoxPageActionOwner.from(readable))))

        val menu = FakeMenuHost()
        quickReader.onEvent(event, menu)

        assertTrue(menu.isDismissed)
        verify(exactly = 1) { appStore.dispatch(AppAction.ReaderViewAction.ReaderViewStarted) }
        assertNotNull(ReaderMode.opened.testGetValue())
    }

    @Test
    fun `active Reader can close even when its original URL has not arrived`() = runTest {
        val readerTab = createTab(
            url = "moz-extension://reader/reader.html",
            id = TAB_ID,
            readerState = ReaderState(active = true, activeUrl = null),
        )
        val store = selectedStore(readerTab)
        assertDisabled(provider(ArfoxQuickPageAction.Copy, store))
        val quickReader = provider(ArfoxQuickPageAction.Reader, store)
        val item = item(quickReader)
        assertEquals(MenuItemState.ACTIVE, item.state)
        assertEquals(MenuItemTitle(Text.Resource(R.string.browser_menu_read_close)), item.title)

        val menu = FakeMenuHost()
        quickReader.onEvent(assertNotNull(item.onClickEvent), menu)

        assertTrue(menu.isDismissed)
        verify(exactly = 1) { appStore.dispatch(AppAction.ReaderViewAction.ReaderViewDismissed) }
        assertNotNull(ReaderMode.closed.testGetValue())
    }

    @Test
    @Config(sdk = [30])
    fun `normal copy puts the exact current link on clipboard and emits legacy confirmation`() = runTest {
        val clipboard = ClipboardHandler(testContext)
        val tab = createTab(url = ARTICLE, id = TAB_ID)
        val copy = provider(ArfoxQuickPageAction.Copy, selectedStore(tab), clipboard = { clipboard })
        val menu = FakeMenuHost()

        copy.onEvent(assertNotNull(item(copy).onClickEvent), menu)

        assertEquals(ARTICLE, clipboard.text)
        assertTrue(menu.isDismissed)
        verify(exactly = 1) { appStore.dispatch(AppAction.UrlCopiedToClipboard) }
        assertNotNull(Events.copyUrlTapped.testGetValue())
    }

    @Test
    @Config(sdk = [33])
    fun `private Reader copy uses original URL and marks Android clipboard sensitive without extra snackbar`() = runTest {
        val clipboard = ClipboardHandler(testContext)
        val readerTab = createTab(
            url = "moz-extension://reader/reader.html",
            id = TAB_ID,
            private = true,
            readerState = ReaderState(active = true, activeUrl = ARTICLE),
        )
        val copy = provider(ArfoxQuickPageAction.Copy, selectedStore(readerTab), clipboard = { clipboard })
        val menu = FakeMenuHost()

        copy.onEvent(assertNotNull(item(copy).onClickEvent), menu)

        val manager = testContext.getSystemService(ClipboardManager::class.java)
        assertEquals(ARTICLE, clipboard.text)
        assertEquals(true, manager?.primaryClipDescription?.extras?.getBoolean("android.content.extra.IS_SENSITIVE"))
        assertTrue(menu.isDismissed)
        verify(exactly = 0) { appStore.dispatch(AppAction.UrlCopiedToClipboard) }
        assertNotNull(Events.copyUrlTapped.testGetValue())
    }

    @Test
    fun `Reader and Copy events from a deselected tab cannot operate on the replacement tab`() = runTest {
        val old = createTab(url = ARTICLE, id = TAB_ID, readerState = ReaderState(readerable = true))
        val replacement = createTab(url = NEW_PAGE, id = "replacement", readerState = ReaderState(readerable = true))
        val store = BrowserStore(BrowserState(tabs = listOf(old, replacement), selectedTabId = TAB_ID))
        var clipboardRequests = 0
        val copy = provider(ArfoxQuickPageAction.Copy, store, clipboard = {
            clipboardRequests++
            mockClipboard
        })
        val reader = provider(ArfoxQuickPageAction.Reader, store)
        val oldCopy = assertNotNull(item(copy).onClickEvent)
        val oldReader = assertNotNull(item(reader).onClickEvent)
        store.dispatch(TabListAction.SelectTabAction(replacement.id))
        assertEquals(replacement.id, store.state.selectedTabId)

        val copyMenu = FakeMenuHost()
        val readerMenu = FakeMenuHost()
        copy.onEvent(oldCopy, copyMenu)
        reader.onEvent(oldReader, readerMenu)

        assertEquals(0, clipboardRequests)
        assertFalse(copyMenu.isUsed)
        assertFalse(readerMenu.isUsed)
        verify(exactly = 0) { appStore.dispatch(AppAction.ReaderViewAction.ReaderViewStarted) }
        verify(exactly = 0) { appStore.dispatch(AppAction.UrlCopiedToClipboard) }
    }

    @Test
    fun `queued Reader and Copy cannot act on a different URL in the same tab`() = runTest {
        val tab = createTab(url = ARTICLE, id = TAB_ID, readerState = ReaderState(readerable = true))
        val store = selectedStore(tab)
        val reader = provider(ArfoxQuickPageAction.Reader, store)
        val copy = provider(ArfoxQuickPageAction.Copy, store)
        val oldReader = assertNotNull(item(reader).onClickEvent)
        val oldCopy = assertNotNull(item(copy).onClickEvent)

        store.dispatch(ContentAction.UpdateUrlAction(TAB_ID, NEW_PAGE))
        assertEquals(NEW_PAGE, store.state.tabs.single().content.url)

        val copyMenu = FakeMenuHost()
        val readerMenu = FakeMenuHost()
        copy.onEvent(oldCopy, copyMenu)
        reader.onEvent(oldReader, readerMenu)

        assertFalse(copyMenu.isUsed)
        assertFalse(readerMenu.isUsed)
        verify(exactly = 0) { mockClipboard.text = any() }
        verify(exactly = 0) { appStore.dispatch(AppAction.ReaderViewAction.ReaderViewStarted) }
        verify(exactly = 0) { appStore.dispatch(AppAction.ReaderViewAction.ReaderViewDismissed) }
    }

    @Test
    fun `queued Reader open cannot become close when mode changes without changing the underlying URL`() = runTest {
        val tab = createTab(
            url = ARTICLE,
            id = TAB_ID,
            readerState = ReaderState(readerable = true, active = false, activeUrl = ARTICLE),
        )
        val store = selectedStore(tab)
        val reader = provider(ArfoxQuickPageAction.Reader, store)
        val open = assertNotNull(item(reader).onClickEvent)
        store.dispatch(ReaderAction.UpdateReaderActiveAction(TAB_ID, true))
        assertTrue(store.state.tabs.single().readerState.active)

        val menu = FakeMenuHost()
        reader.onEvent(open, menu)

        assertFalse(menu.isUsed)
        verify(exactly = 0) { appStore.dispatch(AppAction.ReaderViewAction.ReaderViewStarted) }
        verify(exactly = 0) { appStore.dispatch(AppAction.ReaderViewAction.ReaderViewDismissed) }
    }

    @Test
    fun `inactive Reader URL is stale and normal copy must use the current page instead`() = runTest {
        val tab = createTab(
            url = NEW_PAGE,
            id = TAB_ID,
            readerState = ReaderState(active = false, activeUrl = ARTICLE),
        )
        val copy = provider(ArfoxQuickPageAction.Copy, selectedStore(tab))
        val menu = FakeMenuHost()

        copy.onEvent(assertNotNull(item(copy).onClickEvent), menu)

        verify(exactly = 1) { mockClipboard.text = NEW_PAGE }
        verify(exactly = 0) { mockClipboard.text = ARTICLE }
        assertTrue(menu.isDismissed)
    }

    @Test
    fun `stale inactive Reader URL never enables a blank page copy or Reader action`() = runTest {
        val blank = createTab(
            url = "about:blank",
            id = TAB_ID,
            readerState = ReaderState(active = false, activeUrl = ARTICLE, readerable = true),
        )
        val store = selectedStore(blank)
        for (action in ArfoxQuickPageAction.entries) {
            val quick = provider(action, store)
            assertDisabled(quick)
            val menu = FakeMenuHost()
            quick.onEvent(ArfoxQuickPageEvent(action, ArfoxPageActionOwner.from(blank)), menu)
            assertFalse(menu.isUsed)
        }
        verify(exactly = 0) { mockClipboard.text = ARTICLE }
        verify(exactly = 0) { appStore.dispatch(AppAction.ReaderViewAction.ReaderViewStarted) }
    }

    private fun TestScope.provider(
        action: ArfoxQuickPageAction,
        store: BrowserStore,
        target: MenuTarget = MenuTarget.BrowserTab,
        clipboard: () -> ClipboardHandler = { mockClipboard },
    ) = ArfoxQuickPageItemProvider(
        action = action,
        target = target,
        browserStore = store,
        appStore = appStore,
        clipboard = clipboard,
        scope = backgroundScope,
    )

    private fun selectedStore(tab: TabSessionState) =
        BrowserStore(BrowserState(tabs = listOf(tab), selectedTabId = tab.id))

    private fun item(provider: MenuItemProvider) = provider.itemsFlow.value.single() as StandardMenuItem

    private fun assertDisabled(provider: MenuItemProvider) {
        val item = item(provider)
        assertEquals(MenuItemState.DISABLED, item.state)
        assertNull(item.onClickEvent)
    }

    private companion object {
        const val TAB_ID = "arfox-qa-tab"
        const val ARTICLE = "https://example.invalid/article?fixture=alpha#section"
        const val NEW_PAGE = "https://example.invalid/current?fixture=beta"
    }
}
