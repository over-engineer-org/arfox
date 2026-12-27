/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.compose

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.trace
import kotlinx.coroutines.launch
import mozilla.components.browser.state.state.TabSessionState
import mozilla.components.browser.state.state.createTab
import mozilla.components.compose.base.favicon.Favicon
import mozilla.components.compose.base.theme.information
import mozilla.components.compose.base.utils.LocalUnderTest
import mozilla.components.compose.base.utils.inComposePreview
import mozilla.components.concept.base.images.ImageLoadRequest
import mozilla.components.concept.engine.utils.ABOUT_HOME_URL
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R
import org.mozilla.fenix.components.components
import org.mozilla.fenix.tabstray.TabsTrayTraceTag
import org.mozilla.fenix.theme.FirefoxTheme

private val FallbackIconSize = 36.dp

/**
 * Thumbnail belonging to a [TabSessionState]. Asynchronously fetches the bitmap from storage.
 *
 * @param tabThumbnailImageData The image data of the thumbnail to fetch.
 * @param thumbnailSizePx The requested size of the thumbnail in pixels.
 * @param alignment [Alignment] used to draw the image content.
 * @param modifier [Modifier] used to draw the image content.
 * @param contentDescription Optional text used by accessibility services to describe what this image represents.
 */
@Composable
fun ThumbnailImage(
    tabThumbnailImageData: TabThumbnailImageData,
    thumbnailSizePx: Int,
    alignment: Alignment,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val request =
        ImageLoadRequest(
            id = tabThumbnailImageData.tabId,
            size = thumbnailSizePx,
            isPrivate = tabThumbnailImageData.isPrivate,
        )

    ThumbnailImage(
        request = request,
        modifier = modifier,
        alignment = alignment,
        fallbackContent = {
            ThumbnailFallbackContent(
                tabThumbnailImageData = tabThumbnailImageData,
                modifier = modifier,
                contentDescription = contentDescription,
            )
        },
    )
}

/**
 * Thumbnail belonging to a [ImageLoadRequest]. Asynchronously fetches the bitmap from storage.
 *
 * @param request [ImageLoadRequest] used to fetch the thumbnail bitmap.
 * @param modifier [Modifier] used to draw the image content.
 * @param contentScale [ContentScale] used to draw image content.
 * @param alignment [Alignment] used to draw the image content.
 * @param fallbackContent The content to display with a thumbnail is unable to be loaded.
 */
@Composable
fun ThumbnailImage(
    request: ImageLoadRequest,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    fallbackContent: @Composable () -> Unit,
) {
    if (inComposePreview || LocalUnderTest.current) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(id = R.drawable.ic_firefox),
                contentDescription = null,
                modifier = modifier.size(FallbackIconSize),
                contentScale = contentScale,
                alignment = alignment,
            )
        }
    } else {
        trace(TabsTrayTraceTag.TRACE_THUMBNAIL_IMAGE_CREATION) {
            var state by remember(request) { mutableStateOf(ThumbnailImageState(null, false)) }
            val scope = rememberCoroutineScope()
            val storage = components.core.thumbnailStorage

            DisposableEffect(request) {
                val loadJob = if (!state.hasLoaded) {
                    scope.launch {
                        val thumbnailBitmap = storage.loadThumbnailForCaller(request)
                        thumbnailBitmap?.prepareToDraw()
                        state =
                            ThumbnailImageState(
                                bitmap = thumbnailBitmap,
                                hasLoaded = true,
                            )
                    }
                } else {
                    null
                }

                onDispose {
                    // Cancellation owns the worker request as well as this UI state. The storage
                    // helper discards any decoded bitmap abandoned before delivery.
                    loadJob?.cancel()
                    // Recycle the bitmap to liberate the RAM. Without this, a list of [ThumbnailImage]
                    // will bloat the memory. This is a trade-off, however, as the bitmap
                    // will be re-fetched if this Composable is disposed and re-loaded.
                    state.bitmap?.recycle()
                    state =
                        ThumbnailImageState(
                            bitmap = null,
                            hasLoaded = false,
                        )
                }
            }

            if (state.bitmap == null && state.hasLoaded) {
                fallbackContent()
            } else {
                state.bitmap?.let { bitmap ->
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = modifier,
                        contentScale = contentScale,
                        alignment = alignment,
                    )
                }
            }
        }
    }
}

/**
 * The fallback content when a tab thumbnail bitmap is unavailable.
 *
 * Use an existing tab icon when available. Never start a favicon load for a private thumbnail merely because
 * the screenshot and local icon are unavailable; show a bundled offline placeholder instead.
 *
 * @param tabThumbnailImageData The tab URL, privacy mode and optional local icon.
 * @param modifier [Modifier] used to draw the image content.
 * @param contentDescription Optional text used by accessibility services to describe what this content represents.
 */
@Composable
internal fun ThumbnailFallbackContent(
    tabThumbnailImageData: TabThumbnailImageData,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val icon = tabThumbnailImageData.tabIcon
    val tabUrl = tabThumbnailImageData.tabUrl
    Box(
        modifier = modifier.background(color = MaterialTheme.colorScheme.surfaceContainerLowest).fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            LaunchedEffect(icon) {
                icon.prepareToDraw()
            }

            Image(
                bitmap = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(FallbackIconSize).clip(MaterialTheme.shapes.small),
                contentScale = ContentScale.FillWidth,
            )
        } else if (tabUrl == ABOUT_HOME_URL) {
            Image(
                painter = painterResource(id = R.drawable.ic_firefox),
                contentDescription = null,
                modifier = Modifier.size(FallbackIconSize).clip(MaterialTheme.shapes.small),
            )
        } else if (tabThumbnailImageData.isPrivate) {
            Image(
                painter = painterResource(id = iconsR.drawable.mozac_ic_globe_24),
                contentDescription = contentDescription,
                modifier = Modifier.size(FallbackIconSize).clip(MaterialTheme.shapes.small),
            )
        } else {
            Favicon(
                url = tabUrl,
                isPrivate = false,
                size = FallbackIconSize,
            )
        }
    }
}

/** State wrapper for [ThumbnailImage]. */
private data class ThumbnailImageState(
    val bitmap: Bitmap?,
    val hasLoaded: Boolean,
)

/** This preview does not demo anything. This is to ensure that [ThumbnailImage] does not break other previews. */
@Preview
@Composable
private fun ThumbnailImagePreview() {
    FirefoxTheme {
        Column {
            ThumbnailImage(
                request = ImageLoadRequest("1", 1, false),
                modifier = Modifier.size(50.dp),
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                fallbackContent = {},
            )

            ThumbnailImage(
                tabThumbnailImageData =
                    createTab(
                            url = "www.mozilla.com",
                            title = "Mozilla",
                        )
                        .thumbnailImageData(),
                thumbnailSizePx = 100,
                alignment = Alignment.Center,
                modifier = Modifier.size(50.dp).background(color = MaterialTheme.colorScheme.information),
            )

            ThumbnailFallbackContent(
                tabThumbnailImageData = TabThumbnailImageData(
                    tabUrl = ABOUT_HOME_URL,
                    tabId = "preview",
                    tabIcon = null,
                    isPrivate = false,
                ),
                modifier = Modifier.size(50.dp),
            )
        }
    }
}
