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
import androidx.compose.ui.graphics.Color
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
 * A filter which makes pixels matching a key color transparent.
 * Replicates the JH-Labs ChromaKeyFilter.
 *
 * @param hTolerance hue tolerance (0-1, default 0)
 * @param sTolerance saturation tolerance (0-1, default 0)
 * @param bTolerance brightness tolerance (0-1, default 0)
 * @param color the key color as 0xRRGGBB (default green 0x00ff00)

 */
class ChromaKeyFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float hTolerance;
            uniform float sTolerance;
            uniform float bTolerance;
            uniform half3 color;
            half4 rgb2hsl(half3 c) {
                float maxC = max(c.r, max(c.g, c.b));
                float minC = min(c.r, min(c.g, c.b));
                float l = (maxC + minC) * 0.5;
                float s = 0.0;
                float h = 0.0;
                if (maxC != minC) {
                    float d = maxC - minC;
                    s = l > 0.5 ? d / (2.0 - maxC - minC) : d / (maxC + minC);
                    if (maxC == c.r) h = (c.g - c.b) / d + (c.g < c.b ? 6.0 : 0.0);
                    else if (maxC == c.g) h = (c.b - c.r) / d + 2.0;
                    else h = (c.r - c.g) / d + 4.0;
                    h /= 6.0;
                }
                return half3(h, s, l);
            }
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half3 hsl = rgb2hsl(c.rgb);
                half3 keyHsl = rgb2hsl(color);
                // Compare HSL components with tolerances
                if (abs(hsl.r - keyHsl.r) < hTolerance &&
                    abs(hsl.g - keyHsl.g) < sTolerance &&
                    abs(hsl.b - keyHsl.b) < bTolerance) {
                    return half4(c.rgb, 0.0);
                }
                return c;
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        hTolerance: Float = 0f,
        sTolerance: Float = 0f,
        bTolerance: Float = 0f,
        color: Color = Color(0xFF00FF00)
    ): ImageFilter {
        val chromaKeyShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(chromaKeyShaderBuilder, hTolerance, sTolerance, bTolerance, color)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = chromaKeyShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(hTolerance: Float = 0f, sTolerance: Float = 0f, bTolerance: Float = 0f, color: Color = Color(0xFF00FF00)): Modifier {
        val chromaKeyShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(chromaKeyShaderBuilder, hTolerance, sTolerance, bTolerance, color)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = chromaKeyShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        hTolerance: Float = 0f,
        sTolerance: Float = 0f,
        bTolerance: Float = 0f,
        color: Color = Color(0xFF00FF00)
    ) {
        shaderBuilder.uniform("hTolerance", hTolerance)
        shaderBuilder.uniform("sTolerance", sTolerance)
        shaderBuilder.uniform("bTolerance", bTolerance)
        shaderBuilder.uniform("color", color.red, color.green, color.blue)
    }
}
