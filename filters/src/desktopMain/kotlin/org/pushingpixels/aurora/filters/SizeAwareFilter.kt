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
package org.pushingpixels.aurora.filters

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import org.jetbrains.skia.ImageFilter
import org.pushingpixels.aurora.filters.composite.FloatPair

/**
 * A filter whose shader configuration depends on the size of its content.
 */
interface SizeAwareFilter : Filter {
    /**
     * Constructs a modifier that updates its render effect when the content size changes.
     */
    @Composable
    fun sizeAwareEffectModifier(imageFilter: (FloatPair) -> ImageFilter): Modifier =
        Modifier.sizeAwareGraphicsLayer { size ->
            renderEffect = imageFilter(size).asComposeRenderEffect()
            clip = true
        }
}

@Composable
internal fun Modifier.sizeAwareGraphicsLayer(
    layerBlock: GraphicsLayerScope.(FloatPair) -> Unit
): Modifier {
    val contentSize = remember { mutableStateOf<FloatPair?>(null) }
    val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
        contentSize.value = FloatPair(newSize.width.toFloat(), newSize.height.toFloat())
    }

    return sizeChangedModifier.then(this).graphicsLayer {
        val size = contentSize.value ?: return@graphicsLayer
        layerBlock(size)
    }
}