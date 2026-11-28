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
 * A filter which produces a halftoning effect.
 * Replicates the JH-Labs HalftoneFilter.
 *
 * @param softness the softness of the effect (0-1, default 0.1f)
 * @param invert whether to invert the mask (default false)
 * @param monochrome whether to do monochrome halftoning (default false)

 */
class HalftoneFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float softness;
            uniform int invert;
            uniform int monochrome;
            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }
            float noise2(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float a = hash(i);
                float b = hash(i + vec2(1.0, 0.0));
                float c = hash(i + vec2(0.0, 1.0));
                float d = hash(i + vec2(1.0, 1.0));
                return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
            }
            float smoothStep(float edge0, float edge1, float x) {
                float t = clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
                return t * t * (3.0 - 2.0 * t);
            }
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                // Generate a halftone mask pattern using noise
                float maskVal = noise2(fragcoord * 0.1);
                if (invert == 1) maskVal = 1.0 - maskVal;
                float s = softness;
                if (monochrome == 1) {
                    float brightness = dot(c.rgb, half3(0.299, 0.587, 0.114));
                    float f = 1.0 - smoothStep(brightness - s, brightness + s, maskVal);
                    return half4(c.rgb * f, c.a);
                } else {
                    float r = 1.0 - smoothStep(c.r - s, c.r + s, maskVal);
                    float g = 1.0 - smoothStep(c.g - s, c.g + s, maskVal);
                    float b = 1.0 - smoothStep(c.b - s, c.b + s, maskVal);
                    return half4(c.rgb * half3(r, g, b), c.a);
                }
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        softness: Float = 0.1f,
        invert: Boolean = false,
        monochrome: Boolean = false
    ): ImageFilter {
        val halftoneShaderBuilder = RuntimeShaderBuilder(this.effect)
        halftoneShaderBuilder.uniform("softness", softness)
        halftoneShaderBuilder.uniform("invert", if (invert) 1 else 0)
        halftoneShaderBuilder.uniform("monochrome", if (monochrome) 1 else 0)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = halftoneShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(softness: Float = 0.1f, invert: Boolean = false, monochrome: Boolean = false): Modifier {
        val halftoneShaderBuilder = RuntimeShaderBuilder(this.effect)
        halftoneShaderBuilder.uniform("softness", softness)
        halftoneShaderBuilder.uniform("invert", if (invert) 1 else 0)
        halftoneShaderBuilder.uniform("monochrome", if (monochrome) 1 else 0)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = halftoneShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }
}
