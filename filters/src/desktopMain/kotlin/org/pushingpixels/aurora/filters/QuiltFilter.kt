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

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair
import org.pushingpixels.aurora.filters.utility.makeMultiStopHorizontalGradientShader

/**
 * A filter which generates a Barnsley fern fractal texture.
 * Replicates the JH-Labs QuiltFilter.
 *
 * @param seed the random seed (default 567)
 * @param iterations the number of iterations (default 25000)
 * @param a the IFS coefficient a (default -0.59f)
 * @param b the IFS coefficient b (default 0.2f)
 * @param c the IFS coefficient c (default 0.1f)
 * @param d the IFS coefficient d (default 0.0f)
 * @param k the IFS coefficient k (default 0)
 * @param colors the colormap colors (default green to dark green)
 */
class QuiltFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader colormap;
            uniform int seed;
            uniform int iterations;
            uniform float a;
            uniform float b;
            uniform float c;
            uniform float d;
            uniform int k;
            uniform vec2 imageSize;
            float hash(int n) {
                return fract(sin(float(n)) * 43758.5453);
            }
            half4 main(vec2 fragcoord) {
                // Create a density map using IFS (Iterated Function System)
                float px = fragcoord.x / imageSize.x;
                float py = fragcoord.y / imageSize.y;

                // Initialize density grid
                float density = 0.0;
                float x = 0.0;
                float y = 0.0;
                int intSeed = seed;

                for (int i = 0; i < 100; i++) {
                    if (i >= iterations) break;
                    float r = hash(intSeed + i);
                    // Barnsley fern IFS transformation
                    float newX, newY;
                    if (r < 0.01) {
                        newX = 0.0;
                        newY = 0.0;
                    } else if (r < 0.86) {
                        newX = a * x;
                        newY = b * y;
                    } else if (r < 0.93) {
                        newX = c * x + d * y;
                        newY = -d * x + c * y;
                    } else {
                        newX = d * x + c * y;
                        newY = -b * x + a * y;
                    }
                    x = newX;
                    y = newY;

                    // Check if point is near current pixel
                    float sx = (x + 1.0) * 0.5;
                    float sy = y * 0.5 + 0.1;
                    float dist = length(vec2(sx, sy) - vec2(px, py));
                    if (dist < 0.005) {
                        density += 1.0;
                    }
                }

                // Normalize density
                density /= 100.0;
                density = clamp(density, 0.0, 1.0);

                return colormap.eval(vec2(density * 256.0, 0.0));
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        seed: Int = 567,
        iterations: Int = 25000,
        a: Float = -0.59f,
        b: Float = 0.2f,
        c: Float = 0.1f,
        d: Float = 0f,
        k: Int = 0,
        colors: List<Color> = listOf(Color(0xFF00FF00), Color(0xFF006400))
    ): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, size, seed, iterations, a, b, c, d, k, colors)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        seed: Int = 567,
        iterations: Int = 25000,
        a: Float = -0.59f,
        b: Float = 0.2f,
        c: Float = 0.1f,
        d: Float = 0f,
        k: Int = 0,
        colors: List<Color> = listOf(Color(0xFF00FF00), Color(0xFF006400)),
        imageWidth: Float = 640f,
        imageHeight: Float = 480f
    ): Modifier {
        val contentSize = remember { mutableStateOf<FloatPair?>(null) }
        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize.value = FloatPair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize.value ?: return@graphicsLayer
            val builder = RuntimeShaderBuilder(effect)
            configureUniforms(builder, size, seed, iterations, a, b, c, d, k, colors)
            val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = builder,
                shaderName = "content",
                input = null
            ).asComposeRenderEffect()
            this.renderEffect = renderEffect
            clip = true
        }
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        seed: Int = 567,
        iterations: Int = 25000,
        a: Float = -0.59f,
        b: Float = 0.2f,
        c: Float = 0.1f,
        d: Float = 0f,
        k: Int = 0,
        colors: List<Color> = listOf(Color(0xFF00FF00), Color(0xFF006400))
    ) {
        shaderBuilder.uniform("seed", seed)
        shaderBuilder.uniform("iterations", iterations)
        shaderBuilder.uniform("a", a)
        shaderBuilder.uniform("b", b)
        shaderBuilder.uniform("c", c)
        shaderBuilder.uniform("d", d)
        shaderBuilder.uniform("k", k)
        shaderBuilder.uniform("imageSize", size.first, size.second)
        shaderBuilder.child("colormap", makeMultiStopHorizontalGradientShader(colors))
    }
}
