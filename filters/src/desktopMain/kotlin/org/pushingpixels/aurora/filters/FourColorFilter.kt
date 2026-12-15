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
 * A filter which maps an image to four colors based on brightness ranges.
 * @param shadowColor color for darkest pixels
 * @param midShadowColor color for mid-dark pixels
 * @param midHighlightColor color for mid-bright pixels
 * @param highlightColor color for brightest pixels

 */
class FourColorFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform half3 shadowColor;
            uniform half3 midShadowColor;
            uniform half3 midHighlightColor;
            uniform half3 highlightColor;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half luma = dot(c.rgb, half3(0.299, 0.587, 0.114));
                half3 color;
                if (luma < 0.333) {
                    color = mix(shadowColor, midShadowColor, luma / 0.333);
                } else if (luma < 0.666) {
                    color = mix(midShadowColor, midHighlightColor, (luma - 0.333) / 0.333);
                } else {
                    color = mix(midHighlightColor, highlightColor, (luma - 0.666) / 0.334);
                }
                return half4(color, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        shadowColor: FloatArray = floatArrayOf(0f, 0f, 0f),
        midShadowColor: FloatArray = floatArrayOf(0.33f, 0.33f, 0.33f),
        midHighlightColor: FloatArray = floatArrayOf(0.66f, 0.66f, 0.66f),
        highlightColor: FloatArray = floatArrayOf(1f, 1f, 1f)
    ): ImageFilter {
        val fourColorShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(fourColorShaderBuilder, shadowColor, midShadowColor, midHighlightColor, highlightColor)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = fourColorShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(shadowColor: FloatArray = floatArrayOf(0f, 0f, 0f), midShadowColor: FloatArray = floatArrayOf(0.33f, 0.33f, 0.33f), midHighlightColor: FloatArray = floatArrayOf(0.66f, 0.66f, 0.66f), highlightColor: FloatArray = floatArrayOf(1f, 1f, 1f)): Modifier {
        val fourColorShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(fourColorShaderBuilder, shadowColor, midShadowColor, midHighlightColor, highlightColor)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = fourColorShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        shadowColor: FloatArray = floatArrayOf(0f, 0f, 0f),
        midShadowColor: FloatArray = floatArrayOf(0.33f, 0.33f, 0.33f),
        midHighlightColor: FloatArray = floatArrayOf(0.66f, 0.66f, 0.66f),
        highlightColor: FloatArray = floatArrayOf(1f, 1f, 1f)
    ) {
        shaderBuilder.uniform("shadowColor", shadowColor[0], shadowColor[1], shadowColor[2])
        shaderBuilder.uniform("midShadowColor", midShadowColor[0], midShadowColor[1], midShadowColor[2])
        shaderBuilder.uniform("midHighlightColor", midHighlightColor[0], midHighlightColor[1], midHighlightColor[2])
        shaderBuilder.uniform("highlightColor", highlightColor[0], highlightColor[1], highlightColor[2])
    }
}
