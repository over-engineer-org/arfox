/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.tabstray.ui.animation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.scene.Scene
import androidx.navigationevent.NavigationEvent
import mozilla.components.compose.base.theme.ArdiaTokens
import org.mozilla.fenix.tabstray.navigation.TabManagerNavDestination

/** Ardia ease-in-out transition for rare full-screen navigation. */
private val ArdiaNavigationSpec: FiniteAnimationSpec<IntOffset> =
    tween(
        durationMillis = ArdiaTokens.Motion.PROFILE_SETTLE_MS,
        easing = ArdiaTokens.Motion.easeInOut,
)

private val EnteringTransitionDirection = AnimatedContentTransitionScope.SlideDirection.Start

private val LeavingTransitionDirection = AnimatedContentTransitionScope.SlideDirection.End

private typealias TabManagerScene = Scene<TabManagerNavDestination>

/**
 * Animation spec for transitioning from the Tab Manager's root screen to other tab screens, such as Tab Search.
 *
 * This performs a right-to-left transition when navigating to a new screen.
 */
internal fun defaultTransitionSpec(): AnimatedContentTransitionScope<TabManagerScene>.() -> ContentTransform = {
    slideIntoContainer(
        towards = EnteringTransitionDirection,
        animationSpec = ArdiaNavigationSpec,
    ) togetherWith
        slideOutOfContainer(
            towards = EnteringTransitionDirection,
            animationSpec = ArdiaNavigationSpec,
        )
}

/**
 * Animation spec for transitioning from a screen, such as Tab Search, back to the Tab Manager's root screen via the
 * back button.
 *
 * This performs a left-to-right transition when leaving a screen.
 */
internal fun popTransitionSpec(): AnimatedContentTransitionScope<TabManagerScene>.() -> ContentTransform = {
    slideIntoContainer(
        towards = LeavingTransitionDirection,
        animationSpec = ArdiaNavigationSpec,
    ) togetherWith
        slideOutOfContainer(
            towards = LeavingTransitionDirection,
            animationSpec = ArdiaNavigationSpec,
        )
}

/**
 * Animation spec for transitioning from a screen, such as Tab Search, back to the Tab Manager's root screen via the
 * navigate back gesture.
 *
 * This scales out the current screen, so the previous screen becomes visible as the user performs the navigation
 * gesture.
 */
internal fun defaultPredictivePopTransitionSpec():
    AnimatedContentTransitionScope<TabManagerScene>.(@NavigationEvent.SwipeEdge Int) -> ContentTransform = {
    fadeIn(initialAlpha = 1f) togetherWith scaleOut(targetScale = 0.7f)
}
