/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.toolbar

import mozilla.components.compose.browser.toolbar.BrowserBottomDockSpec
import mozilla.components.compose.browser.toolbar.concept.Action.ActionButtonRes
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R

/** Keep the native private-tab and source routing when the simple toolbar needs a direct plus. */
internal val arfoxBrowserBottomDock = BrowserBottomDockSpec(
    menuDescription = R.string.content_description_menu,
    newTabDescriptions = setOf(
        R.string.home_screen_shortcut_open_new_tab_2,
        R.string.home_screen_shortcut_open_new_private_tab_2,
    ),
    createNewTabAction = { counter ->
        (counter.onClick as? TabCounterInteractions.TabCounterClicked)?.let { click ->
            ActionButtonRes(
                drawableResId = iconsR.drawable.mozac_ic_plus_24,
                contentDescription = if (counter.showPrivacyMask) {
                    R.string.home_screen_shortcut_open_new_private_tab_2
                } else {
                    R.string.home_screen_shortcut_open_new_tab_2
                },
                onClick = if (counter.showPrivacyMask) {
                    TabCounterInteractions.AddNewPrivateTab(click.source)
                } else {
                    TabCounterInteractions.AddNewTab(click.source)
                },
            )
        }
    },
)
