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
 * A filter which creates a dissolve/fade transition effect.
 * Replicates the JH-Labs DissolveFilter (extends PointFilter).
 *
 * @param amount dissolve amount (0-1)

 */
class DissolveFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float amount;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float r = fract(sin(dot(fragcoord, vec2(12.9898, 78.233))) * 43758.5453);
                half alpha = step(r, amount);
                return half4(c.rgb * alpha, c.a * alpha);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        amount: Float = 0.5f
    ): ImageFilter {
        val dissolveShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(dissolveShaderBuilder, amount)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = dissolveShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(amount: Float = 0.5f): Modifier {
        val dissolveShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(dissolveShaderBuilder, amount)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = dissolveShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        amount: Float = 0.5f
    ) {
        shaderBuilder.uniform("amount", amount)
    }
}
