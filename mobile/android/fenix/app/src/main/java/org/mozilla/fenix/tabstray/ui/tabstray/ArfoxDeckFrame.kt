/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.ui.tabstray

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mozilla.components.ui.icons.R as iconsR
import mozilla.components.compose.base.badge.BadgedIcon
import org.mozilla.fenix.R
import org.mozilla.fenix.tabstray.TabsTrayTestTag
import org.mozilla.fenix.tabstray.redux.state.Page
import org.mozilla.fenix.tabstray.syncedtabs.SyncedTabsListItem
import org.mozilla.fenix.tabstray.redux.state.TabsTrayState

/** Use available window space, not a physical device classification. */
internal fun supportsDeckRail(width: Dp, height: Dp, fontScale: Float = 1f): Boolean =
    width >= 840.dp && height >= 480.dp && fontScale < 1.5f

/** Both layouts share the very same pager, tab state, private lock, sync state and mutation callbacks. */
@Composable
internal fun ArfoxDeckFrame(
    state: TabsTrayState,
    onPage: (Page) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Boolean) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val showRail = supportsDeckRail(maxWidth, maxHeight, LocalDensity.current.fontScale) && state.mode is TabsTrayState.Mode.Normal
        Row(Modifier.fillMaxSize()) {
            if (showRail) {
                DeckRail(state, onPage)
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                content(showRail)
            }
        }
    }
}

@Composable
private fun DeckRail(state: TabsTrayState, onPage: (Page) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val syncedCount = remember(state.sync.syncedTabs) {
        state.sync.syncedTabs.filterIsInstance<SyncedTabsListItem.DeviceSection>().sumOf { it.tabs.size }
    }
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(colors.surfaceContainerLow)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
            )
            .width(176.dp)
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(R.string.arfox_tab_deck_title),
            modifier = Modifier.padding(8.dp).semantics { heading() },
            color = colors.onSurface,
            style = MaterialTheme.typography.titleLarge,
        )
        Page.visiblePages(state.config.tabGroupsEnabled).forEach { page ->
            val (label, icon, tag) = when (page) {
                Page.PrivateTabs -> Triple(
                    R.string.content_description_private_browsing,
                    iconsR.drawable.mozac_ic_private_mode_24,
                    TabsTrayTestTag.PRIVATE_TABS_PAGE_BUTTON,
                )
                Page.NormalTabs -> Triple(
                    R.string.preferences_sync_tabs_2,
                    iconsR.drawable.mozac_ic_tab_24,
                    TabsTrayTestTag.NORMAL_TABS_PAGE_BUTTON,
                )
                Page.TabGroups -> Triple(
                    R.string.preferences_tab_groups_title,
                    iconsR.drawable.mozac_ic_tab_group_24,
                    TabsTrayTestTag.TAB_GROUPS_PAGE_BUTTON,
                )
                Page.SyncedTabs -> Triple(
                    R.string.arfox_synced_tabs,
                    iconsR.drawable.mozac_ic_sync_tabs_24,
                    TabsTrayTestTag.SYNCED_TABS_PAGE_BUTTON,
                )
            }
            val count = when {
                !state.hasTabDataLoaded -> null
                page == Page.NormalTabs -> state.normalTabsState.tabCount
                page == Page.PrivateTabs -> if (state.privateBrowsing.isLocked) null else state.privateBrowsing.tabs.size
                page == Page.TabGroups -> state.tabGroupState.groups.size
                else -> syncedCount
            }
            val selected = page == state.selectedPage
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) colors.secondaryContainer else colors.surfaceContainerLow,
                contentColor = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
            ) {
                Row(
                    modifier = Modifier
                        .testTag(tag)
                        .fillMaxWidth()
                        .selectable(selected = selected, role = Role.Tab, onClick = { onPage(page) })
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (page == Page.TabGroups && state.shouldShowTabGroupBadge) {
                        BadgedIcon(painter = painterResource(icon), isHighlighted = true,
                            tint = androidx.compose.material3.LocalContentColor.current)
                    } else {
                        Icon(painterResource(icon), contentDescription = null)
                    }
                    Text(stringResource(label), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    if (count != null) {
                        Text(count.toString(), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
