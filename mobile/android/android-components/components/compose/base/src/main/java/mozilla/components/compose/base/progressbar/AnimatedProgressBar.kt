/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.base.progressbar

import android.view.View
import androidx.annotation.IntRange
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import mozilla.components.compose.base.R
import mozilla.components.compose.base.theme.AcornTheme
import mozilla.components.compose.base.theme.PreviewThemeProvider
import mozilla.components.compose.base.theme.Theme
import mozilla.components.support.utils.ColorUtils.lighten

// Implementation based on
// https://medium.com/@kappdev/creating-a-smooth-animated-progress-bar-in-jetpack-compose-canvas-drawing-and-gradient-animation-ddf07f77bb56

private const val DEFAULT_STROKE_WIDTH = 5
private const val DEFAULT_GLOW_RADIUS = 2
private const val DEFAULT_ANIMATION_SPEED = 1000
private const val MAX_PERCENTAGE = 100
private const val LIGHTEN_TRACK_COLOR_FACTOR = 0.2f

/**
 * A composable that displays a progress bar with an animated gradient.
 *
 * @param progress The current progress value (0 to 100). For a `0` progress an accessibility announcement of loading
 *   being started will be made.
 * @param modifier The modifier to be applied to the layout.
 * @param color The list of colors defining the gradient animation. If `null`, a default gradient will be used.
 * @param trackColor The background of the progressbar that spans for the entire width. If `null`, a default color will
 *   be used - a lighter version of the application theme's background color.
 * @param strokeWidth The width of the progress line.
 * @param glowRadius The radius of the glow effect. If null, no glow effect will be applied.
 * @param strokeCap How the progress bar should be terminated.
 * @param gradientAnimationSpeed The speed of the gradient animation. Higher values result in a slower animation.
 * @param progressAnimSpec The animation behavior when values change. By default the change is shown instantly.
 */
@Composable
@Suppress("LongMethod", "CognitiveComplexMethod")
fun AnimatedProgressBar(
    @IntRange(from = 0, to = 100) progress: Int,
    modifier: Modifier = Modifier,
    color: List<Color>? = null,
    trackColor: Color? = null,
    strokeWidth: Dp = DEFAULT_STROKE_WIDTH.dp,
    glowRadius: Dp? = DEFAULT_GLOW_RADIUS.dp,
    strokeCap: StrokeCap = StrokeCap.Butt,
    gradientAnimationSpeed: Duration = DEFAULT_ANIMATION_SPEED.milliseconds,
    progressAnimSpec: AnimationSpec<Int> = tween(durationMillis = 0),
) {
    val layoutDirection = LocalLayoutDirection.current
    val view = LocalView.current
    LaunchedEffect(progress) {
        view.announceProgressForAccessibility(progress)
    }

    val backgroundColor = MaterialTheme.colorScheme.surface
    val trackBrush =
        remember(trackColor, backgroundColor) {
            SolidColor(trackColor ?: backgroundColor.lighten(LIGHTEN_TRACK_COLOR_FACTOR))
        }

    val gradientColors = AcornTheme.gradients.accent.colorStops.map { it.color }
    val colors =
        remember(color, gradientColors, layoutDirection) {
            val colorList = color ?: gradientColors

            if (layoutDirection == LayoutDirection.Rtl) {
                colorList.asReversed()
            } else {
                colorList
            }
        }

    val animatedProgress by
        animateIntAsState(
            targetValue = progress.coerceIn(0, MAX_PERCENTAGE),
            animationSpec = progressAnimSpec,
        )

    val offset by
        animateFloatAsState(
            targetValue = 1f,
            animationSpec =
                tween(
                    durationMillis = gradientAnimationSpeed.inWholeMilliseconds.toInt(),
                    easing = LinearEasing,
                ),
        )

    val gradientOffset = offset
    val brush: ShaderBrush =
        remember(colors, gradientOffset) {
            object : ShaderBrush() {
                override fun createShader(size: Size): Shader {
                    val step = 1f / colors.size
                    val start = step / 2

                    val originalSpots = List(colors.size) { start + (step * it) }
                    val transformedSpots = originalSpots.map { spot ->
                        val shiftedSpot = (spot + gradientOffset)
                        if (shiftedSpot > 1f) shiftedSpot - 1f else shiftedSpot
                    }

                    val pairs = colors.zip(transformedSpots).sortedBy { it.second }

                    val margin = size.width / 2
                    return LinearGradientShader(
                        colors = pairs.map { it.first },
                        colorStops = pairs.map { it.second },
                        from = Offset(-margin, 0f),
                        to = Offset(size.width + margin, 0f),
                    )
                }
            }
        }

    Spacer(
        modifier.fillMaxWidth().semantics {
            progressBarRangeInfo =
                ProgressBarRangeInfo(
                    current = animatedProgress.toFloat(),
                    range = 0f..100f,
                    steps = 100,
                )
        }.drawWithCache {
            val drawSize = size
            val centerY = drawSize.height / 2f
            val strokeWidthPx = strokeWidth.toPx()
            val glowRadiusPx = glowRadius?.toPx()

            // Shader construction sorts color stops and allocates native graphics objects.
            // Reuse the paint while only progress changes, and don't create it for a hidden bar.
            val paint by lazy(LazyThreadSafetyMode.NONE) {
                Paint().apply {
                    isAntiAlias = true
                    style = PaintingStyle.Stroke
                    this.strokeWidth = strokeWidthPx
                    this.strokeCap = strokeCap
                    shader = brush.createShader(drawSize)
                    glowRadiusPx?.let { radius ->
                        nativePaint.setShadowLayer(radius, 0f, 0f, backgroundColor.toArgb())
                    }
                }
            }

            onDrawBehind {
                val currentProgress = animatedProgress
                if (currentProgress > 0 && currentProgress < MAX_PERCENTAGE) {
                    drawLine(
                        brush = trackBrush,
                        start = Offset(0f, centerY),
                        end = Offset(drawSize.width, centerY),
                        cap = strokeCap,
                        strokeWidth = strokeWidthPx,
                    )
                    val progressWidth = drawSize.width * currentProgress / MAX_PERCENTAGE
                    drawIntoCanvas { canvas ->
                        val startOffset: Offset
                        val endOffset: Offset

                        if (layoutDirection == LayoutDirection.Ltr) {
                            startOffset = Offset(0f, centerY)
                            endOffset = Offset(progressWidth, centerY)
                        } else {
                            startOffset = Offset(drawSize.width, centerY)
                            endOffset = Offset(drawSize.width - progressWidth, centerY)
                        }

                        canvas.drawLine(
                            p1 = startOffset,
                            p2 = endOffset,
                            paint = paint,
                        )
                    }
                }
            }
        },
    )
}

