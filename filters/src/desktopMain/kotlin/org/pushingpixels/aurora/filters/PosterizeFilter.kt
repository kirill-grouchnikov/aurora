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
 * A filter to posterize an image by reducing the number of color levels.
 * @param numLevels number of discrete levels per channel (default 6)

 */
object PosterizeFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int numLevels;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                if (numLevels > 1) {
                    float levels = float(numLevels);
                    float3 rgb = float3(c.rgb);
                    rgb = floor(rgb * levels) / (levels - 1.0);
                    c.rgb = half3(rgb);
                }
                return half4(c.rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        numLevels: Int = 6
    ): ImageFilter {
        val posterizeShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(posterizeShaderBuilder, numLevels)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = posterizeShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(numLevels: Int = 6): Modifier {
        val posterizeShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(posterizeShaderBuilder, numLevels)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = posterizeShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        numLevels: Int = 6
    ) {
        shaderBuilder.uniform("numLevels", numLevels)
    }
}
