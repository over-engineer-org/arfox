/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.browser.toolbar

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.progressbar.AnimatedProgressBar
import mozilla.components.compose.browser.toolbar.concept.Action
import mozilla.components.compose.browser.toolbar.concept.Action.ActionButtonRes
import mozilla.components.compose.browser.toolbar.concept.Action.TabCounterAction
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_HORIZONTAL_DIVIDER
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_PROGRESSBAR
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.ADDRESSBAR_URL_BOX
import mozilla.components.compose.browser.toolbar.concept.BrowserToolbarTestTags.NAVIGATION_BAR
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent
import mozilla.components.compose.browser.toolbar.store.DisplayState
import mozilla.components.compose.browser.toolbar.ui.Origin
import mozilla.components.ui.icons.R as iconsR

/**
 * Opt-in bottom dock configuration supplied by the browser that owns the actual action events.
 * A fallback new-tab action must respect the native tab counter's browsing mode and source.
 */
data class BrowserBottomDockSpec(
    @param:StringRes val menuDescription: Int,
    val newTabDescriptions: Set<Int>,
    val createNewTabAction: (TabCounterAction) -> ActionButtonRes?,
)

internal data class BottomDockActions(
    val tabCounter: TabCounterAction,
    val menu: ActionButtonRes,
    val newTab: ActionButtonRes,
    val supplemental: List<Action>,
)

/** Select by stable action identity and retain every other store-provided action in order. */
internal fun resolveBottomDockActions(
    browserStart: List<Action>,
    pageEnd: List<Action>,
    browserEnd: List<Action>,
    navigation: List<Action>,
    spec: BrowserBottomDockSpec,
): BottomDockActions? {
    val actions = browserStart + pageEnd + browserEnd + navigation
    val tabs = actions.indexOfFirst { it is TabCounterAction }
    val menu = actions.indexOfFirst { it is ActionButtonRes && it.contentDescription == spec.menuDescription }
    val plus = actions.indexOfFirst { it is ActionButtonRes && it.contentDescription in spec.newTabDescriptions }
    if (tabs < 0 || menu < 0) return null
    val tabCounter = actions[tabs] as TabCounterAction
    val newTab = if (plus >= 0) actions[plus] as ActionButtonRes else spec.createNewTabAction(tabCounter) ?: return null
    return BottomDockActions(
        tabCounter = tabCounter,
        menu = actions[menu] as ActionButtonRes,
        newTab = newTab,
        supplemental = actions.filterIndexed { index, _ -> index != tabs && index != menu && index != plus },
    )
}

/** Keep native layout in tiny windows, enlarged text, or pages with multiple leading security controls. */
internal fun supportsBottomDock(width: Dp, height: Dp, fontScale: Float, leadingPageActions: Int): Boolean =
    width >= 320.dp && width < 600.dp && height >= 480.dp && fontScale < 1.5f && leadingPageActions <= 1

@Composable
internal fun DockAwareDisplayToolbar(
    displayState: DisplayState,
    spec: BrowserBottomDockSpec,
    onInteraction: (BrowserToolbarEvent) -> Unit,
    backgroundColor: Color,
    outlineColor: Color,
    showDivider: Boolean,
    fallback: @Composable () -> Unit,
    navigationFallback: (@Composable () -> Unit)?,
) {
    val slots = remember(
        displayState.browserActionsStart,
        displayState.pageActionsEnd,
        displayState.browserActionsEnd,
        displayState.navigationActions,
        spec,
    ) {
        resolveBottomDockActions(
            displayState.browserActionsStart,
            displayState.pageActionsEnd,
            displayState.browserActionsEnd,
            displayState.navigationActions,
            spec,
        )
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val useDock = supportsBottomDock(
            width = maxWidth,
            height = LocalConfiguration.current.screenHeightDp.dp,
            fontScale = LocalDensity.current.fontScale,
            leadingPageActions = displayState.pageActionsStart.size,
        )
        if (useDock && slots != null) {
            BottomDock(displayState, slots, onInteraction, backgroundColor, outlineColor, showDivider, compact = maxWidth < 360.dp)
        } else {
            Column {
                fallback()
                navigationFallback?.invoke()
            }
        }
    }
}

@Composable
private fun DockWell(action: Action, tag: String, onInteraction: (BrowserToolbarEvent) -> Unit) {
    Surface(
        modifier = Modifier.size(48.dp).testTag(tag),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(contentAlignment = Alignment.Center) {
            ActionContainer(listOf(action), onInteraction)
        }
    }
}

@Composable
private fun BottomDock(
    state: DisplayState,
    slots: BottomDockActions,
    onInteraction: (BrowserToolbarEvent) -> Unit,
    backgroundColor: Color,
    outlineColor: Color,
    showDivider: Boolean,
    compact: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = backgroundColor) {
        Box(
            Modifier.fillMaxWidth().semantics {
                testTagsAsResourceId = true
                if (state.navigationActions.isNotEmpty()) testTag = NAVIGATION_BAR
            }
        ) {
            Column {
                if (slots.supplemental.isNotEmpty()) {
                    // Expanded navigation, user shortcuts, reader/video actions remain available.
                    // No new state/store or imitation of the native page actions.
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ActionContainer(
                            actions = slots.supplemental,
                            onInteraction = onInteraction,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
                ) {
                    DockWell(slots.tabCounter, "ARFOX_DOCK_TABS_WELL", onInteraction)
                    Surface(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        color = colors.surfaceContainerHigh,
                        contentColor = colors.onSurface,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, colors.outlineVariant),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (state.pageActionsStart.isNotEmpty()) {
                                ActionContainer(state.pageActionsStart, onInteraction)
                            }
                            val origin = state.pageOrigin
                            Origin(
                                hint = origin.hint,
                                modifier = Modifier.heightIn(min = 48.dp).weight(1f).testTag(ADDRESSBAR_URL_BOX)
                                    .padding(start = if (state.pageActionsStart.isEmpty()) 12.dp else 0.dp),
                                url = origin.url,
                                title = origin.title,
                                textGravity = origin.textGravity,
                                contextualMenuOptions = origin.contextualMenuOptions,
                                onClick = origin.onClick,
                                onLongClick = origin.onLongClick,
                                onInteraction = onInteraction,
                            )
                            // Change only the glyph; preserve highlight, click/long-click, and tag.
                            ActionContainer(
                                listOf(slots.menu.copy(drawableResId = iconsR.drawable.mozac_ic_ellipsis_horizontal_24)),
                                onInteraction,
                            )
                        }
                    }
                    DockWell(slots.newTab, "ARFOX_DOCK_PLUS_WELL", onInteraction)
                }
            }

            if (showDivider) {
                HorizontalDivider(
                    modifier = Modifier.align(Alignment.TopCenter).testTag(ADDRESSBAR_HORIZONTAL_DIVIDER),
                    color = outlineColor,
                )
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
}
