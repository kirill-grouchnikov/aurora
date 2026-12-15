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
import androidx.compose.ui.Modifier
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
 * A high-pass filter that emphasizes high-frequency details.
 */
object HighPassFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader blurred;
            half4 main(vec2 fragcoord) {
                half4 center = content.eval(fragcoord);
                half4 blurredContent = blurred.eval(fragcoord);
                // High pass: original - low frequency
                half3 rgb = center.rgb - blurredContent.rgb + 0.5;
                rgb = clamp(rgb, 0.0, 1.0);
                return half4(rgb, center.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    /**
     * Returns a Compose Modifier that applies the high-pass filter effect.
     *
     * @param radius kernel radius for the blur (default 10.0f)
     */
    fun imageFilter(
        size: FloatPair,
        radius: Float = 10f
    ): ImageFilter {
        val highPassShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(highPassShaderBuilder, radius)

        val blurImageFilter = ImageFilter.makeBlur(
            sigmaX = radius, sigmaY = radius, mode = FilterTileMode.DECAL)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = highPassShaderBuilder,
            shaderNames = arrayOf("content", "blurred"),
            inputs = arrayOf(null, blurImageFilter)
        )
    }

    @Composable
    fun effectModifier(
        radius: Float = 10f
    ): Modifier {
        val highPassShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(highPassShaderBuilder, radius)

        val blurImageFilter = ImageFilter.makeBlur(
            sigmaX = radius, sigmaY = radius, mode = FilterTileMode.DECAL)

        return Modifier.graphicsLayer {
            renderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = highPassShaderBuilder,
                shaderNames = arrayOf("content", "blurred"),
                inputs = arrayOf(null, blurImageFilter)
            ).asComposeRenderEffect()
            clip = true
        }
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        radius: Float = 10f
    ) {
        shaderBuilder.uniform("radius", radius)
    }
}
