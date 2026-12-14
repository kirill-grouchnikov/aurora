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
 * Distribution used to generate noise in [NoiseFilter].
 */
enum class NoiseDistribution {
    Gaussian,
    Uniform
}

/**
 * A filter which generates random noise.
 * Replicates the JH-Labs NoiseFilter.
 *
 * @param amount the noise amount 0-255 (default 25)
 * @param distribution the noise distribution (default [NoiseDistribution.Uniform])
 * @param monochrome true to apply the same noise offset to all color channels (default false)
 * @param density the probability of applying noise to each pixel, from 0 to 1 (default 1.0)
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

            float randomValue(vec2 pixel, float seed) {
                return hash(pixel + vec2(seed, seed * 1.61803398875));
            }

            float gaussianNoise(vec2 pixel, float seed) {
                float u1 = max(randomValue(pixel, seed), 0.000001);
                float u2 = randomValue(pixel, seed + 37.719);
                return sqrt(-2.0 * log(u1)) * cos(6.28318530718 * u2);
            }

            float noiseValue(vec2 pixel, float seed) {
                if (distribution == 0) {
                    return gaussianNoise(pixel, seed);
                }
                return randomValue(pixel, seed) * 2.0 - 1.0;
            }

            float addNoise(float channel, float offset) {
                float pixelValue = floor(channel * 255.0 + 0.5);
                float integerOffset = sign(offset) * floor(abs(offset));
                return clamp(pixelValue + integerOffset, 0.0, 255.0) / 255.0;
            }

            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                vec2 pixel = floor(fragcoord);
                if (randomValue(pixel, 11.0) > density) {
                    return c;
                }

                float alpha = float(c.a);
                float3 sourceRgb = alpha > 0.0 ? float3(c.rgb) / alpha : float3(0.0);
                half3 rgb;
                if (monochrome == 1) {
                    float offset = noiseValue(pixel, 23.0) * float(amount);
                    rgb = half3(
                        addNoise(sourceRgb.r, offset),
                        addNoise(sourceRgb.g, offset),
                        addNoise(sourceRgb.b, offset)
                    );
                } else {
                    rgb = half3(
                        addNoise(sourceRgb.r, noiseValue(pixel, 31.0) * float(amount)),
                        addNoise(sourceRgb.g, noiseValue(pixel, 47.0) * float(amount)),
                        addNoise(sourceRgb.b, noiseValue(pixel, 59.0) * float(amount))
                    );
                }
                return half4(rgb * c.a, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    /**
     * Constructs an [ImageFilter] for the noise effect with the given parameters.
     *
     * @param size the content size (width, height) — accepted for API compatibility but not used
     *             by this filter
     */
    fun imageFilter(
        size: FloatPair,
        amount: Int = 25,
        distribution: NoiseDistribution = NoiseDistribution.Uniform,
        monochrome: Boolean = false,
        density: Float = 1f
    ): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, amount, distribution, monochrome, density)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        )
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        amount: Int = 25,
        distribution: NoiseDistribution = NoiseDistribution.Uniform,
        monochrome: Boolean = false,
        density: Float = 1f
    ) {
        shaderBuilder.uniform("amount", amount.toFloat())
        shaderBuilder.uniform(
            "distribution",
            when (distribution) {
                NoiseDistribution.Gaussian -> 0
                NoiseDistribution.Uniform -> 1
            }
        )
        shaderBuilder.uniform("monochrome", if (monochrome) 1 else 0)
        shaderBuilder.uniform("density", density)
    }

    fun effectModifier(
        amount: Int = 25,
        distribution: NoiseDistribution = NoiseDistribution.Uniform,
        monochrome: Boolean = false,
        density: Float = 1f
    ): Modifier {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, amount, distribution, monochrome, density)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }
}
