/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.browser.thumbnails.storage

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import mozilla.components.concept.base.images.ImageLoadRequest
import mozilla.components.concept.base.images.ImageSaveRequest
import mozilla.components.support.test.robolectric.testContext
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A valid adversarial worker schedule: a more recently queued worker can run before an older one.
 * A single ordered mutation dispatcher must still preserve the storage API's submission order.
 */
@RunWith(AndroidJUnit4::class)
class ThumbnailStorageMutationOrderTest {
    private class ReorderingDispatcher : CoroutineDispatcher() {
        private val workers = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            workers.addLast(block)
        }

        fun drainNewestFirst() {
            while (workers.isNotEmpty()) {
                workers.removeLast().run()
            }
        }
    }

    private fun bitmap(color: Int = Color.RED): Bitmap =
        Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    private fun thumbnail(id: String, isPrivate: Boolean): ByteArray? =
        (if (isPrivate) privateDiskCache else sharedDiskCache)
            .getThumbnailData(testContext, ImageLoadRequest(id, 8, isPrivate))

    @Before
    @After
    fun cleanUp() {
        sharedDiskCache.clear(testContext)
        privateDiskCache.clear(testContext)
    }

    @Test
    fun `queued private write cannot recreate a removed private thumbnail`() {
        val dispatcher = ReorderingDispatcher()
        val storage = ThumbnailStorage(testContext, dispatcher)
        val normalBitmap = bitmap(Color.BLUE)
        val privateBitmap = bitmap()
        try {
            val normal = storage.saveThumbnail(ImageSaveRequest("same-test-id", false), normalBitmap)
            val privateSave = storage.saveThumbnail(ImageSaveRequest("same-test-id", true), privateBitmap)
            val removal = storage.deleteThumbnail("same-test-id", isPrivate = true)

            dispatcher.drainNewestFirst()

            assertTrue(normal.isCompleted && privateSave.isCompleted && removal.isCompleted)
            assertNull(thumbnail("same-test-id", isPrivate = true))
            assertNotNull(thumbnail("same-test-id", isPrivate = false))
        } finally {
            normalBitmap.recycle()
            privateBitmap.recycle()
        }
    }

    @Test
    fun `clear removes pending private and normal writes`() {
        val dispatcher = ReorderingDispatcher()
        val storage = ThumbnailStorage(testContext, dispatcher)
        val privateBitmap = bitmap()
        val normalBitmap = bitmap(Color.BLUE)
        try {
            val privateSave = storage.saveThumbnail(ImageSaveRequest("private-test-id", true), privateBitmap)
            val normalSave = storage.saveThumbnail(ImageSaveRequest("normal-test-id", false), normalBitmap)
            val clear = storage.clearThumbnails()

            dispatcher.drainNewestFirst()

            assertTrue(privateSave.isCompleted && normalSave.isCompleted && clear.isCompleted)
            assertNull(thumbnail("private-test-id", isPrivate = true))
            assertNull(thumbnail("normal-test-id", isPrivate = false))
        } finally {
            privateBitmap.recycle()
            normalBitmap.recycle()
        }
    }

    @Test
    fun `new preview submitted after clear is retained`() {
        val dispatcher = ReorderingDispatcher()
        val storage = ThumbnailStorage(testContext, dispatcher)
        val old = bitmap()
        val newer = bitmap(Color.BLUE)
        try {
            storage.saveThumbnail(ImageSaveRequest("old-test-id", true), old)
            storage.clearThumbnails()
            val newSave = storage.saveThumbnail(ImageSaveRequest("new-test-id", true), newer)

            dispatcher.drainNewestFirst()

            assertTrue(newSave.isCompleted)
            assertNull(thumbnail("old-test-id", isPrivate = true))
            assertNotNull(thumbnail("new-test-id", isPrivate = true))
        } finally {
            old.recycle()
            newer.recycle()
        }
    }

    @Test
    fun `cancelled queued write does not persist a private bitmap`() {
        val dispatcher = ReorderingDispatcher()
        val storage = ThumbnailStorage(testContext, dispatcher)
        val privateBitmap = bitmap()
        try {
            val pending = storage.saveThumbnail(ImageSaveRequest("cancelled-test-id", true), privateBitmap)
            pending.cancel()
            val removal = storage.deleteThumbnail("cancelled-test-id", isPrivate = true)

            dispatcher.drainNewestFirst()

            assertTrue(pending.isCancelled && removal.isCompleted)
            assertNull(thumbnail("cancelled-test-id", isPrivate = true))
        } finally {
            privateBitmap.recycle()
        }
    }
}
