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

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * A filter which flips or rotates an image.
 * Replicates the JH-Labs FlipFilter.
 *
 * @param flipType the flip type: 0=HORIZONTAL, 1=VERTICAL, 2=90CW, 3=90CCW, 4=180

 */
class FlipFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int flipType;
            uniform vec2 imageSize;
            half4 main(vec2 fragcoord) {
                vec2 p = fragcoord / imageSize;
                vec2 uv;
                if (flipType == 0) {
                    // Horizontal flip
                    uv = vec2(1.0 - p.x, p.y);
                } else if (flipType == 1) {
                    // Vertical flip
                    uv = vec2(p.x, 1.0 - p.y);
                } else if (flipType == 2) {
                    // 90 degrees clockwise
                    uv = vec2(p.y, 1.0 - p.x);
                } else if (flipType == 3) {
                    // 90 degrees counter-clockwise
                    uv = vec2(1.0 - p.y, p.x);
                } else {
                    // 180 degrees
                    uv = vec2(1.0 - p.x, 1.0 - p.y);
                }
                return content.eval(uv * imageSize);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        flipType: Int = 0
    ): ImageFilter {
        val flipShaderBuilder = RuntimeShaderBuilder(this@FlipFilter.effect)
        configureUniforms(flipShaderBuilder, size, flipType)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = flipShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(flipType: Int = 0): Modifier {
        var contentSize by remember { mutableStateOf<FloatPair?>(null) }

        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize = FloatPair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize ?: return@graphicsLayer
            val flipShaderBuilder = RuntimeShaderBuilder(this@FlipFilter.effect)
            configureUniforms(flipShaderBuilder, size, flipType)

            renderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = flipShaderBuilder,
                shaderName = "content",
                input = null
            ).asComposeRenderEffect()
            clip = true
        }
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        flipType: Int = 0
    ) {
        shaderBuilder.uniform("flipType", flipType)
        shaderBuilder.uniform("imageSize", size.first, size.second)
    }
}
