/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.home.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R
import org.mozilla.fenix.wallpapers.WallpaperTheme

/** Entry points into Fenix's existing library screens. Never reads or caches personal data. */
@Composable
internal fun WorkspaceLibrary(
    onBookmarks: () -> Unit,
    onHistory: () -> Unit,
    onSyncedTabs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.widthIn(max = 800.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.browser_menu_section_library),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = WallpaperTheme.onWallpaper,
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val threeAcross = maxWidth >= 540.dp && LocalDensity.current.fontScale <= 1.3f
            if (threeAcross) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LibraryTile(R.string.library_bookmarks, iconsR.drawable.mozac_ic_bookmark_24, onBookmarks, Modifier.weight(1f))
                    LibraryTile(R.string.library_history, iconsR.drawable.mozac_ic_history_24, onHistory, Modifier.weight(1f))
                    LibraryTile(R.string.arfox_synced_tabs, iconsR.drawable.mozac_ic_sync_tabs_24, onSyncedTabs, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LibraryTile(R.string.library_bookmarks, iconsR.drawable.mozac_ic_bookmark_24, onBookmarks, Modifier.fillMaxWidth())
                    LibraryTile(R.string.library_history, iconsR.drawable.mozac_ic_history_24, onHistory, Modifier.fillMaxWidth())
                    LibraryTile(R.string.arfox_synced_tabs, iconsR.drawable.mozac_ic_sync_tabs_24, onSyncedTabs, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun LibraryTile(
    @StringRes label: Int,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { role = Role.Button },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon), contentDescription = null)
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
        }
    }
}
