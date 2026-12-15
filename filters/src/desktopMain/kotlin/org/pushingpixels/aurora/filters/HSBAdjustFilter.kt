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
 * A filter to adjust the Hue, Saturation, and Brightness of an image.
 * Replicates the JH-Labs HSBAdjustFilter with additive factors.
 * @param hFactor hue shift (default 0, additive)
 * @param sFactor saturation shift (default 0, additive, clamped 0-1)
 * @param bFactor brightness shift (default 0, additive, clamped 0-1)

 */
object HSBAdjustFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float hFactor;
            uniform float sFactor;
            uniform float bFactor;
            
            // RGB to HSB conversion matching Java Color.RGBtoHSB
            half3 rgb2hsb(half3 c) {
                half cmax = max(c.r, max(c.g, c.b));
                half cmin = min(c.r, min(c.g, c.b));
                half brightness = cmax;
                half saturation;
                if (cmax > 0.0) {
                    saturation = (cmax - cmin) / cmax;
                } else {
                    saturation = 0.0;
                }
                half hue;
                if (saturation == 0.0) {
                    hue = 0.0;
                } else {
                    half redc = (cmax - c.r) / (cmax - cmin);
                    half greenc = (cmax - c.g) / (cmax - cmin);
                    half bluec = (cmax - c.b) / (cmax - cmin);
                    if (c.r == cmax) {
                        hue = bluec - greenc;
                    } else if (c.g == cmax) {
                        hue = 2.0 + redc - bluec;
                    } else {
                        hue = 4.0 + greenc - redc;
                    }
                    hue = hue / 6.0;
                    if (hue < 0.0) {
                        hue = hue + 1.0;
                    }
                }
                return half3(hue, saturation, brightness);
            }

            // HSB to RGB conversion matching Java Color.HSBtoRGB
            half3 hsb2rgb(half3 c) {
                half h = c.x, s = c.y, v = c.z;
                if (s == 0.0) {
                    return half3(v, v, v);
                }
                float h6 = fract(h) * 6.0;
                int i = int(h6);
                float f = h6 - float(i);
                float p = v * (1.0 - s);
                float q = v * (1.0 - s * f);
                float t = v * (1.0 - s * (1.0 - f));
                if (i == 0) {
                    return half3(v, t, p);
                } else if (i == 1) {
                    return half3(q, v, p);
                } else if (i == 2) {
                    return half3(p, v, t);
                } else if (i == 3) {
                    return half3(p, q, v);
                } else if (i == 4) {
                    return half3(t, p, v);
                } else {
                    return half3(v, p, q);
                }
            }

            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half3 hsb = rgb2hsb(c.rgb);
                hsb.x = fract(hsb.x + hFactor);
                hsb.y = clamp(hsb.y + sFactor, 0.0, 1.0);
                hsb.z = clamp(hsb.z + bFactor, 0.0, 1.0);
                half3 rgb = hsb2rgb(hsb);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun renderEffect(
        hFactor: Float = 0f,
        sFactor: Float = 0f,
        bFactor: Float = 0f
    ): RenderEffect {
        val hsbShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(hsbShaderBuilder, hFactor, sFactor, bFactor)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = hsbShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()
    }

    fun imageFilter(
        size: FloatPair,
        hFactor: Float = 0f,
        sFactor: Float = 0f,
        bFactor: Float = 0f
    ): ImageFilter {
        val hsbShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(hsbShaderBuilder, hFactor, sFactor, bFactor)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = hsbShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(hFactor: Float = 0f, sFactor: Float = 0f, bFactor: Float = 0f): Modifier {
        val hsbShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(hsbShaderBuilder, hFactor, sFactor, bFactor)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = hsbShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        hFactor: Float = 0f,
        sFactor: Float = 0f,
        bFactor: Float = 0f
    ) {
        shaderBuilder.uniform("hFactor", hFactor)
        shaderBuilder.uniform("sFactor", sFactor)
        shaderBuilder.uniform("bFactor", bFactor)
    }
}
