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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeShader
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair
import org.pushingpixels.aurora.filters.utility.makeMultiStopHorizontalGradientShader
import org.pushingpixels.aurora.filters.utility.makePassthroughShader

/**
 * A filter which produces a simulated wood texture.
 * This replicates the JH-Labs Java Image Filters WoodFilter algorithm.
 *
 * @param scale the scale of the texture (default 200.0, range 1..300+)
 * @param stretch the stretch factor of the texture (default 10.0, range 1..50+)
 * @param angle the angle of the texture in radians (default PI/2)
 * @param rings the rings value (default 0.5, range 0..1)
 * @param turbulence the turbulence of the texture (default 0.0, range 0..1)
 * @param fibres the amount of fibres in the texture (default 0.5, range 0..1)
 * @param gain the gain of the texture (default 0.8, range 0..1)
 * @param color1 the first colormap color as RGBA float4 (default light tan)
 * @param color2 the second colormap color as RGBA float4 (default dark brown)
 */
object WoodFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader colormap;
            uniform float scale;
            uniform float stretch;
            uniform float angle;
            uniform float rings;
            uniform float turbulence;
            uniform float fibres;
            uniform float gain;
            $NoiseFunc
            float smoothStep(float a, float b, float x) {
                if (x < a) return 0.0;
                if (x >= b) return 1.0;
                x = (x - a) / (b - a);
                return x * x * (3.0 - 2.0 * x);
            }
            half4 main(vec2 fragcoord) {
                // Rotation matrix from angle
                float cosA = cos(angle);
                float sinA = sin(angle);
                float nx = cosA * fragcoord.x + sinA * fragcoord.y;
                float ny = -sinA * fragcoord.x + cosA * fragcoord.y;

                // Scale coordinates
                nx /= scale;
                ny /= scale * stretch;

                // Base noise
                float f = noise2(vec2(nx, ny));

                // Turbulence overlay
                f += 0.1 * turbulence * noise2(vec2(nx * 0.05, ny * 20.0));

                // Normalize to 0..1
                f = f * 0.5 + 0.5;

                // Ring pattern - fractional part
                f *= rings * 50.0;
                f = f - floor(f);

                // Smooth step to create ring edges
                f *= 1.0 - smoothStep(gain, 1.0, f);

                // Fiber noise overlay
                f += fibres * noise2(vec2(nx * scale, ny * 50.0));

                // Clamp f to [0, 1] for colormap lookup
                f = clamp(f, 0.0, 1.0);

                // Linear colormap interpolation
                return colormap.eval(vec2(f * 256, 0));
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun effectModifier(
        scale: Float = 200f,
        stretch: Float = 10.0f,
        angle: Float = (Math.PI / 2.0).toFloat(),
        rings: Float = 0.5f,
        turbulence: Float = 0.0f,
        fibres: Float = 0.5f,
        gain: Float = 0.8f,
        colors: List<Color> = listOf(Color(0xFFE5C494), Color(0xFF987B51))
    ): Modifier {
        return Modifier.drawWithCache {
            val builder = RuntimeShaderBuilder(effect)
            configureUniforms(builder, scale, stretch, angle, rings, turbulence, fibres, gain, colors)
            builder.child("content", makePassthroughShader())
            val shader = builder.makeShader()
            val shaderBrush = ShaderBrush(shader.asComposeShader())
            onDrawBehind {
                drawRect(brush = shaderBrush)
            }
        }
    }

    fun imageFilter(
        size: FloatPair,
        scale: Float = 200f,
        stretch: Float = 10.0f,
        angle: Float = (Math.PI / 2.0).toFloat(),
        rings: Float = 0.5f,
        turbulence: Float = 0.0f,
        fibres: Float = 0.5f,
        gain: Float = 0.8f,
        colors: List<Color> = listOf(Color(0xFFE5C494), Color(0xFF987B51))
    ): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, scale, stretch, angle, rings, turbulence, fibres, gain, colors)
        return ImageFilter.makeRuntimeShader(builder, "content", null)
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        scale: Float = 200f,
        stretch: Float = 10.0f,
        angle: Float = (Math.PI / 2.0).toFloat(),
        rings: Float = 0.5f,
        turbulence: Float = 0.0f,
        fibres: Float = 0.5f,
        gain: Float = 0.8f,
        colors: List<Color> = listOf(Color(0xFFE5C494), Color(0xFF987B51))
    ) {
        shaderBuilder.uniform("scale", scale)
        shaderBuilder.uniform("stretch", stretch)
        shaderBuilder.uniform("angle", angle)
        shaderBuilder.uniform("rings", rings)
        shaderBuilder.uniform("turbulence", turbulence)
        shaderBuilder.uniform("fibres", fibres)
        shaderBuilder.uniform("gain", gain)
        shaderBuilder.child("colormap", makeMultiStopHorizontalGradientShader(colors))
    }
}
