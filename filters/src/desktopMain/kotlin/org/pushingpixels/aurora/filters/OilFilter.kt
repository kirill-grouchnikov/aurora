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

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair
import java.util.concurrent.ConcurrentHashMap

/** A filter which creates an oil painting effect, matching the JH-Labs OilFilter. */
object OilFilter : SizeAwareFilter {
    const val DefaultRange = 3
    const val DefaultLevels = 256

    private val effectsByRange = ConcurrentHashMap<Int, RuntimeEffect>()

    override val effect: RuntimeEffect
        get() = effectForRange(DefaultRange)

    private fun effectForRange(range: Int): RuntimeEffect = effectsByRange.computeIfAbsent(range) {
        @Language("GLSL")
        val shaderTemplate = """
            uniform shader content;
            uniform vec2 imageSize;
            uniform int range;
            uniform int levels;

            float3 unpremultiplyToBytes(half4 color) {
                if (color.a <= 0.0) return float3(0.0);
                return floor(clamp(float3(color.rgb) / float(color.a) * 255.0 + 0.5,
                    float3(0.0), float3(255.0)));
            }

            float3 toBins(float3 color) {
                return floor(color * float(levels) / 256.0);
            }

            half4 main(vec2 fragcoord) {
                vec2 pixel = floor(fragcoord);
                float3 bestBins = float3(0.0);
                float3 maxCounts = float3(-1.0);
                for (int dy = -__RANGE__; dy <= __RANGE__; dy++) {
                    for (int dx = -__RANGE__; dx <= __RANGE__; dx++) {
                        if (dy >= -range && dy <= range && dx >= -range && dx <= range) {
                            vec2 candidatePixel = pixel + vec2(float(dx), float(dy));
                            if (candidatePixel.x >= 0.0 && candidatePixel.y >= 0.0 &&
                                candidatePixel.x < imageSize.x && candidatePixel.y < imageSize.y) {
                                float3 candidateBins = toBins(unpremultiplyToBytes(
                                    content.eval(fragcoord + vec2(float(dx), float(dy)))));
                                float3 candidateCounts = float3(0.0);

                                for (int sampleDy = -__RANGE__; sampleDy <= __RANGE__; sampleDy++) {
                                    for (int sampleDx = -__RANGE__; sampleDx <= __RANGE__; sampleDx++) {
                                        if (sampleDy >= -range && sampleDy <= range &&
                                            sampleDx >= -range && sampleDx <= range) {
                                            vec2 samplePixel = pixel +
                                                vec2(float(sampleDx), float(sampleDy));
                                            if (samplePixel.x >= 0.0 && samplePixel.y >= 0.0 &&
                                                samplePixel.x < imageSize.x && samplePixel.y < imageSize.y) {
                                                float3 sampleBins = toBins(unpremultiplyToBytes(
                                                    content.eval(fragcoord +
                                                        vec2(float(sampleDx), float(sampleDy)))));
                                                if (sampleBins.r == candidateBins.r) {
                                                    candidateCounts.r += 1.0;
                                                }
                                                if (sampleBins.g == candidateBins.g) {
                                                    candidateCounts.g += 1.0;
                                                }
                                                if (sampleBins.b == candidateBins.b) {
                                                    candidateCounts.b += 1.0;
                                                }
                                            }
                                        }
                                    }
                                }

                                if (candidateCounts.r > maxCounts.r ||
                                    (candidateCounts.r == maxCounts.r &&
                                        candidateBins.r < bestBins.r)) {
                                    maxCounts.r = candidateCounts.r;
                                    bestBins.r = candidateBins.r;
                                }
                                if (candidateCounts.g > maxCounts.g ||
                                    (candidateCounts.g == maxCounts.g &&
                                        candidateBins.g < bestBins.g)) {
                                    maxCounts.g = candidateCounts.g;
                                    bestBins.g = candidateBins.g;
                                }
                                if (candidateCounts.b > maxCounts.b ||
                                    (candidateCounts.b == maxCounts.b &&
                                        candidateBins.b < bestBins.b)) {
                                    maxCounts.b = candidateCounts.b;
                                    bestBins.b = candidateBins.b;
                                }
                            }
                        }
                    }
                }

                half4 center = content.eval(fragcoord);
                float scale = floor(256.0 / float(levels));
                float3 result = bestBins * scale / 255.0 * float(center.a);
                return half4(result, center.a);
            }
        """
        RuntimeEffect.makeForShader(shaderTemplate.replace("__RANGE__", it.toString()))
    }

    fun imageFilter(
        size: FloatPair,
        range: Int = DefaultRange,
        levels: Int = DefaultLevels
    ): ImageFilter {
        val shaderBuilder = RuntimeShaderBuilder(effectForRange(range.coerceAtLeast(0)))
        configureUniforms(shaderBuilder, size, range, levels)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = shaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        range: Int = DefaultRange,
        levels: Int = DefaultLevels
    ): Modifier = sizeAwareEffectModifier { size -> imageFilter(size, range, levels) }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        range: Int = DefaultRange,
        levels: Int = DefaultLevels
    ) {
        shaderBuilder.uniform("imageSize", size.first, size.second)
        shaderBuilder.uniform("range", range.coerceAtLeast(0))
        shaderBuilder.uniform("levels", levels.coerceAtLeast(1))
    }
}
