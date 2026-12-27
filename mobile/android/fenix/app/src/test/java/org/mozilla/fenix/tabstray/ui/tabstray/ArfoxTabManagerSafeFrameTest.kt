/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.ui.tabstray

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Exercise the actual reusable destination frame with deterministic synthetic Android insets.
 * Real window dispatch/animation and the OEM cutout still require a device or emulator test.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h800dp")
class ArfoxTabManagerSafeFrameTest {
    @get:Rule val compose = createComposeRule()

    private var topClicks = 0
    private var bottomClicks = 0
    private var frameOwnsInsets = false

    private fun render(
        insets: WindowInsets,
        parentConsumes: Boolean = false,
        direction: LayoutDirection = LayoutDirection.Ltr,
        width: Dp = 360.dp,
        height: Dp = 640.dp,
    ) {
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    Box(modifier = Modifier.size(width, height).testTag("window")) {
                        Box(
                            modifier = Modifier.fillMaxSize().then(
                                if (parentConsumes) Modifier.windowInsetsPadding(insets) else Modifier,
                            ),
                        ) {
                            ArfoxTabManagerSafeFrame(insets = insets) {
                                val ownsInsets = LocalArfoxTabManagerInsetsConsumed.current
                                SideEffect { frameOwnsInsets = ownsInsets }
                                // Native top app bars, Scaffold and search bars may still request their own insets.
                                // The common owner must prevent that existing behavior from doubling padding.
                                Box(
                                    modifier = Modifier.fillMaxSize().windowInsetsPadding(insets).testTag("content"),
                                ) {
                                    Box(
                                        modifier = Modifier.align(Alignment.TopEnd).size(48.dp).testTag("menu")
                                            .clickable { topClicks++ },
                                    )
                                    Box(
                                        modifier = Modifier.align(Alignment.BottomCenter).size(48.dp).testTag("new-tab")
                                            .clickable { bottomClicks++ },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun assertBounds(left: Dp, top: Dp, right: Dp, bottom: Dp) {
        compose.runOnIdle { assertTrue(frameOwnsInsets) }
        val window = compose.onNodeWithTag("window", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val content = compose.onNodeWithTag("content", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(left.value, (content.left - window.left).value, 1f)
        assertEquals(top.value, (content.top - window.top).value, 1f)
        assertEquals(right.value, (window.right - content.right).value, 1f)
        assertEquals(bottom.value, (window.bottom - content.bottom).value, 1f)
        val menu = compose.onNodeWithTag("menu", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val action = compose.onNodeWithTag("new-tab", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(content.top.value, menu.top.value, 1f)
        assertEquals(content.bottom.value, action.bottom.value, 1f)
        assertEquals(48f, (menu.right - menu.left).value, 1f)
        assertEquals(48f, (action.bottom - action.top).value, 1f)
    }

    @Test
    fun `portrait cutout and status bar use the larger top inset once`() {
        val bars = WindowInsets(top = 24.dp, bottom = 24.dp)
        val cutout = WindowInsets(top = 40.dp)
        render(bars.union(cutout))
        assertBounds(0.dp, 40.dp, 0.dp, 24.dp)
        compose.onNodeWithTag("menu").performClick()
        compose.onNodeWithTag("new-tab").performClick()
        compose.runOnIdle {
            assertEquals(1, topClicks)
            assertEquals(1, bottomClicks)
        }
    }

    @Test
    @Config(qualifiers = "w900dp-h500dp-land")
    fun `landscape cutout and side navigation stay outside the interactive frame`() {
        val bars = WindowInsets(top = 24.dp, right = 48.dp)
        val cutout = WindowInsets(left = 36.dp)
        render(bars.union(cutout), width = 860.dp, height = 400.dp)
        assertBounds(36.dp, 24.dp, 48.dp, 0.dp)
    }

    @Test
    @Config(qualifiers = "w900dp-h500dp-land")
    fun `landscape RTL keeps physical safe sides and logical end control`() {
        val insets = WindowInsets(left = 32.dp, top = 24.dp, right = 48.dp)
        render(insets, direction = LayoutDirection.Rtl, width = 860.dp, height = 400.dp)
        assertBounds(32.dp, 24.dp, 48.dp, 0.dp)
        val content = compose.onNodeWithTag("content", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val menu = compose.onNodeWithTag("menu", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(content.left.value, menu.left.value, 1f)
    }

    @Test
    fun `keyboard and navigation area are not added together`() {
        val navigationAndStatusBars = WindowInsets(top = 24.dp, bottom = 48.dp)
        val ime = WindowInsets(bottom = 280.dp)
        render(navigationAndStatusBars.union(ime))
        assertBounds(0.dp, 24.dp, 0.dp, 280.dp)
    }

    @Test
    fun `already consumed ancestor insets and legacy fitted windows are not padded twice`() {
        render(WindowInsets(left = 16.dp, top = 40.dp, right = 8.dp, bottom = 24.dp), parentConsumes = true)
        assertBounds(16.dp, 40.dp, 8.dp, 24.dp)
    }

    @Test
    fun `no remaining insets on a fitted window means no extra spacing`() {
        render(WindowInsets(0, 0, 0, 0))
        assertBounds(0.dp, 0.dp, 0.dp, 0.dp)
    }

    @Test
    fun `separate destinations outside fullscreen owner retain native scroll behavior`() {
        var outsideOwnsInsets = true
        compose.setContent {
            MaterialTheme {
                val ownsInsets = LocalArfoxTabManagerInsetsConsumed.current
                SideEffect { outsideOwnsInsets = ownsInsets }
            }
        }
        compose.runOnIdle { assertFalse(outsideOwnsInsets) }
    }
}
