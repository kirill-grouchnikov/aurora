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
 * A filter which allows levels adjustment on an image.
 * Replicates the JH-Labs LevelsFilter.
 * @param lowLevel input low level (0-1, default 0)
 * @param highLevel input high level (0-1, default 1)
 * @param lowOutputLevel output low level (0-1, default 0)
 * @param highOutputLevel output high level (0-1, default 1)

 */
object LevelsFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float lowLevel;
            uniform float highLevel;
            uniform float lowOutputLevel;
            uniform float highOutputLevel;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float low = lowLevel * 255.0;
                float high = highLevel * 255.0;
                if (low == high) high++;
                half3 rgb;
                for (int i = 0; i < 3; i++) {
                    float v = c.rgb[i] * 255.0;
                    v = 255.0 * (lowOutputLevel + (highOutputLevel - lowOutputLevel) * (v - low) / (high - low));
                    rgb[i] = clamp(v / 255.0, 0.0, 1.0);
                }
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        lowLevel: Float = 0f,
        highLevel: Float = 1f,
        lowOutputLevel: Float = 0f,
        highOutputLevel: Float = 1f
    ): ImageFilter {
        val levelsShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(levelsShaderBuilder, lowLevel, highLevel, lowOutputLevel, highOutputLevel)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = levelsShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(lowLevel: Float = 0f, highLevel: Float = 1f, lowOutputLevel: Float = 0f, highOutputLevel: Float = 1f): Modifier {
        val levelsShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(levelsShaderBuilder, lowLevel, highLevel, lowOutputLevel, highOutputLevel)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = levelsShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        lowLevel: Float = 0f,
        highLevel: Float = 1f,
        lowOutputLevel: Float = 0f,
        highOutputLevel: Float = 1f
    ) {
        shaderBuilder.uniform("lowLevel", lowLevel)
        shaderBuilder.uniform("highLevel", highLevel)
        shaderBuilder.uniform("lowOutputLevel", lowOutputLevel)
        shaderBuilder.uniform("highOutputLevel", highOutputLevel)
    }
}
