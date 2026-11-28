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

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * A filter which adds a sparkle/glitter effect radiating from the center of the image.
 * Replicates the JH-Labs SparkleFilter (extends PointFilter).
 *
 * @param rays number of sparkle rays (default 50)
 * @param radius radius of the sparkle effect in pixels (default 25)
 * @param amount sparkle intensity 0-100 (default 50)
 * @param color sparkle color as 0xRRGGBB int (default white)
 * @param randomness randomness variation of ray lengths 0-100 (default 25)
 * @param seed random seed for ray length generation (default 371)

 */
object SparkleFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int rays;
            uniform int radius;
            uniform float amount;
            uniform half3 color;
            uniform int randomness;
            uniform float seed;
            uniform vec2 contentSize;

            // Simple hash-based noise for ray length generation
            float hash(float n) {
                return fract(sin(n) * 43758.5453);
            }

            // Bounded Gaussian similar to Java's Random.nextGaussian()
            // Uses Central Limit Theorem: sum of 12 uniform randoms minus 6
            // This produces a bounded range of approximately [-6, +6]
            float gaussian(float index, float seed) {
                float sum = 0.0;
                for (int j = 0; j < 12; j++) {
                    sum += hash(index + seed + float(j) * 100.0);
                }
                return sum - 6.0;
            }

            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                vec2 center = contentSize * 0.5;
                float dx = fragcoord.x - center.x;
                float dy = fragcoord.y - center.y;
                float distance = dx * dx + dy * dy;
                float angle = atan(dy, dx);
                float d = (angle + 3.14159) / 6.28318 * float(rays);
                int i = int(d);
                float f = d - float(i);

                // Generate ray lengths deterministically from seed
                float rayLengths0 = float(radius);
                float u1 = hash(float(i) + seed);
                float u2 = hash(float(i) + seed + 1.0);
                float gauss = gaussian(max(u1, 0.0001), u2);
                rayLengths0 += float(randomness) / 100.0 * float(radius) * gauss;

                float rayLengths1 = float(radius);
                float u3 = hash(float(i + 1) + seed);
                float u4 = hash(float(i + 1) + seed + 1.0);
                float gauss1 = gaussian(max(u3, 0.0001), u4);
                rayLengths1 += float(randomness) / 100.0 * float(radius) * gauss1;

                float length = mix(rayLengths0, rayLengths1, f);
                float g = (length * length) / (distance + 0.0001);
                g = pow(g, (100.0 - amount) / 50.0);
                f -= 0.5;
                f = 1.0 - f * f;
                f *= g;
                f = clamp(f, 0.0, 1.0);
                half3 rgb = mix(c.rgb, color, f);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        rays: Int = 50,
        radius: Int = 25,
        amount: Int = 50,
        color: Color = Color.White,
        randomness: Int = 25,
        seed: Long = 371L
    ): ImageFilter {
        val sparkleShaderBuilder = RuntimeShaderBuilder(this@SparkleFilter.effect)
        sparkleShaderBuilder.uniform("contentSize", size.first, size.second)
        sparkleShaderBuilder.uniform("rays", rays)
        sparkleShaderBuilder.uniform("radius", radius)
        sparkleShaderBuilder.uniform("amount", amount.toFloat())
        sparkleShaderBuilder.uniform("color", color.red, color.green, color.blue)
        sparkleShaderBuilder.uniform("randomness", randomness)
        sparkleShaderBuilder.uniform("seed", seed.toFloat())
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = sparkleShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        rays: Int = 50,
        radius: Int = 25,
        amount: Int = 50,
        color: Color = Color.White,
        randomness: Int = 25,
        seed: Long = 371L
    ): Modifier {
        var contentSize by remember { mutableStateOf<Pair<Float, Float>?>(null) }

        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize = Pair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize ?: return@graphicsLayer
            val sparkleShaderBuilder = RuntimeShaderBuilder(this@SparkleFilter.effect)
            sparkleShaderBuilder.uniform("contentSize", size.first, size.second)
            sparkleShaderBuilder.uniform("rays", rays)
            sparkleShaderBuilder.uniform("radius", radius)
            sparkleShaderBuilder.uniform("amount", amount.toFloat())
            sparkleShaderBuilder.uniform("color", color.red, color.green, color.blue)
            sparkleShaderBuilder.uniform("randomness", randomness)
            sparkleShaderBuilder.uniform("seed", seed.toFloat())
            renderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = sparkleShaderBuilder,
                shaderName = "content",
                input = null
            ).asComposeRenderEffect()
            clip = true
        }
    }
}
