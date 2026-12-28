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
import androidx.compose.ui.Modifier
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/** A filter which removes noise using the JH-Labs pepper-and-salt algorithm. */
object DespeckleFilter : SizeAwareFilter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 imageSize;

            float3 unpremultiplyToBytes(half4 color) {
                return color.a > 0.0
                    ? floor(clamp(float3(color.rgb) / float(color.a) * 255.0,
                        float3(0.0), float3(255.0)) + 0.5)
                    : float3(0.0);
            }

            float3 pepperAndSalt(float3 color, float3 first, float3 second) {
                if (color.r < first.r) color.r += 1.0;
                if (color.r < second.r) color.r += 1.0;
                if (color.r > first.r) color.r -= 1.0;
                if (color.r > second.r) color.r -= 1.0;

                if (color.g < first.g) color.g += 1.0;
                if (color.g < second.g) color.g += 1.0;
                if (color.g > first.g) color.g -= 1.0;
                if (color.g > second.g) color.g -= 1.0;

                if (color.b < first.b) color.b += 1.0;
                if (color.b < second.b) color.b += 1.0;
                if (color.b > first.b) color.b -= 1.0;
                if (color.b > second.b) color.b -= 1.0;
                return color;
            }

            half4 main(vec2 fragcoord) {
                half4 center = content.eval(fragcoord);
                float3 color = unpremultiplyToBytes(center);
                vec2 pixel = floor(fragcoord);
                bool xIn = pixel.x > 0.0 && pixel.x < imageSize.x - 1.0;
                bool yIn = pixel.y > 0.0 && pixel.y < imageSize.y - 1.0;

                if (yIn) {
                    float3 above = unpremultiplyToBytes(content.eval(fragcoord + vec2(0.0, -1.0)));
                    float3 below = unpremultiplyToBytes(content.eval(fragcoord + vec2(0.0, 1.0)));
                    color = pepperAndSalt(color, above, below);
                }

                if (xIn) {
                    float3 left = unpremultiplyToBytes(content.eval(fragcoord + vec2(-1.0, 0.0)));
                    float3 right = unpremultiplyToBytes(content.eval(fragcoord + vec2(1.0, 0.0)));
                    color = pepperAndSalt(color, left, right);
                }

                if (yIn && xIn) {
                    float3 topLeft = unpremultiplyToBytes(content.eval(fragcoord + vec2(-1.0, -1.0)));
                    float3 bottomRight = unpremultiplyToBytes(content.eval(fragcoord + vec2(1.0, 1.0)));
                    color = pepperAndSalt(color, topLeft, bottomRight);

                    float3 bottomLeft = unpremultiplyToBytes(content.eval(fragcoord + vec2(-1.0, 1.0)));
                    float3 topRight = unpremultiplyToBytes(content.eval(fragcoord + vec2(1.0, -1.0)));
                    color = pepperAndSalt(color, bottomLeft, topRight);
                }

                return half4(color * (float(center.a) / 255.0), center.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(size: FloatPair): ImageFilter {
        val despeckleShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(despeckleShaderBuilder, size)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = despeckleShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(): Modifier {
        return sizeAwareEffectModifier { size -> imageFilter(size) }
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair
    ) {
        shaderBuilder.uniform("imageSize", size.first, size.second)
    }
}
