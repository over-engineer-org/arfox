/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.theme.ArdiaTokens
import org.mozilla.fenix.R
import org.mozilla.fenix.home.ui.HomepageTestTag.HOMEPAGE_WORDMARK_LOGO
import org.mozilla.fenix.home.ui.HomepageTestTag.HOMEPAGE_WORDMARK_TEXT
import org.mozilla.fenix.theme.FirefoxTheme

/** Semantic property for accessing a Composable item's current resource property. */
internal val ResourceId = SemanticsPropertyKey<Int>("ResourceId")
internal var SemanticsPropertyReceiver.resourceId by ResourceId

private val MARK_SIZE = 32.dp
private val MARK_SPACING = 10.dp

/**
 * The Arfox monogram followed by the Arfox wordmark.
 *
 * @param wordmarkTextColor Tint applied to the wordmark text, or null to use the theme on-surface color.
 * @param modifier [Modifier] to be applied to the layout.
 */
@Composable
internal fun WordmarkAndLogo(
    wordmarkTextColor: Color?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Logo()
        Wordmark(wordmarkTextColor)
    }
}

@Composable
internal fun Logo() {
    Box(
        modifier =
            Modifier.padding(end = MARK_SPACING)
                .size(MARK_SIZE)
                .clip(RoundedCornerShape(ArdiaTokens.Corners.tile))
                .background(brush = FirefoxTheme.gradients.accent.brush)
                .semantics {
                    testTagsAsResourceId = true
                    testTag = HOMEPAGE_WORDMARK_LOGO
                    resourceId = R.attr.fenixWordmarkLogo
                },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.app_name).take(1),
            color = Color.White,
            style = FirefoxTheme.typography.headline8,
            fontWeight = FontWeight.W700,
        )
    }
}

@Composable
internal fun Wordmark(color: Color?) {
    Text(
        text = stringResource(R.string.app_name),
        modifier =
            Modifier.semantics {
                testTagsAsResourceId = true
                testTag = HOMEPAGE_WORDMARK_TEXT
            },
        color = color ?: MaterialTheme.colorScheme.onSurface,
        style = FirefoxTheme.typography.headline6,
    )
}
