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
 * A filter which performs a threshold operation on an image.
 * Replicates the JH-Labs ThresholdFilter.
 * Pixels below lowerThreshold become black, above upperThreshold become white,
 * with smooth interpolation in between.
 * @param lowerThreshold lower threshold (0-255)
 * @param upperThreshold upper threshold (0-255)
 * @param white color for pixels above upper threshold
 * @param black color for pixels below lower threshold

 */
object ThresholdFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float lowerThreshold;
            uniform float upperThreshold;
            uniform half3 white;
            uniform half3 black;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half luma = dot(c.rgb, half3(0.299, 0.587, 0.114));
                float t = smoothstep(lowerThreshold, upperThreshold, luma);
                half3 val = mix(black, white, t);
                return half4(val, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        lowerThreshold: Int = 127,
        upperThreshold: Int = 127,
        white: Color = Color.White,
        black: Color = Color.Black
    ): ImageFilter {
        val thresholdShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(thresholdShaderBuilder, lowerThreshold, upperThreshold, white, black)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = thresholdShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(
        lowerThreshold: Int = 127,
        upperThreshold: Int = 127,
        white: Color = Color.White,
        black: Color = Color.Black
    ): Modifier {
        val thresholdShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(thresholdShaderBuilder, lowerThreshold, upperThreshold, white, black)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = thresholdShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        lowerThreshold: Int = 127,
        upperThreshold: Int = 127,
        white: Color = Color.White,
        black: Color = Color.Black
    ) {
        shaderBuilder.uniform("lowerThreshold", lowerThreshold / 255f)
        shaderBuilder.uniform("upperThreshold", upperThreshold / 255f)
        shaderBuilder.uniform("white", white.red, white.green, white.blue)
        shaderBuilder.uniform("black", black.red, black.green, black.blue)
    }
}
