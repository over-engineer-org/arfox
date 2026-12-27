/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package mozilla.components.compose.base.progressbar

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.theme.AcornTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Suppress("MagicNumber")
class ArfoxAnimatedProgressBarCacheTest {
    @get:Rule val compose = createComposeRule()

    private lateinit var host: View

    // The shader sorts color stops by enumerating this list. Counting its reads
    // observes actual shader preparation rather than a mocked draw function.
    private class CountingColors(private val color: Color) : AbstractList<Color>() {
        var reads = 0
            private set
        override val size = 2
        override fun get(index: Int): Color {
            require(index in indices)
            // Ignore equality/hash operations performed by Compose or list state.
            if (Thread.currentThread().stackTrace.any { it.methodName.startsWith("createShader") }) {
                reads++
            }
            return color
        }
    }

    @Test
    fun `hidden progress allocates no gradient and visible progress changes reuse it`() {
        val progress = mutableIntStateOf(0)
        val colors = CountingColors(Color.Blue)
        compose.setContent {
            val view = LocalView.current
            SideEffect { host = view }
            AcornTheme {
                Box(Modifier.background(Color.Black)) {
                    AnimatedProgressBar(
                        progress = progress.intValue,
                        modifier = Modifier.width(120.dp).height(12.dp).testTag("progress"),
                        color = colors,
                        trackColor = Color.Transparent,
                        glowRadius = null,
                    )
                }
            }
        }

        assertEquals(Color.Black.toArgb(), pixel(0.1f))
        assertEquals(0, colors.reads)

        setProgress(progress, 20)
        assertEquals(Color.Blue.toArgb(), pixel(0.1f))
        val preparedReads = colors.reads
        assertTrue(preparedReads > 0)

        for (next in listOf(40, 80, 100, 0, 55)) {
            setProgress(progress, next)
            val expected = if (next in 1..99) Color.Blue else Color.Black
            assertEquals(expected.toArgb(), pixel(0.1f))
            assertEquals(preparedReads, colors.reads)
        }
    }

    @Test
    fun `changed palette direction and dimensions prepare the current gradient`() {
        val old = CountingColors(Color.Red)
        val replacement = CountingColors(Color.Blue)
        val colors = mutableStateOf<List<Color>>(old)
        val direction = mutableStateOf(LayoutDirection.Ltr)
        val width = mutableIntStateOf(120)

        compose.setContent {
            val view = LocalView.current
            SideEffect { host = view }
            AcornTheme {
                CompositionLocalProvider(LocalLayoutDirection provides direction.value) {
                    Box(Modifier.background(Color.Black)) {
                        AnimatedProgressBar(
                            progress = 25,
                            modifier = Modifier.width(width.intValue.dp).height(12.dp).testTag("progress"),
                            color = colors.value,
                            trackColor = Color.Transparent,
                            glowRadius = null,
                        )
                    }
                }
            }
        }

        assertEquals(Color.Red.toArgb(), pixel(0.1f))
        compose.runOnIdle { colors.value = replacement }
        assertEquals(Color.Blue.toArgb(), pixel(0.1f))
        compose.runOnIdle { direction.value = LayoutDirection.Rtl }
        assertEquals(Color.Black.toArgb(), pixel(0.1f))
        assertEquals(Color.Blue.toArgb(), pixel(0.9f))
        val readsBeforeResize = replacement.reads
        compose.runOnIdle { width.intValue = 180 }
        assertEquals(Color.Blue.toArgb(), pixel(0.9f))
        assertTrue(replacement.reads > readsBeforeResize)
    }

    @Test
    fun `default track follows a theme surface change`() {
        val background = mutableStateOf(Color.Black)
        compose.setContent {
            val view = LocalView.current
            SideEffect { host = view }
            AcornTheme {
                MaterialTheme(colorScheme = lightColorScheme(surface = background.value)) {
                    AnimatedProgressBar(
                        progress = 25,
                        modifier = Modifier.width(120.dp).height(12.dp).testTag("progress"),
                        color = listOf(Color.Blue, Color.Blue),
                        glowRadius = null,
                    )
                }
            }
        }

        val original = pixel(0.8f)
        compose.runOnIdle { background.value = Color.Red }
        assertNotEquals(original, pixel(0.8f))
        assertEquals(Color.Blue.toArgb(), pixel(0.1f))
    }

    private fun setProgress(progress: MutableIntState, next: Int) {
        compose.runOnIdle { progress.intValue = next }
        compose.onNodeWithTag("progress")
            .assertRangeInfoEquals(ProgressBarRangeInfo(next.toFloat(), 0f..100f, 100))
    }

    private fun pixel(xFraction: Float): Int {
        val bounds = compose.onNodeWithTag("progress").fetchSemanticsNode().boundsInRoot
        return compose.runOnIdle {
            // Draw the real Compose view into a synthetic test bitmap. Avoid
            // PixelCopy/captureToImage and real device/window screenshots.
            val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            try {
                host.draw(Canvas(bitmap))
                bitmap.getPixel(
                    (bounds.left + bounds.width * xFraction).toInt(),
                    bounds.center.y.toInt(),
                )
            } finally {
                bitmap.recycle()
            }
        }
    }
}
