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
 * A filter which fills the image with a solid color.
 * Replicates the JH-Labs FillFilter (extends PointFilter).
 *
 * @param color fill color RGB (0-1 per channel)
 * @param opacity fill opacity (0-1)

 */
class FillFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform half3 color;
            uniform float opacity;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half3 rgb = mix(c.rgb, color, opacity);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        color: FloatArray = floatArrayOf(0f, 0f, 0f),
        opacity: Float = 1f
    ): ImageFilter {
        val fillShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(fillShaderBuilder, color, opacity)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = fillShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(color: FloatArray = floatArrayOf(0f, 0f, 0f), opacity: Float = 1f): Modifier {
        val fillShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(fillShaderBuilder, color, opacity)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = fillShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        color: FloatArray = floatArrayOf(0f, 0f, 0f),
        opacity: Float = 1f
    ) {
        shaderBuilder.uniform("color", color[0], color[1], color[2])
        shaderBuilder.uniform("opacity", opacity)
    }
}
