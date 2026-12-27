/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.components.menu

import android.os.Build
import android.view.Window
import android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.annotation.RequiresApi
import java.util.function.Consumer
import kotlin.math.roundToInt

/** The only supported native blur scope; private and secure windows are always opaque. */
internal fun arfoxMenuBackdropAllowed(
    accessPoint: MenuAccessPoint,
    privateMode: Boolean,
    secureWindow: Boolean,
    sdk: Int,
    animationsEnabled: Boolean,
): Boolean =
    sdk >= Build.VERSION_CODES.S && !privateMode && !secureWindow && animationsEnabled &&
        (accessPoint == MenuAccessPoint.Browser || accessPoint == MenuAccessPoint.Home)

/**
 * System-composited menu backdrop on Android 12+. This blurs the activity behind the dialog
 * (not the dialog's foreground) and never captures page pixels. The system may disable blur
 * at any time; the enclosing sheet immediately returns to readable opaque paint.
 */
@RequiresApi(Build.VERSION_CODES.S)
internal class ArfoxMenuBackdrop(
    private val window: Window,
    private val isEligible: () -> Boolean,
    private val onAvailable: (Boolean) -> Unit,
) {
    private val manager = window.windowManager
    private val originalFlags = window.attributes.flags
    private val originalRadius = window.attributes.blurBehindRadius
    private var registered = false
    private var closed = false

    private val listener = Consumer<Boolean> { supported ->
        if (!closed) {
            val attrs = window.attributes
            val enabled = supported && isEligible() && window.decorView.isAttachedToWindow &&
                (attrs.flags and FLAG_SECURE) == 0
            attrs.flags = if (enabled) attrs.flags or FLAG_BLUR_BEHIND else attrs.flags and FLAG_BLUR_BEHIND.inv()
            attrs.blurBehindRadius = if (enabled) blurRadiusPx() else 0
            window.attributes = attrs
            onAvailable(enabled)
        }
    }

    fun start() {
        if (!closed && !registered) {
            registered = true
            manager.addCrossWindowBlurEnabledListener(window.context.mainExecutor, listener)
        }
    }

    /** Re-check eligibility if host browsing mode changes while the dialog is open. */
    fun refresh() {
        if (!closed && registered) listener.accept(manager.isCrossWindowBlurEnabled)
    }

    fun close() {
        if (closed) return
        closed = true
        if (registered) {
            manager.removeCrossWindowBlurEnabledListener(listener)
        }
        val attrs = window.attributes
        // Restore only the settings this controller owns. Never clear unrelated or secure flags.
        attrs.flags = if ((originalFlags and FLAG_BLUR_BEHIND) != 0) {
            attrs.flags or FLAG_BLUR_BEHIND
        } else {
            attrs.flags and FLAG_BLUR_BEHIND.inv()
        }
        attrs.blurBehindRadius = originalRadius
        window.attributes = attrs
        onAvailable(false)
    }

    @Suppress("MagicNumber")
    private fun blurRadiusPx(): Int =
        (18f * window.context.resources.displayMetrics.density).roundToInt().coerceIn(12, 36)
}
