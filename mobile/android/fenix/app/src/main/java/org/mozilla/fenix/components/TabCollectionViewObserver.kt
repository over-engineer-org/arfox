/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components

import androidx.annotation.MainThread
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import mozilla.components.feature.tab.collections.TabCollection

/**
 * TabCollectionStorage supplies a new Room-backed LiveData for every request. Keep only one
 * subscription per fragment view so repeated onStart calls don't accumulate active collectors.
 */
internal class TabCollectionViewObserver {
    private var subscribedOwner: LifecycleOwner? = null

    @MainThread
    fun observe(
        owner: LifecycleOwner,
        collections: () -> LiveData<List<TabCollection>>,
        onChanged: (List<TabCollection>) -> Unit,
    ) {
        if (subscribedOwner === owner || owner.lifecycle.currentState == Lifecycle.State.DESTROYED) return

        subscribedOwner = owner
        owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                if (subscribedOwner === owner) subscribedOwner = null
                owner.lifecycle.removeObserver(this)
            }
        })
        collections().observe(owner) { onChanged(it) }
    }
}
