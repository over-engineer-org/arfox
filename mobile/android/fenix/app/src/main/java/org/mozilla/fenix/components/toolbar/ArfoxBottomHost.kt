package org.mozilla.fenix.components.toolbar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.theme.ArdiaTokens
import mozilla.components.compose.browser.toolbar.BrowserToolbar
import mozilla.components.compose.browser.toolbar.concept.Action
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.BrowserToolbarEvent
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarInteraction.CombinedEventAndMenu
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarStore
import mozilla.components.lib.state.ext.observeAsComposableState
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R

/**
 * Phone chrome: tilted preview, address pill, plus. Edit mode keeps the existing field until the
 * search card owns it.
 */
@Composable
fun ArfoxBottomHost(
    store: BrowserToolbarStore,
    modifier: Modifier = Modifier,
) {
    val state by store.observeAsComposableState { it }
    if (state.isEditMode()) {
        BrowserToolbar(store = store, showDivider = false)
        return
    }

    val actions = state.displayState.browserActionsStart +
        state.displayState.pageActionsStart +
        state.displayState.pageActionsEnd +
        state.displayState.browserActionsEnd +
        state.displayState.navigationActions
    val tab = actions.filterIsInstance<Action.TabCounterAction>().firstOrNull()
    val menu = actions.filterIsInstance<Action.ActionButtonRes>().firstOrNull {
        it.contentDescription == R.string.content_description_menu
    }
    val origin = state.displayState.pageOrigin
    val label = origin.url?.toString()?.takeIf { it.isNotBlank() }
        ?: origin.title?.takeIf { it.isNotBlank() }
        ?: stringResource(origin.hint)
    val progress = state.displayState.progressBarConfig?.progress ?: 0

    Box(modifier = modifier.fillMaxWidth()) {
        if (progress in 1..99) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth(progress / 100f)
                    .height(2.dp)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HostCircle(
                description = tab?.contentDescription ?: stringResource(R.string.browser_menu_section_new_tab),
                onClick = { tab?.onClick?.let(store::dispatch) },
            ) {
                Box(
                    Modifier
                        .size(22.dp)
                        .rotate(-8f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            }
            Spacer(Modifier.size(8.dp))
            AddressPill(
                label = label,
                onAddress = { origin.onClick?.let(store::dispatch) },
                onMenu = { menu?.onClick?.let { dispatchInteraction(store, it) } },
                modifier = Modifier.widthIn(max = 280.dp),
            )
            Spacer(Modifier.weight(1f))
            HostCircle(
                description = stringResource(R.string.home_screen_shortcut_open_new_tab_2),
                onClick = { openNewSearch(store, tab) },
            ) {
                Icon(
                    painter = painterResource(iconsR.drawable.mozac_ic_plus_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun HostCircle(
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun AddressPill(
    label: String,
    onAddress: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(ArdiaTokens.Corners.panel))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onAddress)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f, fill = false),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.size(8.dp))
        Icon(
            painter = painterResource(iconsR.drawable.mozac_ic_ellipsis_horizontal_24),
            contentDescription = stringResource(R.string.content_description_menu),
            modifier = Modifier
                .size(24.dp)
                .clickable(onClick = onMenu),
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun dispatchInteraction(store: BrowserToolbarStore, interaction: BrowserToolbarInteraction) {
    when (interaction) {
        is BrowserToolbarEvent -> store.dispatch(interaction)
        is CombinedEventAndMenu -> store.dispatch(interaction.event)
        else -> Unit
    }
}

private fun openNewSearch(store: BrowserToolbarStore, tab: Action.TabCounterAction?) {
    val source = (tab?.onClick as? TabCounterClicked)?.source ?: BrowserToolbarEvent.Source.Unknown
    store.dispatch(AddNewTab(source))
}
