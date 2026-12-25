/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.browser.thumbnails.storage

import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Run a request on the thumbnail worker dispatcher as a child of its caller.
 *
 * Cancellation cancels queued/suspending producer work, rather than only cancelling the awaiter.
 * A blocking decoder can finish after cancellation. In that case the cancellable continuation
 * releases the undelivered result exactly once, including the resume-before-delivery race.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun <T> loadOwnedThumbnail(
    dispatcher: CoroutineDispatcher,
    releaseUndelivered: (T) -> Unit,
    load: suspend () -> T,
): T = suspendCancellableCoroutine { continuation ->
    val producer = CoroutineScope(continuation.context).launch(dispatcher, start = CoroutineStart.LAZY) {
        try {
            val value = load()
            continuation.resume(value) { _, undelivered, _ ->
                releaseUndelivered(undelivered)
            }
        } catch (cancelled: CancellationException) {
            continuation.cancel(cancelled)
        } catch (error: Throwable) {
            continuation.resumeWithException(error)
        }
    }
    continuation.invokeOnCancellation { producer.cancel() }
    producer.start()
}
