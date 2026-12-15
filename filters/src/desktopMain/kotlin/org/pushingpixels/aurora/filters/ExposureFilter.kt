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

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * A filter which changes the exposure of an image.
 * Replicates the JH-Labs ExposureFilter transfer function: 1 - exp(-f * exposure).
 * @param exposure the exposure level (default 1.0, range 0..5+)

 */
object ExposureFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float exposure;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half3 rgb;
                for (int i = 0; i < 3; i++) {
                    rgb[i] = 1.0 - exp(-c.rgb[i] * exposure);
                }
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun renderEffect(exposure: Float = 1f): RenderEffect {
        val exposureShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(exposureShaderBuilder, exposure)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = exposureShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()
    }

    fun imageFilter(
        size: FloatPair,
        exposure: Float = 1f
    ): ImageFilter {
        val exposureShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(exposureShaderBuilder, exposure)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = exposureShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(exposure: Float = 1f): Modifier {
        val exposureShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(exposureShaderBuilder, exposure)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = exposureShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        exposure: Float = 1f
    ) {
        shaderBuilder.uniform("exposure", exposure)
    }
}
