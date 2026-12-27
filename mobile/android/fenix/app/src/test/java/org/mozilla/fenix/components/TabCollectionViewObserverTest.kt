/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import mozilla.components.feature.tab.collections.TabCollection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TabCollectionViewObserverTest {
    @Test
    fun `WHEN the same view repeatedly starts THEN only one source emits and updates`() {
        val owner = ViewOwner()
        val source = RecordingSources()
        val subscription = TabCollectionViewObserver()
        var emissions = 0

        repeat(5) {
            subscription.observe(owner, source::newSource) { emissions++ }
            owner.start()
            owner.stop()
        }
        subscription.observe(owner, source::newSource) { emissions++ }
        owner.start()

        assertEquals(1, source.created.size)
        assertEquals(1, emissions)
        assertTrue(source.created.single().hasActiveObservers())
        source.publish()
        assertEquals(2, emissions)
    }

    @Test
    fun `WHEN a view stops and restarts THEN only latest changes are delivered once`() {
        val owner = ViewOwner()
        val source = RecordingSources()
        val subscription = TabCollectionViewObserver()
        var emissions = 0
        subscription.observe(owner, source::newSource) { emissions++ }
        owner.start()
        assertEquals(1, emissions)

        owner.stop()
        assertFalse(source.created.single().hasActiveObservers())
        source.publish()
        source.publish()
        assertEquals(1, emissions)

        subscription.observe(owner, source::newSource) { emissions++ }
        owner.start()
        assertEquals(1, source.created.size)
        assertEquals(2, emissions)
    }

    @Test
    fun `WHEN a view is destroyed THEN its observer detaches and replacement receives a fresh initial emission`() {
        val firstOwner = ViewOwner()
        val source = RecordingSources()
        val subscription = TabCollectionViewObserver()
        var oldEmissions = 0
        var newEmissions = 0
        subscription.observe(firstOwner, source::newSource) { oldEmissions++ }
        firstOwner.start()
        firstOwner.stop()
        firstOwner.destroy()
        assertFalse(source.created.single().hasObservers())

        subscription.observe(firstOwner, source::newSource) { oldEmissions++ }
        assertEquals(1, source.created.size)
        val secondOwner = ViewOwner()
        subscription.observe(secondOwner, source::newSource) { newEmissions++ }
        secondOwner.start()
        assertEquals(2, source.created.size)
        assertEquals(1, oldEmissions)
        assertEquals(1, newEmissions)
        source.publish()
        assertEquals(1, oldEmissions)
        assertEquals(2, newEmissions)
    }

    private class ViewOwner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this)

        init {
            lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        }

        fun start() = lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
        fun stop() = lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        fun destroy() = lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }

    private class RecordingSources {
        val created = mutableListOf<MutableLiveData<List<TabCollection>>>()

        fun newSource(): LiveData<List<TabCollection>> =
            MutableLiveData<List<TabCollection>>(emptyList()).also { created += it }

        fun publish() = created.forEach { it.value = emptyList() }
    }
}
