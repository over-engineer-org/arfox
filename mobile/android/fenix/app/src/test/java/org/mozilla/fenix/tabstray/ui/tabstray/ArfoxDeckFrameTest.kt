/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.ui.tabstray

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArfoxDeckFrameTest {
    @Test
    fun `compact and medium windows keep the phone controls`() {
        assertFalse(supportsDeckRail(390.dp, 840.dp))
        assertFalse(supportsDeckRail(839.dp, 900.dp))
    }

    @Test
    fun `short landscape windows keep the phone controls even if wide`() {
        assertFalse(supportsDeckRail(915.dp, 412.dp))
        assertFalse(supportsDeckRail(840.dp, 479.dp))
    }

    @Test
    fun `large text on expanded windows uses full-width navigation`() {
        assertFalse(supportsDeckRail(1280.dp, 800.dp, fontScale = 1.5f))
        assertFalse(supportsDeckRail(1280.dp, 800.dp, fontScale = 2f))
    }

    @Test
    fun `expanded windows with usable height get the rail at the boundary`() {
        assertTrue(supportsDeckRail(840.dp, 480.dp))
        assertTrue(supportsDeckRail(1280.dp, 800.dp))
    }
}
