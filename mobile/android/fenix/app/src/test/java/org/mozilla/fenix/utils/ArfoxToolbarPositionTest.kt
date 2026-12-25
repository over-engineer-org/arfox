/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.utils

import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.components.toolbar.ToolbarPosition
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ArfoxToolbarPositionTest {
    @Test
    fun `top and bottom toolbar settings both persist through a fresh settings instance`() {
        val settings = Settings(testContext)
        val original = settings.shouldUseBottomToolbar
        try {
            settings.shouldUseBottomToolbar = false
            assertEquals(ToolbarPosition.TOP, settings.toolbarPosition)
            assertEquals(ToolbarPosition.TOP, Settings(testContext).toolbarPosition)

            settings.shouldUseBottomToolbar = true
            assertEquals(ToolbarPosition.BOTTOM, settings.toolbarPosition)
            assertEquals(ToolbarPosition.BOTTOM, Settings(testContext).toolbarPosition)
        } finally {
            settings.shouldUseBottomToolbar = original
        }
    }
}
