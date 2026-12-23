/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.home.sports.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.theme.ArdiaTokens
import mozilla.components.compose.base.theme.ardiaPanelBorderColor
import mozilla.components.compose.base.theme.ardiaPanelColor
import org.mozilla.fenix.theme.FirefoxTheme

private val sportsCardCornerShape: Shape
    @Composable get() = RoundedCornerShape(ArdiaTokens.Corners.card)

/**
 * A sports card for the sports widget that includes a header and a content slot.
 *
 * @param header The header of the card.
 * @param modifier [Modifier] to be applied to the layout of the card.
 * @param shape [Shape] to be applied to this card.
 * @param colors [CardColors] to be applied to this card.
 * @param contentPadding [PaddingValues] to be applied around [content].
 * @param content The content of the card.
 */
@Composable
fun SportsCard(
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = sportsCardCornerShape,
    colors: CardColors = CardDefaults.cardColors(containerColor = ardiaPanelColor()),
    contentPadding: PaddingValues =
        PaddingValues(
            start = FirefoxTheme.layout.space.static200,
            end = FirefoxTheme.layout.space.static200,
            top = FirefoxTheme.layout.space.static150,
            bottom = FirefoxTheme.layout.space.static200,
        ),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        shape = shape,
        colors = colors,
        border = BorderStroke(1.dp, ardiaPanelBorderColor()),
    ) {
        header()

        Column(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}
