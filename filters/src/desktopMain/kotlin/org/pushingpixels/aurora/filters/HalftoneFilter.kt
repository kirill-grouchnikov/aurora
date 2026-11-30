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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.pushingpixels.aurora.filters.composite.FloatPair

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * A filter which produces a halftoning effect.
 * Replicates the JH-Labs HalftoneFilter.
 */
object HalftoneFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader mask;
            uniform vec2 contentSize;
            uniform vec2 maskSize;
            uniform float softness;
            uniform int invert;
            uniform int monochrome;
            float smoothStep(float edge0, float edge1, float x) {
                float t = clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
                return t * t * (3.0 - 2.0 * t);
            }
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                vec2 maskCoord = fragcoord;
                if (maskSize.x < contentSize.x) maskCoord.x = mod(maskCoord.x, maskSize.x);
                if (maskSize.y < contentSize.y) maskCoord.y = mod(maskCoord.y, maskSize.y);
                half3 maskChannels = mask.eval(maskCoord).rgb;
                if (invert == 1) maskChannels = half3(1.0) - maskChannels;
                float s = softness;
                if (monochrome == 1) {
                    float maskVal = dot(maskChannels, half3(0.299, 0.587, 0.114));
                    float brightness = dot(c.rgb, half3(0.299, 0.587, 0.114));
                    float f = 1.0 - smoothStep(brightness - s, brightness + s, maskVal);
                    return half4(f, f, f, c.a);
                } else {
                    float r = 1.0 - smoothStep(c.r - s, c.r + s, maskChannels.r);
                    float g = 1.0 - smoothStep(c.g - s, c.g + s, maskChannels.g);
                    float b = 1.0 - smoothStep(c.b - s, c.b + s, maskChannels.b);
                    return half4(r, g, b, c.a);
                }
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        softness: Float = 0.1f,
        invert: Boolean = false,
        monochrome: Boolean = false,
        mask: ImageBitmap
    ): ImageFilter {
        val halftoneShaderBuilder = RuntimeShaderBuilder(effect)
        configureUniforms(halftoneShaderBuilder, size, softness, invert, monochrome, mask)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = halftoneShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        softness: Float = 0.1f,
        invert: Boolean = false,
        monochrome: Boolean = false,
        mask: ImageBitmap
    ): Modifier {
        val contentSize = remember { mutableStateOf<FloatPair?>(null) }
        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize.value = FloatPair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize.value ?: return@graphicsLayer
            val halftoneShaderBuilder = RuntimeShaderBuilder(effect)
            configureUniforms(halftoneShaderBuilder, size, softness, invert, monochrome, mask)
            renderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = halftoneShaderBuilder,
                shaderName = "content",
                input = null
            ).asComposeRenderEffect()
            clip = true
        }
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        softness: Float = 0.1f,
        invert: Boolean = false,
        monochrome: Boolean = false,
        mask: ImageBitmap
    ) {
        shaderBuilder.uniform("contentSize", size.first, size.second)
        shaderBuilder.uniform("maskSize", mask.width.toFloat(), mask.height.toFloat())
        shaderBuilder.uniform("softness", softness)
        shaderBuilder.uniform("invert", if (invert) 1 else 0)
        shaderBuilder.uniform("monochrome", if (monochrome) 1 else 0)
        shaderBuilder.child("mask", mask.toSkiaShader())
    }

    private fun ImageBitmap.toSkiaShader(): Shader {
        return Image.makeFromBitmap(asSkiaBitmap()).makeShader(
            tmx = FilterTileMode.CLAMP,
            tmy = FilterTileMode.CLAMP,
            sampling = SamplingMode.DEFAULT
        )
    }
}
