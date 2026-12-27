/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.ui.tabstray

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * True only within the fullscreen destination whose viewport already excludes navigation
 * bars. The native grid scroll helper uses this to avoid compensating for them again.
 * Separate modal/group destinations retain their original behavior.
 */
internal val LocalArfoxTabManagerInsetsConsumed = staticCompositionLocalOf { false }

/**
 * Own the safe drawing area for a fullscreen tab manager destination.
 *
 * The activity's edge-to-edge strategy clears the persistent view padding for these
 * destinations. Scaffold's content padding alone cannot protect its custom header.
 * Consume the remaining system-bar, display-cutout and IME insets here so the header,
 * rail, content and floating controls share one safe rectangle. Native descendants
 * (Scaffold, TabRow, SearchBar, etc.) then see the remaining insets, not a second copy.
 * Dialog and modal-sheet windows intentionally use their own inset handling.
 *
 * @param modifier Applied to the fullscreen frame, including the system bar backgrounds.
 * @param insets Safe drawing insets; injectable for deterministic layout regression tests.
 * @param content Full tab-manager content, measured using the available safe area.
 */
@Composable
internal fun ArfoxTabManagerSafeFrame(
    modifier: Modifier = Modifier,
    insets: WindowInsets = WindowInsets.safeDrawing,
    content: @Composable BoxWithConstraintsScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    // Match TabManagementFragment's chosen system-bar icon contrast without placing controls
    // underneath the bars. The inset-size modifier also respects padding consumed by a parent.
    Box(modifier = modifier.fillMaxSize().background(colors.surface)) {
        Spacer(
            modifier = Modifier.fillMaxWidth().windowInsetsTopHeight(insets)
                .background(colors.surfaceContainerHigh),
        )
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(insets),
        ) {
            CompositionLocalProvider(LocalArfoxTabManagerInsetsConsumed provides true) {
                content()
            }
        }
    }
}
