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
 * A filter which rearranges (swizzles) the RGB channels.
 * @param rChannel source channel for red (0=R, 1=G, 2=B)
 * @param gChannel source channel for green (0=R, 1=G, 2=B)
 * @param bChannel source channel for blue (0=R, 1=G, 2=B)

 */
class SwizzleFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int rChannel;
            uniform int gChannel;
            uniform int bChannel;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half3 src = c.rgb;
                half3 rgb;
                rgb.r = src[rChannel];
                rgb.g = src[gChannel];
                rgb.b = src[bChannel];
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        rChannel: Int = 0,
        gChannel: Int = 1,
        bChannel: Int = 2
    ): ImageFilter {
        val swizzleShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(swizzleShaderBuilder, rChannel, gChannel, bChannel)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = swizzleShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(rChannel: Int = 0, gChannel: Int = 1, bChannel: Int = 2): Modifier {
        val swizzleShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(swizzleShaderBuilder, rChannel, gChannel, bChannel)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = swizzleShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        rChannel: Int = 0,
        gChannel: Int = 1,
        bChannel: Int = 2
    ) {
        shaderBuilder.uniform("rChannel", rChannel)
        shaderBuilder.uniform("gChannel", gChannel)
        shaderBuilder.uniform("bChannel", bChannel)
    }
}
