/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.browser.toolbar

import androidx.compose.ui.unit.dp
import mozilla.components.compose.browser.toolbar.concept.Action.ActionButtonRes
import mozilla.components.compose.browser.toolbar.concept.Action.TabCounterAction
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ArfoxBottomDockRoutingTest {
    private object Click : BrowserToolbarEvent
    private object LongClick : BrowserToolbarEvent
    private fun action(description: Int) = ActionButtonRes(
        drawableResId = 1,
        contentDescription = description,
        onClick = Click,
        onLongClick = LongClick,
    )
    private val tabs = TabCounterAction(3, "Tabs", false, Click, LongClick)
    private val menu = action(1)
    private val plus = action(2)
    private val spec = BrowserBottomDockSpec(1, setOf(2, 3)) { action(if (it.showPrivacyMask) 3 else 2) }

    @Test
    fun `all native shortcut page and browser actions survive partition in order`() {
        val back = action(10)
        val reader = action(11)
        val custom = action(12)
        val share = action(13)
        val result = requireNotNull(
            resolveBottomDockActions(listOf(back), listOf(reader), listOf(custom, tabs, menu), listOf(share, plus), spec)
        )
        assertSame(tabs, result.tabCounter)
        assertSame(menu, result.menu)
        assertSame(plus, result.newTab)
        assertEquals(listOf(back, reader, custom, share), result.supplemental)
        assertSame(LongClick, result.menu.onLongClick)
    }

    @Test
    fun `when there is no native plus preserve the counter mode in the fallback`() {
        val privateTabs = tabs.copy(showPrivacyMask = true)
        val result = requireNotNull(resolveBottomDockActions(emptyList(), emptyList(), listOf(privateTabs, menu), emptyList(), spec))
        assertEquals(3, result.newTab.contentDescription)
        assertTrue(result.supplemental.isEmpty())
    }

    @Test
    fun `native fallback is required if an action cannot be resolved safely`() {
        val empty = emptyList<mozilla.components.compose.browser.toolbar.concept.Action>()
        assertNull(resolveBottomDockActions(empty, empty, listOf(menu), empty, spec))
        assertNull(resolveBottomDockActions(empty, empty, listOf(tabs), empty, spec))
        assertNull(resolveBottomDockActions(empty, empty, listOf(tabs, menu), empty, spec.copy(createNewTabAction = { null })))
    }

    @Test
    fun `dock matches Gecko viewport reservation and does not squeeze the origin`() {
        assertEquals(64.dp, dockPrimaryHeight(false))
        assertEquals(56.dp, dockPrimaryHeight(true))
        assertEquals(104.dp, dockPrimaryHeight(true) + 48.dp)
        assertEquals(104.dp, dockOriginWidth(320.dp, 1, 0))
        assertEquals(88.dp, dockOriginWidth(360.dp, 1, 1))
        assertEquals(128.dp, dockOriginWidth(400.dp, 1, 1))
        assertTrue(fitsDockActions(320.dp, listOf(action(1)), emptyList(), false))
        assertFalse(fitsDockActions(360.dp, listOf(action(1)), listOf(action(2)), false))
        assertTrue(fitsDockActions(400.dp, listOf(action(1)), listOf(action(2)), false))
        assertFalse(fitsDockActions(400.dp, listOf(action(1)), listOf(action(2), action(3)), false))
        assertTrue(fitsDockActions(400.dp, listOf(action(1)), listOf(action(2), action(3)), true))
    }

    @Test
    fun `phone and expanded fallback layout boundaries are deterministic`() {
        assertTrue(supportsBottomDock(320.dp, 480.dp, 1f, 1))
        assertTrue(supportsBottomDock(599.dp, 800.dp, 1.49f, 0))
        assertFalse(supportsBottomDock(319.dp, 800.dp, 1f, 1))
        assertFalse(supportsBottomDock(600.dp, 800.dp, 1f, 1))
        assertFalse(supportsBottomDock(360.dp, 479.dp, 1f, 1))
        assertFalse(supportsBottomDock(360.dp, 800.dp, 1.5f, 1))
        assertFalse(supportsBottomDock(360.dp, 800.dp, 1f, 2))
    }
}
