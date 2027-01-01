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

/** A median filter that replicates the JH-Labs 3x3 RGB medoid operation. */
object MedianFilter : SizeAwareFilter {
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

            float colorDistance(float3 first, float3 second) {
                float3 difference = abs(first - second);
                return difference.r + difference.g + difference.b;
            }

            half4 main(vec2 fragcoord) {
                float3 colors[9];
                float alphas[9];
                colors[0] = float3(0.0); alphas[0] = 255.0;
                colors[1] = float3(0.0); alphas[1] = 255.0;
                colors[2] = float3(0.0); alphas[2] = 255.0;
                colors[3] = float3(0.0); alphas[3] = 255.0;
                colors[4] = float3(0.0); alphas[4] = 255.0;
                colors[5] = float3(0.0); alphas[5] = 255.0;
                colors[6] = float3(0.0); alphas[6] = 255.0;
                colors[7] = float3(0.0); alphas[7] = 255.0;
                colors[8] = float3(0.0); alphas[8] = 255.0;
                int sampleCount = 0;
                vec2 pixel = floor(fragcoord);
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        vec2 samplePixel = pixel + vec2(float(dx), float(dy));
                        if (samplePixel.x >= 0.0 && samplePixel.y >= 0.0 &&
                            samplePixel.x < imageSize.x && samplePixel.y < imageSize.y) {
                            half4 sampleColor = content.eval(
                                fragcoord + vec2(float(dx), float(dy)));
                            float3 sampleRgb = unpremultiplyToBytes(sampleColor);
                            float sampleAlpha = floor(float(sampleColor.a) * 255.0 + 0.5);
                            if (sampleCount == 0) {
                                colors[0] = sampleRgb; alphas[0] = sampleAlpha;
                            } else if (sampleCount == 1) {
                                colors[1] = sampleRgb; alphas[1] = sampleAlpha;
                            } else if (sampleCount == 2) {
                                colors[2] = sampleRgb; alphas[2] = sampleAlpha;
                            } else if (sampleCount == 3) {
                                colors[3] = sampleRgb; alphas[3] = sampleAlpha;
                            } else if (sampleCount == 4) {
                                colors[4] = sampleRgb; alphas[4] = sampleAlpha;
                            } else if (sampleCount == 5) {
                                colors[5] = sampleRgb; alphas[5] = sampleAlpha;
                            } else if (sampleCount == 6) {
                                colors[6] = sampleRgb; alphas[6] = sampleAlpha;
                            } else if (sampleCount == 7) {
                                colors[7] = sampleRgb; alphas[7] = sampleAlpha;
                            } else if (sampleCount == 8) {
                                colors[8] = sampleRgb; alphas[8] = sampleAlpha;
                            }
                            sampleCount++;
                        }
                    }
                }

                float3 medianColor = colors[0];
                float medianAlpha = alphas[0];
                float minimumDistance = colorDistance(colors[0], colors[0]) +
                    colorDistance(colors[0], colors[1]) + colorDistance(colors[0], colors[2]) +
                    colorDistance(colors[0], colors[3]) + colorDistance(colors[0], colors[4]) +
                    colorDistance(colors[0], colors[5]) + colorDistance(colors[0], colors[6]) +
                    colorDistance(colors[0], colors[7]) + colorDistance(colors[0], colors[8]);

                float distance = colorDistance(colors[1], colors[0]) +
                    colorDistance(colors[1], colors[1]) + colorDistance(colors[1], colors[2]) +
                    colorDistance(colors[1], colors[3]) + colorDistance(colors[1], colors[4]) +
                    colorDistance(colors[1], colors[5]) + colorDistance(colors[1], colors[6]) +
                    colorDistance(colors[1], colors[7]) + colorDistance(colors[1], colors[8]);
                if (distance < minimumDistance) {
                    minimumDistance = distance;
                    medianColor = colors[1]; medianAlpha = alphas[1];
                }
                distance = colorDistance(colors[2], colors[0]) +
                    colorDistance(colors[2], colors[1]) + colorDistance(colors[2], colors[2]) +
                    colorDistance(colors[2], colors[3]) + colorDistance(colors[2], colors[4]) +
                    colorDistance(colors[2], colors[5]) + colorDistance(colors[2], colors[6]) +
                    colorDistance(colors[2], colors[7]) + colorDistance(colors[2], colors[8]);
                if (distance < minimumDistance) {
                    minimumDistance = distance;
                    medianColor = colors[2]; medianAlpha = alphas[2];
                }
                distance = colorDistance(colors[3], colors[0]) +
                    colorDistance(colors[3], colors[1]) + colorDistance(colors[3], colors[2]) +
                    colorDistance(colors[3], colors[3]) + colorDistance(colors[3], colors[4]) +
                    colorDistance(colors[3], colors[5]) + colorDistance(colors[3], colors[6]) +
                    colorDistance(colors[3], colors[7]) + colorDistance(colors[3], colors[8]);
                if (distance < minimumDistance) {
                    minimumDistance = distance;
                    medianColor = colors[3]; medianAlpha = alphas[3];
                }
                distance = colorDistance(colors[4], colors[0]) +
                    colorDistance(colors[4], colors[1]) + colorDistance(colors[4], colors[2]) +
                    colorDistance(colors[4], colors[3]) + colorDistance(colors[4], colors[4]) +
                    colorDistance(colors[4], colors[5]) + colorDistance(colors[4], colors[6]) +
                    colorDistance(colors[4], colors[7]) + colorDistance(colors[4], colors[8]);
                if (distance < minimumDistance) {
                    minimumDistance = distance;
                    medianColor = colors[4]; medianAlpha = alphas[4];
                }
                distance = colorDistance(colors[5], colors[0]) +
                    colorDistance(colors[5], colors[1]) + colorDistance(colors[5], colors[2]) +
                    colorDistance(colors[5], colors[3]) + colorDistance(colors[5], colors[4]) +
                    colorDistance(colors[5], colors[5]) + colorDistance(colors[5], colors[6]) +
                    colorDistance(colors[5], colors[7]) + colorDistance(colors[5], colors[8]);
                if (distance < minimumDistance) {
                    minimumDistance = distance;
                    medianColor = colors[5]; medianAlpha = alphas[5];
                }
                distance = colorDistance(colors[6], colors[0]) +
                    colorDistance(colors[6], colors[1]) + colorDistance(colors[6], colors[2]) +
                    colorDistance(colors[6], colors[3]) + colorDistance(colors[6], colors[4]) +
                    colorDistance(colors[6], colors[5]) + colorDistance(colors[6], colors[6]) +
                    colorDistance(colors[6], colors[7]) + colorDistance(colors[6], colors[8]);
                if (distance < minimumDistance) {
                    minimumDistance = distance;
                    medianColor = colors[6]; medianAlpha = alphas[6];
                }
                distance = colorDistance(colors[7], colors[0]) +
                    colorDistance(colors[7], colors[1]) + colorDistance(colors[7], colors[2]) +
                    colorDistance(colors[7], colors[3]) + colorDistance(colors[7], colors[4]) +
                    colorDistance(colors[7], colors[5]) + colorDistance(colors[7], colors[6]) +
                    colorDistance(colors[7], colors[7]) + colorDistance(colors[7], colors[8]);
                if (distance < minimumDistance) {
                    minimumDistance = distance;
                    medianColor = colors[7]; medianAlpha = alphas[7];
                }
                distance = colorDistance(colors[8], colors[0]) +
                    colorDistance(colors[8], colors[1]) + colorDistance(colors[8], colors[2]) +
                    colorDistance(colors[8], colors[3]) + colorDistance(colors[8], colors[4]) +
                    colorDistance(colors[8], colors[5]) + colorDistance(colors[8], colors[6]) +
                    colorDistance(colors[8], colors[7]) + colorDistance(colors[8], colors[8]);
                if (distance < minimumDistance) {
                    medianColor = colors[8]; medianAlpha = alphas[8];
                }

                float alpha = medianAlpha / 255.0;
                float3 rgb = medianColor / 255.0 * alpha;
                return half4(rgb, alpha);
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
