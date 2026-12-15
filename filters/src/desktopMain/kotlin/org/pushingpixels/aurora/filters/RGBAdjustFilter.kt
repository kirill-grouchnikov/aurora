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
 * A filter to adjust the R, G, B channels independently.
 * Replicates the JH-Labs RGBAdjustFilter with additive factors.
 * @param rFactor red channel adjustment (default 0, stored as 1+factor)
 * @param gFactor green channel adjustment (default 0, stored as 1+factor)
 * @param bFactor blue channel adjustment (default 0, stored as 1+factor)

 */
object RGBAdjustFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float rFactor;
            uniform float gFactor;
            uniform float bFactor;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half3 rgb = half3(c.r * (1.0 + rFactor), c.g * (1.0 + gFactor), c.b * (1.0 + bFactor));
                rgb = clamp(rgb, 0.0, 1.0);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        rFactor: Float = 0f,
        gFactor: Float = 0f,
        bFactor: Float = 0f
    ): ImageFilter {
        val rgbShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(rgbShaderBuilder, rFactor, gFactor, bFactor)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = rgbShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(rFactor: Float = 0f, gFactor: Float = 0f, bFactor: Float = 0f): Modifier {
        val rgbShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(rgbShaderBuilder, rFactor, gFactor, bFactor)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = rgbShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        rFactor: Float = 0f,
        gFactor: Float = 0f,
        bFactor: Float = 0f
    ) {
        shaderBuilder.uniform("rFactor", rFactor)
        shaderBuilder.uniform("gFactor", gFactor)
        shaderBuilder.uniform("bFactor", bFactor)
    }
}
