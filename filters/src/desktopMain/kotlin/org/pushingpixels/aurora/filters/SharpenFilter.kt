/*
 * Copyright 2020-2027 Aurora, Kirill Grouchnikov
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
import androidx.compose.ui.Modifier
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * A sharpen filter using a 3x3 convolution kernel.
 * Kernel: {0, -0.2, 0, -0.2, 1.8, -0.2, 0, -0.2, 0}
 */
object SharpenFilter : SizeAwareFilter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 imageSize;

            half4 sampleClamped(vec2 coord) {
                vec2 maxCoord = max(imageSize - vec2(0.5), vec2(0.5));
                return content.eval(clamp(coord, vec2(0.5), maxCoord));
            }

            half4 main(vec2 fragcoord) {
                float4 sum = float4(sampleClamped(fragcoord)) * 1.8;
                sum -= float4(sampleClamped(fragcoord + vec2(-1.0, 0.0))) * 0.2;
                sum -= float4(sampleClamped(fragcoord + vec2(1.0, 0.0))) * 0.2;
                sum -= float4(sampleClamped(fragcoord + vec2(0.0, -1.0))) * 0.2;
                sum -= float4(sampleClamped(fragcoord + vec2(0.0, 1.0))) * 0.2;
                float4 result = floor(clamp(sum, float4(0.0), float4(1.0)) * 255.0 + 0.5) / 255.0;
                result.rgb = min(result.rgb, float3(result.a));
                return half4(result);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(size: FloatPair): ImageFilter {
        val shaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(shaderBuilder, size)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = shaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(): Modifier = sizeAwareEffectModifier { size -> imageFilter(size) }

    fun configureUniforms(shaderBuilder: RuntimeShaderBuilder, size: FloatPair) {
        shaderBuilder.uniform("imageSize", size.first, size.second)
    }
}
