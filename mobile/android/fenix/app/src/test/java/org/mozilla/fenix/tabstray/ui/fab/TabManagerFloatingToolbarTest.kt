/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */
package org.mozilla.fenix.tabstray.ui.fab

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicBoolean
import mozilla.components.browser.state.state.createTab
import mozilla.components.compose.base.theme.ArdiaTokens
import mozilla.components.compose.base.theme.Theme
import mozilla.components.compose.base.theme.ardiaDarkColorScheme
import mozilla.components.compose.base.theme.ardiaLightColorScheme
import mozilla.components.compose.base.theme.ardiaOledColorScheme
import mozilla.components.compose.base.theme.ardiaPrivateColorScheme
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.tabstray.TabsTrayTestTag
import org.mozilla.fenix.tabstray.TabsTrayTestTag.CLOSE_ALL_TABS
import org.mozilla.fenix.tabstray.data.TabsTrayItem
import org.mozilla.fenix.tabstray.redux.action.TabsTrayAction
import org.mozilla.fenix.tabstray.redux.state.Page
import org.mozilla.fenix.tabstray.redux.state.TabsTrayState
import org.mozilla.fenix.tabstray.redux.state.TabsTrayState.Mode
import org.mozilla.fenix.tabstray.redux.store.TabsTrayStore
import org.mozilla.fenix.tabstray.syncedtabs.SyncedTabsListItem
import org.mozilla.fenix.tabstray.ui.banner.TabDeckHeader
import org.mozilla.fenix.tabstray.ui.banner.TabsTrayBanner
import org.mozilla.fenix.theme.FirefoxTheme

@RunWith(AndroidJUnit4::class)
class TabManagerFloatingToolbarTest {
    @get:Rule val composeTestRule = createComposeRule()

    private val testTabs =
        listOf(
            TabsTrayItem.Tab(tab = createTab(url = "https://www.google.com", id = "a")),
            TabsTrayItem.Tab(tab = createTab(url = "https://www.duckduckgo.com", id = "b")),
        )

    @Test
    fun `Close all tabs menu item in light theme has readable Error color`() {
        val scheme = ardiaLightColorScheme()
        assertReadableCriticalMenu(Theme.Light, scheme, scheme.error)
    }

    @Test
    fun `Close all tabs menu item in private theme has readable tonal Error color`() {
        val scheme = ardiaPrivateColorScheme()
        assertReadableCriticalMenu(Theme.Private, scheme, scheme.onErrorContainer)
    }

    @Test
    fun `Close all tabs menu item in dark theme has readable tonal Error color`() {
        val scheme = ardiaDarkColorScheme()
        assertReadableCriticalMenu(Theme.Dark, scheme, scheme.onErrorContainer)
    }

    @Test
    fun `Close all tabs menu item in OLED theme has readable Error color`() {
        val scheme = ardiaOledColorScheme()
        assertReadableCriticalMenu(Theme.Oled, scheme, scheme.error)
    }

