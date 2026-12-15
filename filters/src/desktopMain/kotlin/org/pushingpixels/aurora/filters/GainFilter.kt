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
 * A filter which changes the gain and bias of an image.
 * Replicates the JH-Labs GainFilter.
 * @param gain the gain (0-1, default 0.5)
 * @param bias the bias (0-1, default 0.5)

 */
object GainFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float gain;
            uniform float bias;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half3 rgb;
                for (int i = 0; i < 3; i++) {
                    float v = c.rgb[i];
                    // Gain: if v < 0.5, v = v * (2*gain); else v = 1 - (1-v) * (2*(1-gain))
                    if (v < 0.5) {
                        v = v * (2.0 * gain);
                    } else {
                        v = 1.0 - (1.0 - v) * (2.0 * (1.0 - gain));
                    }
                    // Bias: if v < 0.5, v = v * (2*bias); else v = 0.5 + (v-0.5) * (2*(1-bias))
                    if (v < 0.5) {
                        v = v * (2.0 * bias);
                    } else {
                        v = 0.5 + (v - 0.5) * (2.0 * (1.0 - bias));
                    }
                    rgb[i] = clamp(v, 0.0, 1.0);
                }
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun renderEffect(
        gain: Float = 0.5f,
        bias: Float = 0.5f
    ): RenderEffect {
        val gainShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(gainShaderBuilder, gain, bias)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = gainShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()
    }

    fun imageFilter(
        size: FloatPair,
        gain: Float = 0.5f,
        bias: Float = 0.5f
    ): ImageFilter {
        val gainShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(gainShaderBuilder, gain, bias)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = gainShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(gain: Float = 0.5f, bias: Float = 0.5f): Modifier {
        val gainShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(gainShaderBuilder, gain, bias)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = gainShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        gain: Float = 0.5f,
        bias: Float = 0.5f
    ) {
        shaderBuilder.uniform("gain", gain)
        shaderBuilder.uniform("bias", bias)
    }
}
