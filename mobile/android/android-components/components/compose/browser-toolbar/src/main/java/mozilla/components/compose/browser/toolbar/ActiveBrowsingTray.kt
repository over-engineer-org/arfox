/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.browser.toolbar

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.progressbar.AnimatedProgressBar
import mozilla.components.compose.base.theme.arfoxGlassPalette
import mozilla.components.compose.base.theme.arfoxGlassPlate
import mozilla.components.compose.browser.toolbar.concept.Action
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_PROGRESSBAR
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_URL_BOX
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.NAVIGATION_BAR
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent
import mozilla.components.compose.browser.toolbar.store.DisplayState
import mozilla.components.compose.browser.toolbar.ui.Origin

/**
 * The grouped tray budgets 48dp cells, so its native clickable nodes must occupy those
 * cells rather than only the centered artwork. Other toolbar layouts retain their sizes.
 */
internal val LocalArfoxDockTouchTargets = staticCompositionLocalOf { false }

/** One floating, grouped display surface, including Home; not selected for edit mode, top chrome or custom tabs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActiveBrowsingTray(
    state: DisplayState,
    spec: BrowserBottomDockSpec,
    style: BrowsingTrayStyle,
    expanded: Boolean,
    onInteraction: (BrowserToolbarEvent) -> Unit,
    fallback: @Composable () -> Unit,
) {
    val slots = remember(state.browserActionsStart, state.pageActionsEnd, state.browserActionsEnd, state.navigationActions, spec) {
        resolveBottomDockActions(state.browserActionsStart, state.pageActionsEnd, state.browserActionsEnd, state.navigationActions, spec)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val showSearchGlyph = state.pageActionsStart.isEmpty() && state.pageOrigin.url.isNullOrBlank()
        val plan = slots?.let {
            selectFloatingDockPlan(
                width = maxWidth,
                height = LocalConfiguration.current.screenHeightDp.dp,
                fontScale = LocalDensity.current.fontScale,
                keyboardVisible = WindowInsets.isImeVisible,
                leading = state.pageActionsStart,
                supplemental = it.supplemental,
                expanded = expanded,
                style = style,
                showSearchGlyph = showSearchGlyph,
                emptyOrigin = !isActiveBrowsingPage(state.pageOrigin.url),
            )
        }
        if (slots == null || plan == null) {
            fallback()
        } else {
            BrowsingTrayContent(state, slots, style, plan, expanded, showSearchGlyph, onInteraction)
        }
    }
}

@Composable
private fun BrowsingTrayContent(
    state: DisplayState,
    slots: BottomDockActions,
    style: BrowsingTrayStyle,
    plan: FloatingDockPlan,
    expanded: Boolean,
    showSearchGlyph: Boolean,
    onInteraction: (BrowserToolbarEvent) -> Unit,
) {
    // Paint alpha only. Never sample Gecko or imply that this is live backdrop blur.
    val colors = MaterialTheme.colorScheme
    // Home's wallpaper toolbar surface is deliberately transparent. A floating plate must
    // instead use the opaque theme's container color, without changing the wallpaper itself.
    val base = dockPaintBase(colors.surface, colors.surfaceContainer)
    val allowAlpha = style == BrowsingTrayStyle.Adaptive && !slots.tabCounter.showPrivacyMask &&
        isActiveBrowsingPage(state.pageOrigin.url)
    val palette = remember(base, colors.onSurface, colors.onSurfaceVariant, colors.secondary, allowAlpha) {
        arfoxGlassPalette(base, colors.onSurface, colors.onSurfaceVariant, colors.secondary, allowAlpha)
    }
    val layout = plan.geometry
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier.fillMaxWidth().semantics {
            testTagsAsResourceId = true
            testTag = if (expanded) NAVIGATION_BAR else "ARFOX_BROWSING_DOCK"
        },
    ) {
        CompositionLocalProvider(
            LocalContentColor provides colors.onSurface,
            LocalArfoxDockTouchTargets provides true,
        ) {
            Column {
                if (plan.accessoryRow) {
                    // The native expanded toolbar reserves 48dp; Home may independently
                    // reserve it when its optional tools would crowd the empty search field.
                    Box(
                        Modifier.fillMaxWidth().height(48.dp).padding(horizontal = layout.outside),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (slots.supplemental.isNotEmpty()) {
                            // A naked icon row would lose contrast over bright or patterned pages.
                            Row(
                                Modifier.height(48.dp).arfoxGlassPlate(palette, RoundedCornerShape(24.dp))
                                    .horizontalScroll(rememberScrollState()).padding(horizontal = layout.inside),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ActionContainer(
                                    actions = slots.supplemental,
                                    onInteraction = onInteraction,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                )
                            }
                        }
                    }
                }
                // Fenix handles system navigation insets. Preserve its Gecko reservation (64dp,
                // or 56+48dp expanded) instead of applying a second system inset here.
                Box(
                    Modifier.fillMaxWidth().height(dockPrimaryHeight(expanded)).padding(horizontal = layout.outside),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(if (expanded) 52.dp else 56.dp).testTag("ARFOX_BROWSING_TRAY")
                            .shadow(2.dp, shape, clip = false).arfoxGlassPlate(palette, shape)
                            .padding(horizontal = layout.inside),
                        horizontalArrangement = Arrangement.spacedBy(layout.gap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TrayControl(slots.tabCounter, onInteraction)
                        Row(
                            Modifier.weight(1f).height(48.dp).testTag("ARFOX_BROWSING_HOST")
                                .background(colors.surfaceContainerHigh, RoundedCornerShape(24.dp)),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (state.pageActionsStart.isNotEmpty()) {
                                ActionContainer(state.pageActionsStart, onInteraction)
                            }
                            val origin = state.pageOrigin
                            Origin(
                                hint = origin.hint,
                                modifier = Modifier.weight(1f).height(48.dp).testTag(ADDRESSBAR_URL_BOX)
                                    .padding(start = if (state.pageActionsStart.isEmpty()) 12.dp else 0.dp),
                                url = origin.url,
                                title = origin.title,
                                textGravity = origin.textGravity,
                                contextualMenuOptions = origin.contextualMenuOptions,
                                onClick = origin.onClick,
                                onLongClick = origin.onLongClick,
                                onInteraction = onInteraction,
                                centerContent = true,
                                showSearchGlyph = showSearchGlyph,
                                exposeOriginActions = true,
                            )
                            if (!plan.accessoryRow && slots.supplemental.isNotEmpty()) {
                                ActionContainer(slots.supplemental, onInteraction)
                            }
                            // Keep the native menu glyph, tag, highlight state and dispatch object.
                            ActionContainer(listOf(slots.menu), onInteraction)
                        }
                        TrayControl(slots.newTab, onInteraction)
                    }
                }
            }
        }
        state.progressBarConfig?.let { progress ->
            AnimatedProgressBar(
                progress = progress.progress,
                color = progress.color,
                trackColor = Color.Transparent,
                modifier = Modifier.align(Alignment.TopCenter).semantics { testTag = ADDRESSBAR_PROGRESSBAR },
            )
        }
    }
}

@Composable
private fun TrayControl(action: Action, onInteraction: (BrowserToolbarEvent) -> Unit) {
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        ActionContainer(listOf(action), onInteraction)
    }
}
