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

/** A noise reduction filter that replicates the JH-Labs 3x3 operation. */
object ReduceNoiseFilter : SizeAwareFilter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 imageSize;

            float3 unpremultiplyToBytes(half4 color) {
                if (color.a <= 0.0) return float3(0.0);
                return floor(clamp(float3(color.rgb) / float(color.a) * 255.0 + 0.5,
                    float3(0.0), float3(255.0)));
            }

            half4 main(vec2 fragcoord) {
                half4 center = content.eval(fragcoord);
                float3 centerRgb = unpremultiplyToBytes(center);
                float3 minNeighbor = float3(255.0);
                float3 maxNeighbor = float3(0.0);
                vec2 pixel = floor(fragcoord);
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx != 0 || dy != 0) {
                            vec2 samplePixel = pixel + vec2(float(dx), float(dy));
                            float3 neighborRgb = centerRgb;
                            if (samplePixel.x >= 0.0 && samplePixel.y >= 0.0 &&
                                samplePixel.x < imageSize.x && samplePixel.y < imageSize.y) {
                                half4 neighbor = content.eval(
                                    fragcoord + vec2(float(dx), float(dy)));
                                neighborRgb = unpremultiplyToBytes(neighbor);
                            }
                            minNeighbor = min(minNeighbor, neighborRgb);
                            maxNeighbor = max(maxNeighbor, neighborRgb);
                        }
                    }
                }

                float alpha = float(center.a);
                float3 result = clamp(centerRgb, minNeighbor, maxNeighbor) / 255.0 * alpha;
                return half4(result, center.a);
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
