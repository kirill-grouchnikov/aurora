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
 * A filter which maps colors from one palette to another.
 * @param sourceColors array of source colors to match
 * @param destColors array of destination colors to map to

 */
class MapColorsFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform half3 sourceColor0;
            uniform half3 sourceColor1;
            uniform half3 destColor0;
            uniform half3 destColor1;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float d0 = length(c.rgb - sourceColor0);
                float d1 = length(c.rgb - sourceColor1);
                float t = d0 / (d0 + d1 + 0.0001);
                half3 rgb = mix(destColor1, destColor0, t);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        sourceColors: FloatArray = floatArrayOf(0f, 0f, 0f, 1f, 1f, 1f),
        destColors: FloatArray = floatArrayOf(1f, 1f, 1f, 0f, 0f, 0f)
    ): ImageFilter {
        val mapColorsShaderBuilder = RuntimeShaderBuilder(this.effect)
        mapColorsShaderBuilder.uniform("sourceColor0", sourceColors[0], sourceColors[1], sourceColors[2])
        mapColorsShaderBuilder.uniform("sourceColor1", sourceColors[3], sourceColors[4], sourceColors[5])
        mapColorsShaderBuilder.uniform("destColor0", destColors[0], destColors[1], destColors[2])
        mapColorsShaderBuilder.uniform("destColor1", destColors[3], destColors[4], destColors[5])
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = mapColorsShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(sourceColors: FloatArray = floatArrayOf(0f, 0f, 0f, 1f, 1f, 1f), destColors: FloatArray = floatArrayOf(1f, 1f, 1f, 0f, 0f, 0f)): Modifier {
        val mapColorsShaderBuilder = RuntimeShaderBuilder(this.effect)
        mapColorsShaderBuilder.uniform("sourceColor0", sourceColors[0], sourceColors[1], sourceColors[2])
        mapColorsShaderBuilder.uniform("sourceColor1", sourceColors[3], sourceColors[4], sourceColors[5])
        mapColorsShaderBuilder.uniform("destColor0", destColors[0], destColors[1], destColors[2])
        mapColorsShaderBuilder.uniform("destColor1", destColors[3], destColors[4], destColors[5])

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = mapColorsShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }
}
