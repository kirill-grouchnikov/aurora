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

/** A Gaussian-weighted blur that preserves edges, based on the JH-Labs SmartBlurFilter. */
object SmartBlurFilter : SizeAwareFilter {
    const val DefaultHRadius = 5
    const val DefaultVRadius = 5
    const val DefaultThreshold = 10

    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 contentSize;
            uniform vec2 direction;
            uniform float radius;
            uniform float threshold;

            float3 unpremultiplyToBytes(half4 color) {
                if (color.a <= 0.0) return float3(0.0);
                return floor(clamp(float3(color.rgb) / float(color.a) * 255.0 + 0.5,
                    float3(0.0), float3(255.0)));
            }

            float weightedChannel(float sum, float totalWeight, float centerValue) {
                if (totalWeight == 0.0) return centerValue;
                return floor(sum / totalWeight + 0.5);
            }

            bool withinThreshold(float first, float second, float limit) {
                float difference = first - second;
                return difference >= -limit && difference <= limit;
            }

            half4 main(vec2 fragcoord) {
                half4 center = content.eval(fragcoord);
                if (radius <= 0.0) return center;

                float3 centerRgb = unpremultiplyToBytes(center);
                float centerAlpha = floor(float(center.a) * 255.0 + 0.5);
                float kernelRadius = ceil(radius);
                float sigma = radius / 3.0;
                float sigma22 = 2.0 * sigma * sigma;
                float radiusSquared = radius * radius;

                float sumR = 0.0;
                float sumG = 0.0;
                float sumB = 0.0;
                float sumA = 0.0;
                float weightR = 0.0;
                float weightG = 0.0;
                float weightB = 0.0;
                float weightA = 0.0;

                for (int offset = -20; offset <= 20; offset++) {
                    if (float(offset) >= -kernelRadius && float(offset) <= kernelRadius &&
                        float(offset * offset) <= radiusSquared) {
                        vec2 samplePixel = floor(fragcoord) + direction * float(offset);
                        vec2 sampleCoord = fragcoord;
                        if (samplePixel.x >= 0.0 && samplePixel.y >= 0.0 &&
                            samplePixel.x < contentSize.x && samplePixel.y < contentSize.y) {
                            sampleCoord = fragcoord + direction * float(offset);
                        }
                        half4 neighbor = content.eval(sampleCoord);
                        float3 neighborRgb = unpremultiplyToBytes(neighbor);
                        float neighborAlpha = floor(float(neighbor.a) * 255.0 + 0.5);
                        float weight = exp(-float(offset * offset) / sigma22);

                        if (withinThreshold(centerAlpha, neighborAlpha, threshold)) {
                            sumA += weight * neighborAlpha;
                            weightA += weight;
                        }
                        if (withinThreshold(centerRgb.r, neighborRgb.r, threshold)) {
                            sumR += weight * neighborRgb.r;
                            weightR += weight;
                        }
                        if (withinThreshold(centerRgb.g, neighborRgb.g, threshold)) {
                            sumG += weight * neighborRgb.g;
                            weightG += weight;
                        }
                        if (withinThreshold(centerRgb.b, neighborRgb.b, threshold)) {
                            sumB += weight * neighborRgb.b;
                            weightB += weight;
                        }
                    }
                }

                float alpha = weightedChannel(sumA, weightA, centerAlpha) / 255.0;
                float3 rgb = float3(
                    weightedChannel(sumR, weightR, centerRgb.r),
                    weightedChannel(sumG, weightG, centerRgb.g),
                    weightedChannel(sumB, weightB, centerRgb.b)
                ) / 255.0 * alpha;
                return half4(rgb, alpha);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        hRadius: Int = DefaultHRadius,
        vRadius: Int = DefaultVRadius,
        threshold: Int = DefaultThreshold
    ): ImageFilter {
        val horizontalShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(
            horizontalShaderBuilder, size, hRadius, vRadius, threshold, Direction.Horizontal
        )
        val horizontalImageFilter = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = horizontalShaderBuilder,
            shaderName = "content",
            input = null
        )

        val verticalShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(
            verticalShaderBuilder, size, hRadius, vRadius, threshold, Direction.Vertical
        )
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = verticalShaderBuilder,
            shaderName = "content",
            input = horizontalImageFilter
        )
    }

    @Composable
    fun effectModifier(
        hRadius: Int = DefaultHRadius,
        vRadius: Int = DefaultVRadius,
        threshold: Int = DefaultThreshold
    ): Modifier = sizeAwareEffectModifier { size -> imageFilter(size, hRadius, vRadius, threshold) }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        hRadius: Int = DefaultHRadius,
        vRadius: Int = DefaultVRadius,
        threshold: Int = DefaultThreshold,
        direction: Direction = Direction.Horizontal
    ) {
        shaderBuilder.uniform("contentSize", size.first, size.second)
        val radius = when (direction) {
            Direction.Horizontal -> hRadius
            Direction.Vertical -> vRadius
        }
        val directionVector = when (direction) {
            Direction.Horizontal -> FloatPair(1f, 0f)
            Direction.Vertical -> FloatPair(0f, 1f)
        }
        shaderBuilder.uniform("direction", directionVector.first, directionVector.second)
        shaderBuilder.uniform("radius", radius.coerceIn(0, 100).toFloat())
        shaderBuilder.uniform("threshold", threshold.toFloat())
    }
}
