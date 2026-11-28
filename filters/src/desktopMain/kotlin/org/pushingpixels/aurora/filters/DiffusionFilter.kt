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
 * A filter which uses error diffusion dithering to halftone an image.
 *
 * Approximates the JH-Labs DiffusionFilter (Floyd-Steinberg error diffusion) using a
 * shader-based ordered dither approach, as true error diffusion is inherently sequential
 * and cannot be parallelized in a GPU shader.
 *
 * @param levels number of dither levels (default 6)
 * @param colorDither whether to dither color channels independently (default true)
 * @param serpentine whether to use serpentine scan pattern (default true) — affects dither phase
 */
object DiffusionFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int levels;
            uniform int colorDither;
            uniform int serpentine;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half3 orig = c.rgb;

                // If not color dither, convert to luminance first
                half3 val;
                if (colorDither == 0) {
                    half lum = dot(orig, half3(0.299, 0.587, 0.114));
                    val = half3(lum);
                } else {
                    val = orig;
                }

                // Quantize to levels and apply dither
                // The dither noise is scaled to spread between quantization levels
                float ditherScale = 1.0 / float(levels);
                float phase = (serpentine != 0 && int(mod(fragcoord.y, 2.0)) == 1) ? 0.5 : 0.0;
                float noise = hash(fragcoord + vec2(phase, 0.0)) - 0.5;
                float dither = noise * ditherScale;

                half3 result;
                for (int i = 0; i < 3; i++) {
                    // Quantize: round to nearest level
                    float v = val[i] + dither;
                    float quantized = floor(v * float(levels - 1) + 0.5) / float(levels - 1);
                    quantized = clamp(quantized, 0.0, 1.0);
                    result[i] = quantized;
                }

                return half4(result, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun renderEffect(
        levels: Int = 6,
        colorDither: Boolean = true,
        serpentine: Boolean = true
    ): RenderEffect {
        val diffusionShaderBuilder = RuntimeShaderBuilder(this.effect)
        diffusionShaderBuilder.uniform("levels", levels)
        diffusionShaderBuilder.uniform("colorDither", if (colorDither) 1 else 0)
        diffusionShaderBuilder.uniform("serpentine", if (serpentine) 1 else 0)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = diffusionShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()
    }

    fun imageFilter(
        size: FloatPair,
        levels: Int = 6,
        colorDither: Boolean = true,
        serpentine: Boolean = true
    ): ImageFilter {
        val diffusionShaderBuilder = RuntimeShaderBuilder(this.effect)
        diffusionShaderBuilder.uniform("levels", levels)
        diffusionShaderBuilder.uniform("colorDither", if (colorDither) 1 else 0)
        diffusionShaderBuilder.uniform("serpentine", if (serpentine) 1 else 0)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = diffusionShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(
        levels: Int = 6,
        colorDither: Boolean = true,
        serpentine: Boolean = true
    ): Modifier {
        val diffusionShaderBuilder = RuntimeShaderBuilder(this.effect)
        diffusionShaderBuilder.uniform("levels", levels)
        diffusionShaderBuilder.uniform("colorDither", if (colorDither) 1 else 0)
        diffusionShaderBuilder.uniform("serpentine", if (serpentine) 1 else 0)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = diffusionShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }
}