    private fun assertReadableCriticalMenu(theme: Theme, scheme: ColorScheme, expected: Color) {
        val initialState = TabsTrayState(normalTabsState = TabsTrayState.NormalTabsState(items = testTabs))
        setTestContent(initialState = initialState, theme = theme)

        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON).performClick()
        // Prove the native critical row is actionable and inspect its actual text leaf,
        // not merely the color-selection helper or a potentially merged result.
        composeTestRule.onNodeWithTag(CLOSE_ALL_TABS).assertHasClickAction()
        composeTestRule.onNodeWithText(
            testContext.getString(R.string.tab_tray_menu_item_close),
            useUnmergedTree = true,
        ).assert(hasTextColor(expected))
        val foreground = expected.luminance()
        val background = scheme.surfaceBright.luminance()
        val contrast = (maxOf(foreground, background) + 0.05f) / (minOf(foreground, background) + 0.05f)
        assertTrue("$theme destructive label contrast is $contrast", contrast >= 4.5f)
    }

    @Test
    fun `Select all tabs menu item is not displayed on private tabs page`() {
        val initialState =
            TabsTrayState(
                selectedPage = Page.PrivateTabs,
                privateBrowsing = TabsTrayState.PrivateBrowsingState(tabs = testTabs),
            )

        setTestContent(initialState = initialState)

        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON).performClick()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.SELECT_ALL_TABS).assertDoesNotExist()
    }

    @Test
    fun `Select all tabs menu item is not displayed on synced tabs page`() {
        val initialState =
            TabsTrayState(
                selectedPage = Page.SyncedTabs,
                privateBrowsing = TabsTrayState.PrivateBrowsingState(tabs = testTabs),
            )

        setTestContent(initialState = initialState)

        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON).performClick()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.SELECT_ALL_TABS).assertDoesNotExist()
    }

    @Test
    fun `GIVEN user is not signed in WHEN on synced tabs page THEN FAB is genuinely disabled`() {
        val initialState =
            TabsTrayState(
                selectedPage = Page.SyncedTabs,
                sync = TabsTrayState.SyncState(isSignedIn = false),
            )

        setTestContent(
            initialState = initialState,
        )

        composeTestRule.onNodeWithTag(TabsTrayTestTag.FAB)
            .assertIsNotEnabled().assertHasNoClickAction()
    }

    @Test
    fun `GIVEN reauth error exists WHEN on synced tabs page THEN FAB is genuinely disabled`() {
        val reauthErrorString = testContext.getString(R.string.synced_tabs_reauth)
        val initialState =
            TabsTrayState(
                selectedPage = Page.SyncedTabs,
                sync =
                    TabsTrayState.SyncState(
                        syncedTabs = listOf(SyncedTabsListItem.Error(errorText = reauthErrorString)),
                        isSignedIn = true,
                    ),
            )

        setTestContent(
            initialState = initialState,
        )

        composeTestRule.onNodeWithTag(TabsTrayTestTag.FAB)
            .assertIsNotEnabled().assertHasNoClickAction()
    }

    @Test
    fun `GIVEN user is signed in and no errors WHEN on synced tabs page THEN clicking FAB triggers sync`() {
        var clicked = false
        val initialState =
            TabsTrayState(
                selectedPage = Page.SyncedTabs,
                sync = TabsTrayState.SyncState(syncedTabs = emptyList(), isSignedIn = true),
            )

        setTestContent(
            initialState = initialState,
            onSyncedTabsFabClicked = { clicked = true },
        )

        composeTestRule.onNodeWithTag(TabsTrayTestTag.FAB).assertIsDisplayed().performClick()

        assert(clicked)
    }

    @Test
    fun `GIVEN mode is Select WHEN toolbar is rendered THEN it is hidden`() {
        setTestContent(
            initialState =
                TabsTrayState(
                    mode = Mode.Select(),
                    selectedPage = Page.NormalTabs,
                )
        )

        composeTestRule.onNodeWithTag(TabsTrayTestTag.FAB).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON).assertDoesNotExist()
    }

    @Test
    fun `compact multi-select header controls have real touch targets and native callbacks`() {
        val actions = mutableListOf<TabsTrayAction>()
        var bookmarks = 0
        var closes = 0
        var shares = 0
        setMultiSelectBannerContent(
            selected = true,
            onAction = { actions += it },
            onBookmark = { bookmarks++ },
            onClose = { closes++ },
            onShare = { shares++ },
        )

        assertMultiSelectTargetsFit()
        multiSelectControl(R.string.tab_tray_close_multiselect_content_description)
            .assertHasClickAction().performTouchInput { click(Offset(2f, center.y)) }
        multiSelectControl(R.string.tab_manager_multiselect_menu_item_bookmark_content_description)
            .assertHasClickAction().performTouchInput { click(Offset(2f, center.y)) }
        multiSelectControl(R.string.tab_manager_multiselect_menu_item_close_content_description)
            .assertHasClickAction().performTouchInput { click(Offset(2f, center.y)) }
        multiSelectControl(R.string.tab_tray_multiselect_menu_content_description)
            .assertHasClickAction().performTouchInput { click(Offset(2f, center.y)) }
        composeTestRule.onNodeWithTag(TabsTrayTestTag.SHARE_BUTTON).performClick()

        assertEquals(listOf<TabsTrayAction>(TabsTrayAction.ExitSelectMode), actions)
        assertEquals(1, bookmarks)
        assertEquals(1, closes)
        assertEquals(1, shares)
    }

    @Test
    fun `empty multi-select keeps disabled sized targets and only exit actionable`() {
        val actions = mutableListOf<TabsTrayAction>()
        var bookmarks = 0
        var closes = 0
        var shares = 0
        setMultiSelectBannerContent(
            selected = false,
            onAction = { actions += it },
            onBookmark = { bookmarks++ },
            onClose = { closes++ },
            onShare = { shares++ },
        )

        assertMultiSelectTargetsFit()
        listOf(
            R.string.tab_manager_multiselect_menu_item_bookmark_content_description,
            R.string.tab_manager_multiselect_menu_item_close_content_description,
            R.string.tab_tray_multiselect_menu_content_description,
        ).forEach { description ->
            multiSelectControl(description).assertIsNotEnabled()
                .performTouchInput { click(Offset(2f, center.y)) }
        }
        composeTestRule.onNodeWithTag(TabsTrayTestTag.SHARE_BUTTON).assertDoesNotExist()
        multiSelectControl(R.string.tab_tray_close_multiselect_content_description)
            .assertHasClickAction().performTouchInput { click(Offset(2f, center.y)) }

        assertEquals(listOf<TabsTrayAction>(TabsTrayAction.ExitSelectMode), actions)
        assertEquals(0, bookmarks)
        assertEquals(0, closes)
        assertEquals(0, shares)
    }

    @Test
    fun `compact RTL multi-select at large font scale keeps all targets separate and reachable`() {
        var bookmarks = 0
        setMultiSelectBannerContent(
            selected = true,
            direction = LayoutDirection.Rtl,
            fontScale = 2f,
            onBookmark = { bookmarks++ },
        )

        assertMultiSelectTargetsFit()
        val back = multiSelectControl(R.string.tab_tray_close_multiselect_content_description)
            .getUnclippedBoundsInRoot()
        val more = multiSelectControl(R.string.tab_tray_multiselect_menu_content_description)
            .getUnclippedBoundsInRoot()
        assertTrue("Native RTL navigation remains at the logical start", back.left > more.right)
        multiSelectControl(R.string.tab_manager_multiselect_menu_item_bookmark_content_description)
            .assertHasClickAction().performTouchInput { click(Offset(2f, center.y)) }
        assertEquals(1, bookmarks)
    }

    private fun setMultiSelectBannerContent(
        selected: Boolean,
        direction: LayoutDirection = LayoutDirection.Ltr,
        fontScale: Float = 1f,
        onAction: (TabsTrayAction) -> Unit = {},
        onBookmark: () -> Unit = {},
        onClose: () -> Unit = {},
        onShare: () -> Unit = {},
    ) {
        val state = TabsTrayState(
            mode = Mode.Select(selectedTabs = if (selected) testTabs.toSet() else emptySet()),
            normalTabsState = TabsTrayState.NormalTabsState(items = testTabs),
        )
        composeTestRule.setContent {
            val density = Density(LocalDensity.current.density, fontScale)
            CompositionLocalProvider(LocalDensity provides density, LocalLayoutDirection provides direction) {
                // Real Firefox/ARFOX tokens, without the mocked application's theme provider.
                FirefoxTheme(theme = Theme.Light) {
                    Column(Modifier.width(320.dp)) {
                        TabsTrayBanner(
                            state = state,
                            onAction = onAction,
                            onTabPageIndicatorClicked = {},
                            onShareSelectedTabsClick = onShare,
                            onDeleteSelectedTabsClick = onClose,
                            onBookmarkSelectedTabsClick = onBookmark,
                            onForceSelectedTabsAsInactiveClick = {},
                            onTabAutoCloseBannerViewOptionsClick = {},
                            onTabsTrayPbmLockedClick = {},
                            onTabsTrayPbmLockedDismiss = {},
                            onTabAutoCloseBannerDismiss = {},
                            onTabAutoCloseBannerShown = {},
                        )
                    }
                }
            }
        }
    }

    private fun multiSelectControl(description: Int) =
        composeTestRule.onNodeWithContentDescription(testContext.getString(description))

    private fun assertMultiSelectTargetsFit() {
        val banner = composeTestRule.onNodeWithTag(TabsTrayTestTag.BANNER_ROOT, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val bounds = listOf(
            R.string.tab_tray_close_multiselect_content_description,
            R.string.tab_manager_multiselect_menu_item_bookmark_content_description,
            R.string.tab_manager_multiselect_menu_item_close_content_description,
            R.string.tab_tray_multiselect_menu_content_description,
        ).map { description ->
            multiSelectControl(description).assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
                .getUnclippedBoundsInRoot()
        }.sortedBy { it.left }
        assertTrue("Click targets stay within the compact header", bounds.all {
            it.left >= banner.left && it.right <= banner.right &&
                it.top >= banner.top && it.bottom <= banner.bottom
        })
        assertTrue("Click targets do not overlap", bounds.zipWithNext().all { (left, right) ->
            left.right <= right.left
        })
    }

    @Test
    fun `tray header contains a separate accessible overflow and bottom keeps search and plus`() {
        setTestContent(initialState = TabsTrayState(normalTabsState = TabsTrayState.NormalTabsState(items = testTabs)))
        val header = composeTestRule.onNodeWithTag("ARFOX_TRAY_HEADER", useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val menu = composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON)
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        val search = composeTestRule.onNodeWithTag(TabsTrayTestTag.TAB_SEARCH_ICON)
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        val plus = composeTestRule.onNodeWithTag(TabsTrayTestTag.FAB)
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).getUnclippedBoundsInRoot()
        assertTrue(menu.right <= header.right && menu.left > header.left)
        assertTrue(menu.top >= header.top && menu.bottom <= header.bottom)
        assertTrue(search.top >= header.bottom)
        assertTrue(search.right <= plus.left)
    }

    @Test
    fun `normal tray plus keeps the native new-tab action`() {
        var newTabs = 0
        setTestContent(
            initialState = TabsTrayState(normalTabsState = TabsTrayState.NormalTabsState(items = testTabs)),
            onOpenNewNormalTabClicked = { newTabs++ },
        )
        composeTestRule.onNodeWithTag(TabsTrayTestTag.FAB)
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        assertEquals(1, newTabs)
    }

    @Test
    fun `normal tray search and top menu emit the existing native actions`() {
        val actions = mutableListOf<TabsTrayAction>()
        var settingsClicks = 0
        setTestContent(
            initialState = TabsTrayState(normalTabsState = TabsTrayState.NormalTabsState(items = testTabs)),
            onAction = { actions += it },
            onTabSettingsClick = { settingsClicks++ },
        )
        composeTestRule.onNodeWithTag(TabsTrayTestTag.TAB_SEARCH_ICON).performClick()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON)
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            .performTouchInput { click(Offset(2f, center.y)) }
        composeTestRule.onNodeWithTag(TabsTrayTestTag.TAB_SETTINGS).performClick()
        assertEquals(listOf(TabsTrayAction.TabSearchClicked, TabsTrayAction.ThreeDotMenuShown), actions)
        assertEquals(1, settingsClicks)
    }

    @Test
    fun `empty deck keeps native tab-search control visibly disabled`() {
        setTestContent(initialState = TabsTrayState(selectedPage = Page.NormalTabs))
        composeTestRule.onNodeWithTag(TabsTrayTestTag.TAB_SEARCH_ICON).assertIsDisplayed().assertIsNotEnabled()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.FAB).assertIsDisplayed()
    }

    @Test
    fun `private tray excludes recently closed normal tabs and still confirms close all`() {
        var closes = 0
        setTestContent(
            initialState = TabsTrayState(
                selectedPage = Page.PrivateTabs,
                privateBrowsing = TabsTrayState.PrivateBrowsingState(tabs = testTabs),
            ),
            onDeleteAllTabsClick = { closes++ },
        )
        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON).performClick()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.RECENTLY_CLOSED_TABS).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CLOSE_ALL_TABS).performClick()
        assertEquals(0, closes)
        composeTestRule.onNodeWithText(testContext.getString(R.string.tab_manager_close_all_tabs_dialog_confirm))
            .performClick()
        assertEquals(1, closes)
    }

    @Test
    fun `private locked tray does not expose menu search or add tab`() {
        setTestContent(
            initialState = TabsTrayState(
                selectedPage = Page.PrivateTabs,
                privateBrowsing = TabsTrayState.PrivateBrowsingState(tabs = testTabs, isLocked = true),
            ),
        )
        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.TAB_SEARCH_ICON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.FAB).assertDoesNotExist()
    }

    @Test
    fun `private lock removes the departing toolbar without waiting for its fade animation`() {
        val current = mutableStateOf(
            TabsTrayState(
                selectedPage = Page.PrivateTabs,
                privateBrowsing = TabsTrayState.PrivateBrowsingState(tabs = testTabs),
            ),
        )
        val lockedStateCommitted = AtomicBoolean(false)
        composeTestRule.setContent {
            FirefoxTheme(theme = Theme.Private) {
                val renderedState = current.value
                TabManagerFloatingToolbar(
                    state = renderedState,
                    onAction = {},
                    onTabPageClick = {},
                    onOpenNewNormalTabClicked = {},
                    onOpenNewPrivateTabClicked = {},
                    onSyncedTabsFabClicked = {},
                )
                // Observe the exact state passed into the real toolbar, only after composition applies.
                SideEffect { lockedStateCommitted.set(renderedState.privateBrowsing.isLocked) }
            }
        }
        composeTestRule.onNodeWithTag(TabsTrayTestTag.FAB).assertExists()
        assertTrue("Unlocked toolbar was composed", !lockedStateCommitted.get())
        composeTestRule.mainClock.autoAdvance = false
        try {
            val lockRequestedAt = composeTestRule.mainClock.currentTime
            composeTestRule.runOnIdle {
                current.value = current.value.copy(
                    privateBrowsing = current.value.privateBrowsing.copy(isLocked = true),
                )
                // Deliver this external snapshot write before stepping the virtual frame clock.
                Snapshot.sendApplyNotifications()
            }
            // Wait for the committed locked composition, never for a fading toolbar to disappear.
            composeTestRule.mainClock.advanceTimeUntil(timeoutMillis = 64L) { lockedStateCommitted.get() }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(TabsTrayTestTag.FAB).assertDoesNotExist()
            composeTestRule.onNodeWithTag("ARFOX_TRAY_PRIVATE_SWITCH").assertDoesNotExist()
            composeTestRule.onNodeWithTag(TabsTrayTestTag.TAB_SEARCH_ICON).assertDoesNotExist()
            assertTrue(
                "Locked composition removes all targets before an ordinary exit fade could finish",
                composeTestRule.mainClock.currentTime - lockRequestedAt < ArdiaTokens.Motion.HOVER_OUT_MS,
            )
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `private switch uses the same native page selection callback as header navigation`() {
        val pages = mutableListOf<Page>()
        setTestContent(
            initialState = TabsTrayState(selectedPage = Page.PrivateTabs),
            onTabPageClick = { pages += it },
        )
        composeTestRule.onNodeWithTag("ARFOX_TRAY_PRIVATE_SWITCH")
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            // Hit near the edge of the 48dp clickable control, outside its centered 24dp artwork.
            .performTouchInput { click(Offset(2f, center.y)) }
        assertEquals(listOf(Page.NormalTabs), pages)
    }

    @Test
    fun `native groups page contains settings but no unrelated close-all or recent tabs`() {
        setTestContent(
            initialState = TabsTrayState(
                selectedPage = Page.TabGroups,
                config = TabsTrayState.TabsTrayConfig(tabGroupsEnabled = true),
            ),
        )
        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON).performClick()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.TAB_SETTINGS).assertExists()
        composeTestRule.onNodeWithTag(CLOSE_ALL_TABS).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.RECENTLY_CLOSED_TABS).assertDoesNotExist()
    }

    @Test
    fun `browser settings and tab settings are distinct native menu actions`() {
        var browserSettings = 0
        var tabSettings = 0
        setTestContent(
            initialState = TabsTrayState(selectedPage = Page.NormalTabs),
            onBrowserSettingsClick = { browserSettings++ },
            onTabSettingsClick = { tabSettings++ },
        )
        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON).performClick()
        composeTestRule.onNodeWithTag("ARFOX_TRAY_BROWSER_SETTINGS").performClick()
        assertEquals(1, browserSettings)
        assertEquals(0, tabSettings)
        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON).performClick()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.TAB_SETTINGS).performClick()
        assertEquals(1, tabSettings)
        assertEquals(1, browserSettings)
    }

    private fun setTestContent(
        initialState: TabsTrayState,
        theme: Theme = Theme.Light,
        onSyncedTabsFabClicked: () -> Unit = {},
        onOpenNewNormalTabClicked: () -> Unit = {},
        onAction: (TabsTrayAction) -> Unit = {},
        onTabPageClick: (Page) -> Unit = {},
        onTabSettingsClick: () -> Unit = {},
        onBrowserSettingsClick: () -> Unit = {},
        onDeleteAllTabsClick: () -> Unit = {},
    ) {
        val tabsTrayStore = TabsTrayStore(initialState = initialState)

        composeTestRule.setContent {
            FirefoxTheme(theme = theme) {
                Column(Modifier.width(360.dp)) {
                    val dispatch: (TabsTrayAction) -> Unit = {
                        onAction(it)
                        tabsTrayStore.dispatch(it)
                    }
                    TabDeckHeader(tabsTrayStore.state.selectedPage) {
                        TabDeckOverflow(
                            state = tabsTrayStore.state,
                            onAction = dispatch,
                            onTabSettingsClick = onTabSettingsClick,
                            onBrowserSettingsClick = onBrowserSettingsClick,
                            onAccountSettingsClick = {},
                            onDeleteAllTabsClick = onDeleteAllTabsClick,
                            onRecentlyClosedClick = {},
                        )
                    }
                    TabManagerFloatingToolbar(
                        state = tabsTrayStore.state,
                        onAction = dispatch,
                        onTabPageClick = onTabPageClick,
                        onOpenNewNormalTabClicked = onOpenNewNormalTabClicked,
                        onOpenNewPrivateTabClicked = {},
                        onSyncedTabsFabClicked = onSyncedTabsFabClicked,
                    )
                }
            }
        }
    }

    @Test
    fun `GIVEN on tab groups page WHEN clicking the FAB THEN the tab groups fab callback is invoked`() {
        var clicked = false
        val state = TabsTrayState(selectedPage = Page.TabGroups)

        composeTestRule.setContent {
            FloatingToolbarFAB(
                state = state,
                onOpenNewNormalTabClicked = {},
                onOpenNewPrivateTabClicked = {},
                onSyncedTabsFabClicked = {},
                onTabGroupsFabClicked = { clicked = true },
            )
        }

        composeTestRule.onNodeWithTag(TabsTrayTestTag.FAB).assertIsDisplayed().performClick()

        assert(clicked)
    }

    @Test
    fun `GIVEN homepage as new tab is enabled WHEN on the normal tabs menu THEN the new tab group item is shown`() {
        val initialState =
            TabsTrayState(
                normalTabsState = TabsTrayState.NormalTabsState(items = testTabs),
                config = TabsTrayState.TabsTrayConfig(homepageAsNewTabEnabled = true),
            )

        setTestContent(initialState = initialState)

        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON).performClick()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.NEW_TAB_GROUP).assertExists()
    }

    @Test
    fun `GIVEN homepage as new tab is disabled WHEN on the normal tabs menu THEN the new tab group item is not shown`() {
        val initialState =
            TabsTrayState(
                normalTabsState = TabsTrayState.NormalTabsState(items = testTabs),
                config = TabsTrayState.TabsTrayConfig(homepageAsNewTabEnabled = false),
            )

        setTestContent(initialState = initialState)

        composeTestRule.onNodeWithTag(TabsTrayTestTag.THREE_DOT_BUTTON).performClick()
        composeTestRule.onNodeWithTag(TabsTrayTestTag.NEW_TAB_GROUP).assertDoesNotExist()
    }

    private fun hasTextColor(color: Color) =
        SemanticsMatcher("Has text color matching $color") { node ->
            val textLayoutResults = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(textLayoutResults) == true &&
                textLayoutResults.firstOrNull()?.layoutInput?.style?.color == color
        }
}
