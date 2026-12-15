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

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

/**
 * A filter which generates a marble texture overlay.
 * Replicates the JH-Labs MarbleFilter.
 *
 * @param xScale the x scale factor (default 4.0f)
 * @param yScale the y scale factor (default 4.0f)
 * @param amount the overlay intensity (default 1.0f)
 * @param turbulence the turbulence amount (default 1.0f)
 */
class MarbleFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float xScale;
            uniform float yScale;
            uniform float amount;
            uniform float turbulence;
            $NoiseFunc
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float x = fragcoord.x * xScale;
                float y = fragcoord.y * yScale;
                // Marble displacement using noise
                float displacement = noise2(vec2(y * turbulence, x)) * turbulence;
                float marble = sin(x * 5.0 + displacement * 5.0);
                marble = marble * 0.5 + 0.5;
                half3 tex = half3(marble, marble * 0.9, marble * 0.8);
                half3 rgb = mix(c.rgb, tex, amount);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun effectModifier(
        xScale: Float = 4f,
        yScale: Float = 4f,
        amount: Float = 1f,
        turbulence: Float = 1f
    ): Modifier {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, xScale, yScale, amount, turbulence)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }

    fun imageFilter(
        size: FloatPair,
        xScale: Float = 4f,
        yScale: Float = 4f,
        amount: Float = 1f,
        turbulence: Float = 1f
    ): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, xScale, yScale, amount, turbulence)
        return ImageFilter.makeRuntimeShader(builder, "content", null)
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        xScale: Float = 4f,
        yScale: Float = 4f,
        amount: Float = 1f,
        turbulence: Float = 1f
    ) {
        shaderBuilder.uniform("xScale", xScale)
        shaderBuilder.uniform("yScale", yScale)
        shaderBuilder.uniform("amount", amount)
        shaderBuilder.uniform("turbulence", turbulence)
    }
}
