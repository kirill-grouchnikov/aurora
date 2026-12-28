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

enum class Direction {
    Horizontal,
    Vertical
}

/** A Gaussian blur filter that replicates the JH-Labs GaussianFilter. */
object GaussianFilter : SizeAwareFilter {
    const val DefaultRadius = 2f

    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 imageSize;
            uniform vec2 direction;
            uniform float radius;

            half4 main(vec2 fragcoord) {
                float filterRadius = max(radius, 0.0);
                int kernelRadius = int(ceil(filterRadius));
                float sigma = max(filterRadius / 3.0, 0.0001);
                float sigma22 = 2.0 * sigma * sigma;
                float radiusSquared = filterRadius * filterRadius;
                vec2 minCoord = vec2(0.5);
                vec2 maxCoord = max(imageSize - minCoord, minCoord);

                half4 sum = half4(0.0);
                float total = 0.0;
                for (int offset = -20; offset <= 20; offset++) {
                    if (offset >= -kernelRadius && offset <= kernelRadius) {
                        float distance = float(offset * offset);
                        if (distance <= radiusSquared) {
                            float weight = exp(-distance / sigma22);
                            vec2 sampleCoord = clamp(
                                fragcoord + direction * float(offset), minCoord, maxCoord);
                            sum += content.eval(sampleCoord) * weight;
                            total += weight;
                        }
                    }
                }
                return sum / total;
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(size: FloatPair, radius: Float = DefaultRadius): ImageFilter {
        val horizontalShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(horizontalShaderBuilder, size, radius, Direction.Horizontal)
        val horizontalImageFilter = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = horizontalShaderBuilder,
            shaderName = "content",
            input = null
        )

        val verticalShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(verticalShaderBuilder, size, radius, Direction.Vertical)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = verticalShaderBuilder,
            shaderName = "content",
            input = horizontalImageFilter
        )
    }

    @Composable
    fun effectModifier(radius: Float = DefaultRadius): Modifier {
        return sizeAwareEffectModifier { size -> imageFilter(size, radius) }
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        radius: Float = DefaultRadius,
        direction: Direction = Direction.Horizontal
    ) {
        shaderBuilder.uniform("imageSize", size.first, size.second)
        val directionVector = when (direction) {
            Direction.Horizontal -> FloatPair(1f, 0f)
            Direction.Vertical -> FloatPair(0f, 1f)
        }
        shaderBuilder.uniform("direction", directionVector.first, directionVector.second)
        shaderBuilder.uniform("radius", radius)
    }
}
