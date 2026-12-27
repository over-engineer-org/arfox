/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.ui.tabpage

import org.junit.Assert.assertEquals
import org.junit.Test

class ArfoxThumbnailSizingTest {
    @Test
    fun `portrait requests the longest dimension of one card`() {
        assertEquals(638, thumbnailRequestSizePx(1080, 2, 36, 24, 0.8f))
    }

    @Test
    fun `wide grids divide the available space instead of requesting a full-window image`() {
        assertEquals(474, thumbnailRequestSizePx(2000, 4, 56, 16, 1f))
    }

    @Test
    fun `single column preserves quality and tiny layouts stay positive`() {
        assertEquals(340, thumbnailRequestSizePx(360, 1, 20, 8, 1f))
        assertEquals(1, thumbnailRequestSizePx(3, 2, 8, 8, 1f))
    }
}
