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
 * A filter which performs a tritone conversion — maps shadows, midtones, and highlights
 * to three specified colors.
 * @param shadowColor color for shadows
 * @param midColor color for midtones
 * @param highColor color for highlights

 */
object TritoneFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform half3 shadowColor;
            uniform half3 midColor;
            uniform half3 highColor;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half luma = dot(c.rgb, half3(0.299, 0.587, 0.114));
                half3 color;
                if (luma < 0.5) {
                    float t = luma / 0.5;
                    color = mix(shadowColor, midColor, t);
                } else {
                    float t = (luma - 0.5) / 0.5;
                    color = mix(midColor, highColor, t);
                }
                return half4(color, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        shadowColor: Color = Color.Black,
        midColor: Color = Color.Gray,
        highColor: Color = Color.White
    ): ImageFilter {
        val tritoneShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(tritoneShaderBuilder, shadowColor, midColor, highColor)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = tritoneShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(
        shadowColor: Color = Color.Black,
        midColor: Color = Color.Gray,
        highColor: Color = Color.White
    ): Modifier {
        val tritoneShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(tritoneShaderBuilder, shadowColor, midColor, highColor)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = tritoneShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        shadowColor: Color = Color.Black,
        midColor: Color = Color.Gray,
        highColor: Color = Color.White
    ) {
        shaderBuilder.uniform("shadowColor", shadowColor.red, shadowColor.green, shadowColor.blue)
        shaderBuilder.uniform("midColor", midColor.red, midColor.green, midColor.blue)
        shaderBuilder.uniform("highColor", highColor.red, highColor.green, highColor.blue)
    }
}
