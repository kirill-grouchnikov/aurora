/*
 * Copyright 2020-2027 Aurora, Kirill Grouchnikov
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

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * A filter which performs a box blur on an image.
 * Replicates the JH-Labs BoxBlurFilter.
 */
object BoxBlurFilter : Filter {
    const val DefaultHRadius = 3f
    const val DefaultVRadius = 3f
    const val DefaultIterations = 1

    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader blurred;
            half4 main(vec2 fragcoord) {
                return blurred.eval(fragcoord);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        hRadius: Float = DefaultHRadius,
        vRadius: Float = DefaultVRadius,
        iterations: Int = DefaultIterations
    ): ImageFilter {
        var blurImageFilter: ImageFilter? = null
        repeat(iterations.coerceAtLeast(0)) {
            blurImageFilter = ImageFilter.makeBlur(
                sigmaX = hRadius,
                sigmaY = vRadius,
                mode = FilterTileMode.DECAL,
                input = blurImageFilter
            )
        }

        return blurImageFilter ?: ImageFilter.makeBlur(
            sigmaX = hRadius,
            sigmaY = vRadius,
            mode = FilterTileMode.DECAL
        )
    }

    fun effectModifier(
        hRadius: Float = DefaultHRadius,
        vRadius: Float = DefaultVRadius,
        iterations: Int = DefaultIterations
    ): Modifier {
        val renderEffect: RenderEffect = imageFilter(
            FloatPair(0f, 0f), hRadius, vRadius, iterations
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
    ) {}
}
