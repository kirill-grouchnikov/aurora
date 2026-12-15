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
 * A filter which applies a color transfer effect.
 * Replicates the JH-Labs TransferFilter.
 *
 * @param targetColor target color to transfer toward (0-1 per channel)
 * @param amount transfer amount (0-1)

 */
class TransferFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform half3 targetColor;
            uniform float amount;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half luma = dot(c.rgb, half3(0.299, 0.587, 0.114));
                half3 transfer = targetColor * luma;
                half3 rgb = mix(c.rgb, transfer, amount);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        targetColor: FloatArray = floatArrayOf(1f, 0.8f, 0.6f),
        amount: Float = 0.5f
    ): ImageFilter {
        val transferShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(transferShaderBuilder, targetColor, amount)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = transferShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(targetColor: FloatArray = floatArrayOf(1f, 0.8f, 0.6f), amount: Float = 0.5f): Modifier {
        val transferShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(transferShaderBuilder, targetColor, amount)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = transferShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        targetColor: FloatArray = floatArrayOf(1f, 0.8f, 0.6f),
        amount: Float = 0.5f
    ) {
        shaderBuilder.uniform("targetColor", targetColor[0], targetColor[1], targetColor[2])
        shaderBuilder.uniform("amount", amount)
    }
}
