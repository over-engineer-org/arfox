/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.browser.thumbnails.storage

import java.util.ArrayDeque
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OwnedThumbnailRequestTest {
    @Test
    fun `cancelled queued request never starts work`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var started = false
        val caller = launch(start = CoroutineStart.UNDISPATCHED) {
            loadOwnedThumbnail(dispatcher, releaseUndelivered = { _: Unit -> }) {
                started = true
            }
        }
        caller.cancelAndJoin()
        runCurrent()
        assertFalse(started)
    }

    @Test
    fun `superseding a slow loader cancels its producer`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val started = CompletableDeferred<Unit>()
        var producerCancelled = false
        var delivered = false
        val caller = launch {
            loadOwnedThumbnail(dispatcher, releaseUndelivered = { _: Unit -> }) {
                try {
                    started.complete(Unit)
                    awaitCancellation()
                } finally {
                    producerCancelled = true
                }
            }
            delivered = true
        }

        started.await()
        caller.cancelAndJoin()
        assertTrue(producerCancelled)
        assertFalse(delivered)
    }

    @Test
    fun `successful result transfers ownership without releasing`() = runTest {
        val bitmap = Any()
        var released = 0
        val loaded = loadOwnedThumbnail(StandardTestDispatcher(testScheduler), { _: Any -> released++ }) { bitmap }
        assertSame(bitmap, loaded)
        assertEquals(0, released)
    }

    @Test
    fun `cancellation after decode but before caller dispatch releases once`() {
        val callerQueue = QueueDispatcher()
        val workerQueue = QueueDispatcher()
        val bitmap = Any()
        var delivered: Any? = null
        val released = mutableListOf<Any>()
        val scope = CoroutineScope(Job() + callerQueue)
        val caller = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            delivered = loadOwnedThumbnail(workerQueue, { released.add(it) }) { bitmap }
        }

        // The worker returned a bitmap and queued continuation delivery, but the UI has not resumed.
        workerQueue.drain()
        assertNull(delivered)
        assertTrue(released.isEmpty())

        caller.cancel()
        callerQueue.drain()
        workerQueue.drain()
        assertNull(delivered)
        assertEquals(listOf(bitmap), released)
        assertTrue(caller.isCompleted)
        scope.coroutineContext[Job]?.cancel()
    }

    private class QueueDispatcher : CoroutineDispatcher() {
        private val tasks = ArrayDeque<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            tasks.addLast(block)
        }

        fun drain() {
            while (tasks.isNotEmpty()) {
                tasks.removeFirst().run()
            }
        }
    }
}
