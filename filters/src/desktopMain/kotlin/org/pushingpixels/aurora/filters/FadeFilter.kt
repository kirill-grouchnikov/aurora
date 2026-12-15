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
 * A filter to fade an image toward a specified color.
 * @param fadeAmount fade intensity (0.0 = original, 1.0 = fully faded)
 * @param fadeColor RGB color to fade toward (0-1 range per channel)

 */
class FadeFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float fadeAmount;
            uniform half3 fadeColor;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half3 rgb = mix(c.rgb, fadeColor, fadeAmount);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        fadeAmount: Float = 0.5f,
        fadeColor: FloatArray = floatArrayOf(1f, 1f, 1f)
    ): ImageFilter {
        val fadeShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(fadeShaderBuilder, fadeAmount, fadeColor)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = fadeShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(fadeAmount: Float = 0.5f, fadeColor: FloatArray = floatArrayOf(1f, 1f, 1f)): Modifier {
        val fadeShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(fadeShaderBuilder, fadeAmount, fadeColor)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = fadeShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        fadeAmount: Float = 0.5f,
        fadeColor: FloatArray = floatArrayOf(1f, 1f, 1f)
    ) {
        shaderBuilder.uniform("fadeAmount", fadeAmount)
        shaderBuilder.uniform("fadeColor", fadeColor[0], fadeColor[1], fadeColor[2])
    }
}
