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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeShader
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

/**
 * A filter which generates random noise.
 * Replicates the JH-Labs NoiseFilter.
 *
 * @param amount the noise amount 0-255 (default 25)
 * @param distribution the noise distribution: 0=UNIFORM, 1=GAUSSIAN (default 0)
 * @param monochrome true for grayscale noise (default false)
 * @param density the noise density 0-1 (default 1.0)
 */
class NoiseFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float amount;
            uniform int distribution;
            uniform int monochrome;
            uniform float density;
            $NoiseFunc
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float n = noise2(fragcoord * density) * 2.0 - 1.0;
                // Gaussian distribution approximation
                if (distribution == 1) {
                    float n2 = noise2(fragcoord * density + vec2(17.0, 17.0)) * 2.0 - 1.0;
                    float n3 = noise2(fragcoord * density + vec2(31.0, 37.0)) * 2.0 - 1.0;
                    n = (n + n2 + n3) / 3.0;
                }
                float f = amount / 255.0;
                half3 rgb;
                if (monochrome == 1) {
                    float v = c.r * 0.3 + c.g * 0.59 + c.b * 0.11;
                    v += n * f;
                    v = clamp(v, 0.0, 1.0);
                    rgb = half3(v, v, v);
                } else {
                    rgb = c.rgb + n * f;
                    rgb = clamp(rgb, 0.0, 1.0);
                }
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun effectModifier(
        amount: Int = 25,
        distribution: Int = 0,
        monochrome: Boolean = false,
        density: Float = 1f
    ): Modifier {
        return Modifier.drawWithCache {
            val builder = RuntimeShaderBuilder(effect)
            builder.uniform("amount", amount)
            builder.uniform("distribution", distribution)
            builder.uniform("monochrome", if (monochrome) 1 else 0)
            builder.uniform("density", density)
            val shader = builder.makeShader()
            val shaderBrush = ShaderBrush(shader.asComposeShader())
            onDrawBehind {
                drawRect(brush = shaderBrush)
            }
        }
    }
}
