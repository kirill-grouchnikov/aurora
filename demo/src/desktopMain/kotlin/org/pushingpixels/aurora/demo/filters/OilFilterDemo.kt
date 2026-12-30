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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import org.pushingpixels.aurora.filters.OilFilter
import org.pushingpixels.aurora.filters.WeaveFilter
import org.jetbrains.skia.Image as SkiaImage

private object OilFilterDemoResourceLoader

fun main() = application {
    val state = rememberWindowState(
        placement = WindowPlacement.Floating,
        position = WindowPosition.Aligned(Alignment.Center),
        size = DpSize(1024.dp, 720.dp)
    )

    Window(
        onCloseRequest = ::exitApplication,
        state = state,
        title = "Oil Filter Demo"
    ) {
        OilFilterDemoContent()
    }
}

@Composable
private fun OilFilterDemoContent() {
    val bitmap = remember {
        val imageStream = requireNotNull(
            OilFilterDemoResourceLoader.javaClass.classLoader.getResourceAsStream(
                "org/pushingpixels/aurora/demo/filters/radiance-shells.jpg"
            )
        )
        imageStream.use { SkiaImage.makeFromEncoded(it.readAllBytes()).toComposeImageBitmap() }
    }
    val painter = remember(bitmap) { BitmapPainter(bitmap) }

    Image(
        painter = painter,
        contentDescription = null,
        modifier = Modifier.fillMaxSize()
            .then(OilFilter.effectModifier(range = 6, levels = 64)),
        contentScale = ContentScale.FillBounds
    )
}