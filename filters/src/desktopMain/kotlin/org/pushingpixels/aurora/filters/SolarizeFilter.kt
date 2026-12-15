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
 * A filter which solarizes an image — inverts tones above 50% threshold.
 */
object SolarizeFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half3 rgb;
                for (int i = 0; i < 3; i++) {
                    half v = c.rgb[i];
                    rgb[i] = v > 0.5 ? 2.0 * (v - 0.5) : 2.0 * (0.5 - v);
                }
                return half4(rgb * c.a, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun renderEffect(): RenderEffect {
        val solarizeShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(solarizeShaderBuilder)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = solarizeShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()
    }

    fun imageFilter(size: FloatPair): ImageFilter {
        val solarizeShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(solarizeShaderBuilder)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = solarizeShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(): Modifier {
        val solarizeShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(solarizeShaderBuilder)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = solarizeShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder
    ) {

    }
}