private fun View.announceProgressForAccessibility(progress: Int) {
    if (progress == 0) {
        @Suppress("DEPRECATION")
        announceForAccessibility(context.getString(R.string.mozac_compose_base_progress_loading))
    }
}

@Composable
@Suppress("MagicNumber")
private fun AnimatedProgressBarPreviewContent(theme: Theme) {
    AcornTheme(theme) {
        Surface {
            Column(
                modifier = Modifier.fillMaxWidth().padding(AcornTheme.layout.size.static200),
                verticalArrangement = Arrangement.spacedBy(AcornTheme.layout.size.static200),
            ) {
                for (progress in listOf(25, 50, 75, 99)) {
                    AnimatedProgressBar(
                        progress = progress,
                        modifier = Modifier.height(AcornTheme.layout.size.static100),
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun AnimatedProgressBarPreview(@PreviewParameter(PreviewThemeProvider::class) theme: Theme) {
    AnimatedProgressBarPreviewContent(theme)
}

@Preview(locale = "ar")
@Composable
private fun AnimatedProgressBarRTLPreview(@PreviewParameter(PreviewThemeProvider::class) theme: Theme) {
    AnimatedProgressBarPreviewContent(theme)
}

@Preview
@Composable
@Suppress("MagicNumber")
private fun AnimatedProgressBarAnimatedPreview(@PreviewParameter(PreviewThemeProvider::class) theme: Theme) {
    val transition = rememberInfiniteTransition(label = "AnimatedProgressBarPreview")
    val progress by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = MAX_PERCENTAGE.toFloat(),
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 3000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            label = "progress",
        )

    AcornTheme(theme) {
        Surface {
            Column(modifier = Modifier.padding(AcornTheme.layout.size.static200)) {
                AnimatedProgressBar(
                    progress = progress.toInt(),
                    modifier = Modifier.height(AcornTheme.layout.size.static100),
                )
            }
        }
    }
}
