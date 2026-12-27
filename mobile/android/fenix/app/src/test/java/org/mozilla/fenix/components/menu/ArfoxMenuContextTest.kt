/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArfoxMenuContextTest {
    @Test
    fun `context displays host rather than authentication path query or fragment`() {
        assertEquals("sub.example.com", arfoxMenuHost("https://user:pass@sub.example.com/path?q=secret#fragment"))
        assertEquals("example.com", arfoxMenuHost("HTTP://example.com:8080/path"))
    }

    @Test
    fun `non-web and invalid URLs do not provide a site context`() {
        listOf(null, "", "about:blank", "file:///private", "data:text/plain,hi", "https://", "not a URL").forEach {
            assertNull(arfoxMenuHost(it))
        }
    }

    @Test
    fun `native blur only applies to eligible public menu windows with Android compositor support`() {
        assertTrue(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, false, false, 31, true))
        assertTrue(arfoxMenuBackdropAllowed(MenuAccessPoint.Home, false, false, 37, true))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, true, false, 37, true))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, false, true, 37, true))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, false, false, 30, true))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Preview, false, false, 37, true))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.External, false, false, 37, true))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, false, false, 37, false))
    }
}
