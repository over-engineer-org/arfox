/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.home.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.R
import org.mozilla.fenix.theme.FirefoxTheme

@RunWith(AndroidJUnit4::class)
class WorkspaceLibraryTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun libraryActionsCallOnlyTheirNativeDestination() {
        val visits = mutableListOf<String>()
        compose.setContent {
            FirefoxTheme {
                Box(Modifier.width(320.dp)) {
                    WorkspaceLibrary(
                        onBookmarks = { visits.add("bookmarks") },
                        onHistory = { visits.add("history") },
                        onSyncedTabs = { visits.add("sync") },
                    )
                }
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        listOf(R.string.library_bookmarks, R.string.library_history, R.string.arfox_synced_tabs).forEach {
            compose.onNodeWithText(context.getString(it)).performClick()
        }
        compose.runOnIdle { assertEquals(listOf("bookmarks", "history", "sync"), visits) }
    }
}
