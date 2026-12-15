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
 * A filter which subtracts Gaussian blur from an image, sharpening it.
 * Replicates the JH-Labs UnsharpFilter.
 */
object UnsharpFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader blurred;
            uniform float amount;
            uniform float threshold;
            half4 main(vec2 fragcoord) {
                half4 original = content.eval(fragcoord);
                half4 blurredContent = blurred.eval(fragcoord);
                float a = 4.0 * amount;
                half3 rgb;
                for (int i = 0; i < 3; i++) {
                    float diff = original.rgb[i] - blurredContent.rgb[i];
                    if (abs(diff) >= threshold / 255.0) {
                        rgb[i] = clamp((a + 1.0) * diff + blurredContent.rgb[i], 0.0, 1.0);
                    } else {
                        rgb[i] = original.rgb[i];
                    }
                }
                return half4(rgb, original.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    /**
     * Returns a Compose Modifier that applies the unsharp mask filter effect.
     *
     * @param radius blur radius for the mask (default 2.0f)
     * @param amount sharpening strength 0-1 (default 0.5f)
     * @param threshold threshold for applying sharpening (default 1.0f)
     */
    fun imageFilter(
        size: FloatPair,
        radius: Float = 2f,
        amount: Float = 0.5f,
        threshold: Float = 1f
    ): ImageFilter {
        val unsharpShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(unsharpShaderBuilder, radius, amount, threshold)

        val blurImageFilter = ImageFilter.makeBlur(
            sigmaX = radius, sigmaY = radius, mode = FilterTileMode.DECAL)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = unsharpShaderBuilder,
            shaderNames = arrayOf("content", "blurred"),
            inputs = arrayOf(null, blurImageFilter)
        )
    }

    @Composable
    fun effectModifier(
        radius: Float = 2f,
        amount: Float = 0.5f,
        threshold: Float = 1f
    ): Modifier {
        val unsharpShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(unsharpShaderBuilder, radius, amount, threshold)

        val blurImageFilter = ImageFilter.makeBlur(
            sigmaX = radius, sigmaY = radius, mode = FilterTileMode.DECAL)

        return Modifier.graphicsLayer {
            renderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = unsharpShaderBuilder,
                shaderNames = arrayOf("content", "blurred"),
                inputs = arrayOf(null, blurImageFilter)
            ).asComposeRenderEffect()
            clip = true
        }
    }



    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        radius: Float = 2f,
        amount: Float = 0.5f,
        threshold: Float = 1f
    ) {
        shaderBuilder.uniform("amount", amount)
        shaderBuilder.uniform("threshold", threshold)
    }
}
