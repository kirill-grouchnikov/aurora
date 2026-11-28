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
 * A filter which applies a bit mask to each ARGB pixel.
 * Replicates the JH-Labs MaskFilter.
 *
 * @param mask ARGB bit mask (default clears the red channel)
 */
object MaskFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float alphaMask;
            uniform float redMask;
            uniform float greenMask;
            uniform float blueMask;

            float byteAnd(float value, float maskByte) {
                float result = 0.0;
                float bitValue = 1.0;
                for (int i = 0; i < 8; i++) {
                    float valueBit = mod(floor(value / bitValue), 2.0);
                    float maskBit = mod(floor(maskByte / bitValue), 2.0);
                    result += valueBit * maskBit * bitValue;
                    bitValue *= 2.0;
                }
                return result;
            }

            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float alpha = float(c.a);
                float3 rgb = alpha > 0.0 ? float3(c.rgb) / alpha : float3(0.0);
                float outAlphaByte = byteAnd(floor(alpha * 255.0 + 0.5), alphaMask);
                float outRedByte = byteAnd(floor(rgb.r * 255.0 + 0.5), redMask);
                float outGreenByte = byteAnd(floor(rgb.g * 255.0 + 0.5), greenMask);
                float outBlueByte = byteAnd(floor(rgb.b * 255.0 + 0.5), blueMask);
                float outAlpha = outAlphaByte / 255.0;
                float3 outRgb = float3(
                    outRedByte,
                    outGreenByte,
                    outBlueByte
                ) / 255.0;
                return half4(half3(outRgb * outAlpha), half(outAlpha));
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        mask: Int = 0xff00ffff.toInt()
    ): ImageFilter {
        val maskShaderBuilder = RuntimeShaderBuilder(this.effect)
        maskShaderBuilder.uniform("alphaMask", (mask ushr 24 and 0xff).toFloat())
        maskShaderBuilder.uniform("redMask", (mask ushr 16 and 0xff).toFloat())
        maskShaderBuilder.uniform("greenMask", (mask ushr 8 and 0xff).toFloat())
        maskShaderBuilder.uniform("blueMask", (mask and 0xff).toFloat())
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = maskShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(mask: Int = 0xff00ffff.toInt()): Modifier {
        val maskShaderBuilder = RuntimeShaderBuilder(this.effect)
        maskShaderBuilder.uniform("alphaMask", (mask ushr 24 and 0xff).toFloat())
        maskShaderBuilder.uniform("redMask", (mask ushr 16 and 0xff).toFloat())
        maskShaderBuilder.uniform("greenMask", (mask ushr 8 and 0xff).toFloat())
        maskShaderBuilder.uniform("blueMask", (mask and 0xff).toFloat())

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = maskShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }
}
