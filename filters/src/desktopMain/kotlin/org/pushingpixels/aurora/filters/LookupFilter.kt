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
import org.pushingpixels.aurora.filters.utility.makeMultiStopHorizontalGradientShader

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * A filter which uses the brightness of each pixel to lookup a color from a colormap.
 * Replicates the JH-Labs LookupFilter.
 *
 * @param colormap image whose first row provides the colormap
 */
object LookupFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader colormap;

            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half3 straightRgb = c.a > 0.0 ? c.rgb / c.a : half3(0.0);
                half luma = dot(straightRgb, half3(0.299, 0.587, 0.114));
                // Lookup color from colormap
                half4 colormapEval = colormap.eval(vec2(luma * 256.0, 0.0));
                return half4(colormapEval.rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(size: FloatPair, colors: List<Color>): ImageFilter {
        val lookupShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(lookupShaderBuilder, colors)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = lookupShaderBuilder,
            shaderNames = arrayOf("content"),
            inputs = arrayOf(null)
        )
    }

    fun effectModifier(colors: List<Color>): Modifier {
        val lookupShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(lookupShaderBuilder, colors)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = lookupShaderBuilder,
            shaderNames = arrayOf("content"),
            inputs = arrayOf(null)
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        colors: List<Color>
    ) {
        shaderBuilder.child("colormap",
            makeMultiStopHorizontalGradientShader(
                stops = colors))
    }
}
