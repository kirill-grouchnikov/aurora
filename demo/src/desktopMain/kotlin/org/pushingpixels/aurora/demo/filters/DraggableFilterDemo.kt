/*
 * Copyright 2020-2026 Aurora, Kirill Grouchnikov
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.pushingpixels.aurora.demo.filters

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.jetbrains.skia.Image
import org.pushingpixels.aurora.filters.ColorHalftoneFilter

private object ColorHalftoneComparisonResourceLoader

fun main() = application {
    val state = rememberWindowState(
        placement = WindowPlacement.Floating,
        position = WindowPosition.Aligned(Alignment.Center),
        size = DpSize(800.dp, 600.dp)
    )

    Window(
        onCloseRequest = ::exitApplication,
        state = state,
        title = "Color Halftone Comparison"
    ) {
        ColorHalftoneComparison()
    }
}

@Composable
private fun ColorHalftoneComparison() {
    val bitmap = remember {
        val imageStream = requireNotNull(
            ColorHalftoneComparisonResourceLoader.javaClass.classLoader.getResourceAsStream(
                "org/pushingpixels/aurora/demo/filters/radiance-shells.jpg"
            )
        )
        imageStream.use { Image.makeFromEncoded(it.readAllBytes()).toComposeImageBitmap() }
    }
    val painter = remember(bitmap) { BitmapPainter(bitmap) }
    val halftoneModifier = remember { ColorHalftoneFilter.effectModifier(dotRadius = 3.0f) }
    var dividerFraction by remember { mutableFloatStateOf(0.5f) }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val imageAspectRatio = 1024.0f / 704.0f
        val availableAspectRatio = maxWidth.value / maxHeight.value
        val imageWidth = if (availableAspectRatio > imageAspectRatio) {
            maxHeight * imageAspectRatio
        } else {
            maxWidth
        }
        val imageHeight = if (availableAspectRatio > imageAspectRatio) {
            maxHeight
        } else {
            maxWidth / imageAspectRatio
        }
        val dividerX = imageWidth * dividerFraction
        val imageWidthPx = with(LocalDensity.current) { imageWidth.toPx() }

        Box(
            modifier = Modifier.size(imageWidth, imageHeight),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        clipRect(left = size.width * dividerFraction) {
                            this@drawWithContent.drawContent()
                        }
                    }
            ) {
                Image(
                    painter = painter,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().then(halftoneModifier),
                    contentScale = ContentScale.FillBounds
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = dividerX - 2.dp)
                    .width(4.dp)
                    .fillMaxHeight()
                    .pointerInput(imageWidthPx) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            dividerFraction = (dividerFraction + dragAmount.x / imageWidthPx)
                                .coerceIn(0.0f, 1.0f)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(Color.Black.copy(alpha = 0.7f), RectangleShape)
                )
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(Color.White, RectangleShape)
                )
            }
        }
    }
}