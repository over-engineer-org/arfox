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
    fun `native blur only applies to eligible normal menu windows on supported Android versions`() {
        assertTrue(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, false, false, false, 31, true, false))
        assertTrue(arfoxMenuBackdropAllowed(MenuAccessPoint.Home, false, null, false, 37, true, false))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, true, false, false, 37, true, false))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, false, false, true, 37, true, false))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, false, false, false, 30, true, false))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Preview, false, false, false, 37, true, false))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.External, false, false, false, 37, true, false))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, false, false, false, 37, false, false))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, false, true, false, 37, true, false))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Browser, false, null, false, 37, true, false))
        assertFalse(arfoxMenuBackdropAllowed(MenuAccessPoint.Home, false, true, false, 37, true, false))
    }

    @Test
    fun `low RAM or unknown classification disables compositor blur without disabling normal tint`() {
        for (accessPoint in listOf(MenuAccessPoint.Browser, MenuAccessPoint.Home)) {
            assertTrue(arfoxMenuTintAllowed(accessPoint, false, false, false))
            for (lowRam in listOf(true, null)) {
                assertFalse(arfoxMenuBackdropAllowed(accessPoint, false, false, false, 37, true, lowRam))
            }
            assertFalse(arfoxMenuBackdropAllowed(accessPoint, false, false, false, 30, true, false))
            assertFalse(arfoxMenuBackdropAllowed(accessPoint, false, false, false, 37, false, false))
        }
    }

    @Test
    fun `tint is disallowed for private missing or secure windows and nonbrowser menus`() {
        for (accessPoint in listOf(MenuAccessPoint.Browser, MenuAccessPoint.Home)) {
            assertFalse(arfoxMenuTintAllowed(accessPoint, true, false, false))
            assertFalse(arfoxMenuTintAllowed(accessPoint, false, true, false))
            assertFalse(arfoxMenuTintAllowed(accessPoint, false, false, true))
        }
        assertFalse(arfoxMenuTintAllowed(MenuAccessPoint.Browser, false, null, false))
        assertTrue(arfoxMenuTintAllowed(MenuAccessPoint.Home, false, null, false))
        assertFalse(arfoxMenuTintAllowed(MenuAccessPoint.External, false, false, false))
        assertFalse(arfoxMenuTintAllowed(MenuAccessPoint.Preview, false, false, false))
    }
}
