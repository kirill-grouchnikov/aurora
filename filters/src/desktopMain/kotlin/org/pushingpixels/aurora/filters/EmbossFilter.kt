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
 * An emboss filter that simulates 3D embossing with directional lighting.
 * Replicates the JH-Labs EmbossFilter.
 */
object EmbossFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float azimuth;
            uniform float elevation;
            uniform float bumpHeight;
            uniform int emboss;
            half4 main(vec2 fragcoord) {
                float width45 = 3.0 * bumpHeight;
                float pixelScale = 255.9;
                
                // Sample 3x3 grid for bump mapping (brightness in 0-255 range, matching original Java)
                half tl = length(content.eval(fragcoord + vec2(-1.0, -1.0)).rgb) * 255.0;
                half t  = length(content.eval(fragcoord + vec2(0.0, -1.0)).rgb) * 255.0;
                half tr = length(content.eval(fragcoord + vec2(1.0, -1.0)).rgb) * 255.0;
                half l  = length(content.eval(fragcoord + vec2(-1.0, 0.0)).rgb) * 255.0;
                half r  = length(content.eval(fragcoord + vec2(1.0, 0.0)).rgb) * 255.0;
                half bl = length(content.eval(fragcoord + vec2(-1.0, 1.0)).rgb) * 255.0;
                half b  = length(content.eval(fragcoord + vec2(0.0, 1.0)).rgb) * 255.0;
                half br = length(content.eval(fragcoord + vec2(1.0, 1.0)).rgb) * 255.0;
                
                float Nx = float(tl + t + bl - tr - r - br);
                float Ny = float(bl + b + br - tl - t - tr);
                float Nz = 6.0 * 255.0 / width45;
                float Nz2 = Nz * Nz;
                
                float Lx = cos(azimuth) * cos(elevation) * pixelScale;
                float Ly = sin(azimuth) * cos(elevation) * pixelScale;
                float Lz = sin(elevation) * pixelScale;
                float NzLz = Nz * Lz;
                
                float background = Lz;
                float shade;
                if (Nx == 0.0 && Ny == 0.0) {
                    shade = background;
                } else {
                    float NdotL = Nx * Lx + Ny * Ly + NzLz;
                    if (NdotL < 0.0) {
                        shade = 0.0;
                    } else {
                        shade = NdotL / sqrt(Nx*Nx + Ny*Ny + Nz2);
                    }
                }
                shade = clamp(shade / pixelScale, 0.0, 1.0);
                
                half4 c = content.eval(fragcoord);
                if (emboss != 0) {
                    half3 rgb = c.rgb * shade;
                    return half4(rgb, c.a);
                } else {
                    return half4(shade, shade, shade, 1.0);
                }
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        azimuth: Float = (135.0 * Math.PI / 180.0).toFloat(),
        elevation: Float = (30.0 * Math.PI / 180.0).toFloat(),
        bumpHeight: Float = 1f,
        emboss: Boolean = false
    ): ImageFilter {
        val embossShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(embossShaderBuilder, azimuth, elevation, bumpHeight, emboss)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = embossShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(
        azimuth: Float = (135.0 * Math.PI / 180.0).toFloat(),
        elevation: Float = (30.0 * Math.PI / 180.0).toFloat(),
        bumpHeight: Float = 1f,
        emboss: Boolean = false
    ): Modifier {
        val embossShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(embossShaderBuilder, azimuth, elevation, bumpHeight, emboss)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = embossShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        azimuth: Float = (135.0 * Math.PI / 180.0).toFloat(),
        elevation: Float = (30.0 * Math.PI / 180.0).toFloat(),
        bumpHeight: Float = 1f,
        emboss: Boolean = false
    ) {
        shaderBuilder.uniform("azimuth", azimuth)
        shaderBuilder.uniform("elevation", elevation)
        shaderBuilder.uniform("bumpHeight", bumpHeight)
        shaderBuilder.uniform("emboss", if (emboss) 1 else 0)
    }
}
