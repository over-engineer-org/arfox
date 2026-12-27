/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.service.chooser.ChooserAction
import androidx.core.net.toUri
import com.google.zxing.WriterException
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import mozilla.components.concept.base.crash.Breadcrumb
import mozilla.components.concept.base.crash.CrashReporting
import mozilla.components.concept.engine.prompt.ShareData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.components.menu.share.QRCodeGenerator
import org.mozilla.fenix.components.share.CacheHelper
import org.mozilla.fenix.components.share.DefaultShareSheetLauncher
import org.mozilla.fenix.components.share.QR_CODE_URI_KEY
import org.mozilla.fenix.components.share.SEND_TO_DEVICES_ACTION
import org.mozilla.fenix.components.share.SendToDevicesDialogFragment
import org.mozilla.fenix.components.share.ShareDelegate
import org.mozilla.fenix.components.share.ShareSheetChooserAction
import org.mozilla.fenix.components.share.qrCacheFileName
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class ShareSheetLauncherTest {

    private val mockContext = mockk<Context>(relaxed = true)
    private val mockShareDelegate: ShareDelegate =
        mockk(relaxed = true) {
            every { share(any(), any()) } just runs
            every { shareWithChooserActions(any(), any(), any()) } just runs
        }

    private val mockCacheHelper =
        mockk<CacheHelper> {
            every { saveBitmapToCache(any(), any(), any()) } returns "content://cacheDir/qr_code.png".toUri()
        }
    private val mockQRCodeGenerator =
        mockk<QRCodeGenerator> {
            every { generateQRCodeImage(any(), any(), any(), any()) } returns mockk<Bitmap>()
        }
    private val mockCrashReporter = mockk<CrashReporting>(relaxed = true)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class) private val testDispatcher = UnconfinedTestDispatcher()

    private val launcher =
        DefaultShareSheetLauncher(
            applicationContext = mockContext,
            qrCodeGenerator = mockQRCodeGenerator,
            cacheHelper = mockCacheHelper,
            scope = CoroutineScope(testDispatcher),
            ioDispatcher = testDispatcher,
            homeActivityClass = Activity::class.java,
            shareDelegate = mockShareDelegate,
            crashReporter = mockCrashReporter,
        )

    @Config(sdk = [33])
    @Test
    fun `WHEN native share sheet triggered on older API THEN share is invoked`() {
        launcher.showSystemShareSheet(
            id = "123",
            url = "https://www.mozilla.org",
            title = "Mozilla",
            isCustomTab = false,
        )

        verify { mockShareDelegate.share(any(), any()) }
    }

    @Config(sdk = [33])
    @Test
    fun `GIVEN API level below 34 WHEN native share sheet triggered THEN basic share is used`() {
        launcher.showSystemShareSheet(
            id = "123",
            url = "https://www.mozilla.org",
            title = "Mozilla",
        )

        verify { mockShareDelegate.share(any(), any()) }
        verify(exactly = 0) { mockShareDelegate.shareWithChooserActions(any(), any(), any()) }
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN API level 34 and valid tab id WHEN native share sheet triggered THEN chooser actions share is used`() {
        launcher.showSystemShareSheet(
            id = "123",
            url = "https://www.mozilla.org",
            title = "Mozilla",
        )

        verify { mockShareDelegate.shareWithChooserActions(any(), any(), any()) }
        verify(exactly = 0) { mockShareDelegate.share(any(), any()) }
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN API level 34 and null tab id WHEN native share sheet triggered THEN basic share is used`() {
        launcher.showSystemShareSheet(
            id = null,
            url = "https://www.mozilla.org",
            title = "Mozilla",
        )

        verify { mockShareDelegate.share(any(), any()) }
        verify(exactly = 0) { mockShareDelegate.shareWithChooserActions(any(), any(), any()) }
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN text and subject WHEN single url share is triggered THEN share is invoked with combined text and subject`() {
        launcher.showSystemShareSheet(
            id = null,
            url = "https://www.mozilla.org",
            title = "Mozilla",
            text = "Check this out",
            subject = "A subject",
        )

        verify {
            mockShareDelegate.share(
                text = "Check this out\nhttps://www.mozilla.org",
                subject = "A subject",
            )
        }
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN a subject but no text WHEN single url share is triggered THEN share uses the url as text and subject over title`() {
        launcher.showSystemShareSheet(
            id = null,
            url = "https://www.mozilla.org",
            title = "Mozilla",
            subject = "A subject",
        )

        verify {
            mockShareDelegate.share(
                text = "https://www.mozilla.org",
                subject = "A subject",
            )
        }
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN text and subject and a valid tab id WHEN native share sheet triggered THEN chooser actions share receives combined text and subject`() {
        launcher.showSystemShareSheet(
            id = "123",
            url = "https://www.mozilla.org",
            title = "Mozilla",
            text = "Check this out",
            subject = "A subject",
        )

        verify {
            mockShareDelegate.shareWithChooserActions(
                text = "Check this out\nhttps://www.mozilla.org",
                subject = "A subject",
                actions = any(),
            )
        }
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN an empty subject but a title WHEN single url share is triggered THEN share falls back to the title`() {
        launcher.showSystemShareSheet(
            id = null,
            url = "https://www.mozilla.org",
            title = "Mozilla",
            subject = "",
        )

        verify {
            mockShareDelegate.share(
                text = "https://www.mozilla.org",
                subject = "Mozilla",
            )
        }
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN a private tab WHEN native share sheet triggered THEN chooser actions share is still used`() {
        launcher.showSystemShareSheet(
            id = "123",
            url = "https://www.mozilla.org",
            title = "Mozilla",
            isPrivate = true,
        )

        verify { mockShareDelegate.shareWithChooserActions(any(), any(), any()) }
        verify(exactly = 0) { mockShareDelegate.share(any(), any()) }
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN API 34 and valid id WHEN native share sheet triggered THEN four chooser actions are passed`() {
        val actionsSlot = slot<Array<ChooserAction>>()
        every { mockShareDelegate.shareWithChooserActions(any(), any(), capture(actionsSlot)) } just runs

        launcher.showSystemShareSheet(
            id = "123",
            url = "https://www.mozilla.org",
            title = "Mozilla",
        )

        assertEquals(4, actionsSlot.captured.size)
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN no QR chooser action WHEN sharing a private page THEN do not generate or cache a QR code`() {
        val actionsSlot = slot<Array<ChooserAction>>()
        every { mockShareDelegate.shareWithChooserActions(any(), any(), capture(actionsSlot)) } just runs

        launcher.showSystemShareSheet(
            id = "private-test",
            url = "https://fixture.example.invalid/",
            title = "Fixture",
            isPrivate = true,
            chooserActions = listOf(ShareSheetChooserAction.SEND_TO_DEVICES),
        )

        verify(exactly = 0) { mockQRCodeGenerator.generateQRCodeImage(any(), any(), any(), any()) }
        verify(exactly = 0) { mockCacheHelper.saveBitmapToCache(any(), any(), any()) }
        verify {
            mockShareDelegate.shareWithChooserActions(
                text = "https://fixture.example.invalid/",
                subject = "Fixture",
                actions = any(),
            )
        }
        assertEquals(1, actionsSlot.captured.size)
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN default aggregate chooser actions WHEN sharing one private item THEN do not generate or cache QR`() {
        val actionsSlot = slot<Array<ChooserAction>>()
        every { mockShareDelegate.shareWithChooserActions(any(), any(), capture(actionsSlot)) } just runs

        launcher.showSystemShareSheet(
            items = listOf(ShareData(url = "https://fixture.example.invalid/", title = "Fixture", private = true)),
            isPrivate = true,
        )

        verify(exactly = 0) { mockQRCodeGenerator.generateQRCodeImage(any(), any(), any(), any()) }
        verify(exactly = 0) { mockCacheHelper.saveBitmapToCache(any(), any(), any()) }
        assertEquals(1, actionsSlot.captured.size)
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN QR action explicitly offered WHEN sharing one item THEN preserve QR action and existing generation`() {
        val actionsSlot = slot<Array<ChooserAction>>()
        every { mockShareDelegate.shareWithChooserActions(any(), any(), capture(actionsSlot)) } just runs

        launcher.showSystemShareSheet(
            items = listOf(ShareData(url = "https://fixture.example.invalid/", title = "Fixture", private = true)),
            isPrivate = true,
            chooserActions = listOf(ShareSheetChooserAction.QR_CODE),
        )

        verify(exactly = 1) { mockQRCodeGenerator.generateQRCodeImage("https://fixture.example.invalid/", any(), any(), any()) }
        verify(exactly = 1) { mockCacheHelper.saveBitmapToCache(any(), any(), any()) }
        assertEquals(1, actionsSlot.captured.size)
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN same URL WHEN sharing normal and private pages THEN Send actions retain their original data`() {
        val actionsSlot = slot<Array<ChooserAction>>()
        every { mockShareDelegate.shareWithChooserActions(any(), any(), capture(actionsSlot)) } just runs
        val url = "https://fixture.example.invalid/same"

        launcher.showSystemShareSheet(
            id = "normal-tab",
            url = url,
            title = "Normal fixture",
            chooserActions = listOf(ShareSheetChooserAction.SEND_TO_DEVICES),
        )
        val normalAction = actionsSlot.captured.single().action

        launcher.showSystemShareSheet(
            items = listOf(ShareData(url = url, title = "Private fixture", private = true)),
            isPrivate = true,
            chooserActions = listOf(ShareSheetChooserAction.SEND_TO_DEVICES),
        )
        val privateAction = actionsSlot.captured.single().action

        assertIndependentActivityActions(normalAction, privateAction)
        val normalIntent = shadowOf(normalAction).savedIntent
        val privateIntent = shadowOf(privateAction).savedIntent
        assertEquals(SEND_TO_DEVICES_ACTION, normalIntent.action)
        assertEquals(SEND_TO_DEVICES_ACTION, privateIntent.action)
        assertEquals(listOf(url), normalIntent.getStringArrayListExtra(SendToDevicesDialogFragment.EXTRA_URLS))
        assertEquals(listOf(url), privateIntent.getStringArrayListExtra(SendToDevicesDialogFragment.EXTRA_URLS))
        assertEquals(
            listOf("Normal fixture"),
            normalIntent.getStringArrayListExtra(SendToDevicesDialogFragment.EXTRA_TITLES),
        )
        assertEquals(
            listOf("Private fixture"),
            privateIntent.getStringArrayListExtra(SendToDevicesDialogFragment.EXTRA_TITLES),
        )
        assertEquals(
            SendToDevicesDialogFragment.PRIVACY_NORMAL,
            normalIntent.getStringExtra(SendToDevicesDialogFragment.EXTRA_PRIVACY),
        )
        assertEquals(
            SendToDevicesDialogFragment.PRIVACY_PRIVATE,
            privateIntent.getStringExtra(SendToDevicesDialogFragment.EXTRA_PRIVACY),
        )
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN same tab WHEN sharing QR after page changes THEN older action keeps its original URI`() {
        val actionsSlot = slot<Array<ChooserAction>>()
        every { mockShareDelegate.shareWithChooserActions(any(), any(), capture(actionsSlot)) } just runs
        val firstUrl = "https://fixture.example.invalid/first"
        val secondUrl = "https://fixture.example.invalid/second"
        val firstUri = "content://cacheDir/first.png".toUri()
        val secondUri = "content://cacheDir/second.png".toUri()
        every { mockCacheHelper.saveBitmapToCache(any(), any(), qrCacheFileName(firstUrl)) } returns firstUri
        every { mockCacheHelper.saveBitmapToCache(any(), any(), qrCacheFileName(secondUrl)) } returns secondUri

        launcher.showSystemShareSheet(
            id = "same-tab",
            url = firstUrl,
            title = "First fixture",
            isPrivate = true,
            chooserActions = listOf(ShareSheetChooserAction.QR_CODE),
        )
        val firstAction = actionsSlot.captured.single().action

        launcher.showSystemShareSheet(
            id = "same-tab",
            url = secondUrl,
            title = "Second fixture",
            isPrivate = true,
            chooserActions = listOf(ShareSheetChooserAction.QR_CODE),
        )
        val secondAction = actionsSlot.captured.single().action

        assertIndependentActivityActions(firstAction, secondAction)
        assertEquals(firstUri.toString(), shadowOf(firstAction).savedIntent.getStringExtra(QR_CODE_URI_KEY))
        assertEquals(secondUri.toString(), shadowOf(secondAction).savedIntent.getStringExtra(QR_CODE_URI_KEY))
        verify(exactly = 2) { mockQRCodeGenerator.generateQRCodeImage(any(), any(), any(), any()) }
        verify(exactly = 2) { mockCacheHelper.saveBitmapToCache(any(), any(), any()) }
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN same aggregate URL WHEN sharing QR twice THEN create independent activity actions`() {
        val actionsSlot = slot<Array<ChooserAction>>()
        every { mockShareDelegate.shareWithChooserActions(any(), any(), capture(actionsSlot)) } just runs
        val items = listOf(ShareData(url = "https://fixture.example.invalid/", title = "Fixture", private = true))
        val actions = listOf(ShareSheetChooserAction.QR_CODE)

        launcher.showSystemShareSheet(items = items, isPrivate = true, chooserActions = actions)
        val firstAction = actionsSlot.captured.single().action
        launcher.showSystemShareSheet(items = items, isPrivate = true, chooserActions = actions)
        val secondAction = actionsSlot.captured.single().action

        assertIndependentActivityActions(firstAction, secondAction)
        assertEquals(
            shadowOf(firstAction).savedIntent.getStringExtra(QR_CODE_URI_KEY),
            shadowOf(secondAction).savedIntent.getStringExtra(QR_CODE_URI_KEY),
        )
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN colliding URL hashes WHEN sharing QR THEN isolate cache names and reuse the same URL name`() {
        val actionsSlot = slot<Array<ChooserAction>>()
        every { mockShareDelegate.shareWithChooserActions(any(), any(), capture(actionsSlot)) } just runs
        val firstUrl = "https://fixture.example.invalid/Aa"
        val secondUrl = "https://fixture.example.invalid/BB"
        assertEquals(firstUrl.hashCode(), secondUrl.hashCode())

        val firstName = qrCacheFileName(firstUrl)
        val secondName = qrCacheFileName(secondUrl)
        assertEquals("arfox-qr-6d25a279b62476ee3fd86336d4c61369e10c9e005745f3300598ba360ede7434", firstName)
        assertEquals("arfox-qr-b42f75dfb58c8aa8b33802b5c4c5d9ac031776a79f592ce1dca40249d5fcc922", secondName)
        assertNotEquals(firstName, secondName)
        val firstUri = "content://cacheDir/$firstName.png".toUri()
        val secondUri = "content://cacheDir/$secondName.png".toUri()
        every { mockCacheHelper.saveBitmapToCache(any(), any(), firstName) } returns firstUri
        every { mockCacheHelper.saveBitmapToCache(any(), any(), secondName) } returns secondUri
        val actions = listOf(ShareSheetChooserAction.QR_CODE)

        launcher.showSystemShareSheet(
            id = "private-test",
            url = firstUrl,
            title = "First fixture",
            isPrivate = true,
            chooserActions = actions,
        )
        val firstAction = actionsSlot.captured.single().action

        launcher.showSystemShareSheet(
            items = listOf(ShareData(url = secondUrl, title = "Second fixture", private = true)),
            isPrivate = true,
            chooserActions = actions,
        )
        val secondAction = actionsSlot.captured.single().action

        launcher.showSystemShareSheet(
            items = listOf(ShareData(url = firstUrl, title = "First fixture again", private = true)),
            isPrivate = true,
            chooserActions = actions,
        )
        val repeatedAction = actionsSlot.captured.single().action

        assertIndependentActivityActions(firstAction, secondAction)
        assertIndependentActivityActions(firstAction, repeatedAction)
        assertEquals(firstUri.toString(), shadowOf(firstAction).savedIntent.getStringExtra(QR_CODE_URI_KEY))
        assertEquals(secondUri.toString(), shadowOf(secondAction).savedIntent.getStringExtra(QR_CODE_URI_KEY))
        assertEquals(firstUri.toString(), shadowOf(repeatedAction).savedIntent.getStringExtra(QR_CODE_URI_KEY))
        verify(exactly = 2) { mockCacheHelper.saveBitmapToCache(any(), any(), firstName) }
        verify(exactly = 1) { mockCacheHelper.saveBitmapToCache(any(), any(), secondName) }
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN QR code generation fails WHEN native share sheet triggered THEN remaining 3 chooser actions are still passed`() {
        every { mockQRCodeGenerator.generateQRCodeImage(any(), any(), any(), any()) } throws
            WriterException("Data too big")
        val actionsSlot = slot<Array<ChooserAction>>()
        every { mockShareDelegate.shareWithChooserActions(any(), any(), capture(actionsSlot)) } just runs

        launcher.showSystemShareSheet(
            id = "123",
            url = "https://www.mozilla.org",
            title = "Mozilla",
        )

        verify { mockShareDelegate.shareWithChooserActions(any(), any(), any()) }
        assertEquals(3, actionsSlot.captured.size)
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN QR code generation fails WHEN native share sheet triggered THEN the exception is reported`() {
        val exception = WriterException("Data too big")
        every { mockQRCodeGenerator.generateQRCodeImage(any(), any(), any(), any()) } throws exception

        launcher.showSystemShareSheet(
            id = "123",
            url = "https://www.mozilla.org",
            title = "Mozilla",
        )

        verify { mockCrashReporter.recordCrashBreadcrumb(any<Breadcrumb>()) }
        verify { mockCrashReporter.submitCaughtException(exception) }
    }

    @Config(sdk = [34])
    @Test
    fun `WHEN showSystemShareSheet is called with multiple items THEN chooser actions share is invoked with numbered urls joined by newlines`() {
        val items =
            listOf(
                ShareData(url = "https://mozilla.org", title = "Mozilla", private = false),
                ShareData(url = "https://firefox.com", title = "Firefox", private = false),
            )

        launcher.showSystemShareSheet(items = items)

        verify {
            mockShareDelegate.shareWithChooserActions(
                text = "1. https://mozilla.org\n2. https://firefox.com",
                subject = "Mozilla",
                actions = any(),
            )
        }
    }

    @Config(sdk = [34])
    @Test
    fun `WHEN showSystemShareSheet is called with multiple items THEN only the send-to-devices chooser action is passed`() {
        val actionsSlot = slot<Array<ChooserAction>>()
        every { mockShareDelegate.shareWithChooserActions(any(), any(), capture(actionsSlot)) } just runs
        val items =
            listOf(
                ShareData(url = "https://mozilla.org", title = "Mozilla", private = false),
                ShareData(url = "https://firefox.com", title = "Firefox", private = false),
            )

        launcher.showSystemShareSheet(items = items)

        assertEquals(1, actionsSlot.captured.size)
    }

    @Config(sdk = [34])
    @Test
    fun `WHEN showSystemShareSheet is called with a single item THEN chooser actions share is invoked with that url`() {
        val items = listOf(ShareData(url = "https://mozilla.org", title = "Mozilla", private = false))

        launcher.showSystemShareSheet(items = items)

        verify {
            mockShareDelegate.shareWithChooserActions(
                text = "https://mozilla.org",
                subject = "Mozilla",
                actions = any(),
            )
        }
    }

    @Config(sdk = [34])
    @Test
    fun `GIVEN text WHEN showSystemShareSheet is called with a single item THEN chooser actions share is invoked with the text and url`() {
        val items = listOf(ShareData(url = "https://mozilla.org", title = "Mozilla", private = false))

        launcher.showSystemShareSheet(items = items, text = "Check this out")

        verify {
            mockShareDelegate.shareWithChooserActions(
                text = "Check this out\nhttps://mozilla.org",
                subject = "Mozilla",
                actions = any(),
            )
        }
    }

    @Config(sdk = [34])
    @Test
    fun `WHEN showSystemShareSheet is called with items containing null urls THEN null urls are excluded from share text`() {
        val items =
            listOf(
                ShareData(url = "https://mozilla.org", title = "Mozilla", private = false),
                ShareData(url = null, title = "No URL", private = false),
            )

        launcher.showSystemShareSheet(items = items)

        verify {
            mockShareDelegate.shareWithChooserActions(
                text = "https://mozilla.org",
                subject = "Mozilla",
                actions = any(),
            )
        }
    }

    @Config(sdk = [34])
    @Test
    fun `WHEN showSystemShareSheet is called with empty items THEN share is invoked with empty text`() {
        launcher.showSystemShareSheet(items = emptyList())

        verify { mockShareDelegate.shareWithChooserActions(text = "", subject = "", actions = any()) }
    }

    @Config(sdk = [34])
    @Test
    fun `WHEN showSystemShareSheet is called with multiple items and a subject THEN chooser actions share is invoked with the subject`() {
        val items =
            listOf(
                ShareData(url = "https://mozilla.org", title = "Mozilla", private = false),
                ShareData(url = "https://firefox.com", title = "Firefox", private = false),
            )

        launcher.showSystemShareSheet(items = items, subject = "My collection")

        verify {
            mockShareDelegate.shareWithChooserActions(
                text = "1. https://mozilla.org\n2. https://firefox.com",
                subject = "My collection",
                actions = any(),
            )
        }
    }

    @Config(sdk = [33])
    @Test
    fun `GIVEN API level below 34 WHEN showSystemShareSheet is called with multiple items THEN basic share is used`() {
        val items =
            listOf(
                ShareData(url = "https://mozilla.org", title = "Mozilla", private = false),
                ShareData(url = "https://firefox.com", title = "Firefox", private = false),
            )

        launcher.showSystemShareSheet(items = items)

        verify {
            mockShareDelegate.share(
                text = "1. https://mozilla.org\n2. https://firefox.com",
                subject = "Mozilla",
            )
        }
        verify(exactly = 0) { mockShareDelegate.shareWithChooserActions(any(), any(), any()) }
    }

    private fun assertIndependentActivityActions(first: PendingIntent, second: PendingIntent) {
        assertNotEquals(first, second)
        assertTrue(first.isActivity)
        assertTrue(second.isActivity)
        assertTrue(first.isImmutable)
        assertTrue(second.isImmutable)

        val firstShadow = shadowOf(first)
        val secondShadow = shadowOf(second)
        assertEquals(0, firstShadow.flags and PendingIntent.FLAG_UPDATE_CURRENT)
        assertEquals(0, secondShadow.flags and PendingIntent.FLAG_UPDATE_CURRENT)
        assertTrue((firstShadow.flags and PendingIntent.FLAG_CANCEL_CURRENT) != 0)
        assertTrue((secondShadow.flags and PendingIntent.FLAG_CANCEL_CURRENT) != 0)

        val firstIntent = firstShadow.savedIntent
        val secondIntent = secondShadow.savedIntent
        assertEquals(Activity::class.java.name, firstIntent.component?.className)
        assertEquals(firstIntent.component, secondIntent.component)
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, firstIntent.flags)
        assertEquals(firstIntent.flags, secondIntent.flags)
        assertNotNull(firstIntent.identifier)
        assertNotNull(secondIntent.identifier)
        assertNotEquals(firstIntent.identifier, secondIntent.identifier)
        assertFalse(firstIntent.filterEquals(secondIntent))
    }
}
