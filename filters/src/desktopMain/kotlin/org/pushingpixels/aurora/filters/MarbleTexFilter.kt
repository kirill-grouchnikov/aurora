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
 * A filter which generates a marble texture (texture-only version).
 * Replicates the JH-Labs MarbleTexFilter.
 *
 * @param scale the scale of the texture (default 32.0f)
 * @param stretch the stretch factor (default 1.0f)
 * @param angle the rotation angle in radians (default 0.0f)
 * @param turbulence the turbulence amount (default 1.0f)
 * @param turbulenceFactor the turbulence factor (default 0.5f)
 */
object MarbleTexFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader colormap;
            uniform float scale;
            uniform float stretch;
            uniform float angle;
            uniform float turbulence;
            uniform float turbulenceFactor;
            $NoiseFunc
            float noise2t(vec2 p, float t) {
                // Turbulence noise with time offset
                vec2 i = floor(p + t);
                vec2 f = fract(p + t);
                f = f * f * (3.0 - 2.0 * f);
                float a = hash(i);
                float b = hash(i + vec2(1.0, 0.0));
                float c = hash(i + vec2(0.0, 1.0));
                float d = hash(i + vec2(1.0, 1.0));
                return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
            }
            half4 main(vec2 fragcoord) {
                // Rotation matrix from angle
                float cosA = cos(angle);
                float sinA = sin(angle);
                float nx = cosA * fragcoord.x + sinA * fragcoord.y;
                float ny = -sinA * fragcoord.x + cosA * fragcoord.y;
                nx /= scale * stretch;
                ny /= scale;

                // Turbulence-based chaos
                float chaos = turbulenceFactor * noise2t(vec2(nx, ny), turbulence);
                float f = sin(sin(8.0 * chaos + 7.0 * nx + 3.0 * ny));
                float t = abs(f);

                float greenLayer = t;
                float brownLayer = t;

                float perturb = abs(sin(40.0 * chaos));
                float brownPerturb = 0.6 * perturb + 0.3;
                float greenPerturb = 0.2 * perturb + 0.8;
                float grnPerturb = 0.15 * perturb + 0.85;
                float grn = 0.5 * pow(abs(brownLayer), 0.3);
                brownLayer = pow(0.5 * (brownLayer + 1.0), 0.6) * brownPerturb;
                greenLayer = pow(0.5 * (greenLayer + 1.0), 0.6) * greenPerturb;

                float red = (0.5 * brownLayer + 0.35 * greenLayer) * 2.0 * grn;
                float blu = (0.25 * brownLayer + 0.35 * greenLayer) * 2.0 * grn;
                grn *= max(brownLayer, greenLayer) * grnPerturb;

                // Blend with colormap colors
                half3 rgb = colormap.eval(vec2(grn * 256, 0)).rgb;
                rgb.r *= red;
                rgb.g *= grn;
                rgb.b *= blu;
                rgb = clamp(rgb, 0.0, 1.0);
                return half4(rgb, 1.0);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun effectModifier(
        scale: Float = 32f,
        stretch: Float = 1f,
        angle: Float = 0f,
        turbulence: Float = 1f,
        turbulenceFactor: Float = 0.5f,
        colors: List<Color> = listOf(Color(0xFF8B4513), Color(0xFF228B22))
    ): Modifier {
        return Modifier.drawWithCache {
            val builder = RuntimeShaderBuilder(effect)
            configureUniforms(builder, scale, stretch, angle, turbulence, turbulenceFactor, colors)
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
        scale: Float = 32f,
        stretch: Float = 1f,
        angle: Float = 0f,
        turbulence: Float = 1f,
        turbulenceFactor: Float = 0.5f,
        colors: List<Color> = listOf(Color(0xFF8B4513), Color(0xFF228B22))
    ): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, scale, stretch, angle, turbulence, turbulenceFactor, colors)
        return ImageFilter.makeRuntimeShader(builder, "content", null)
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        scale: Float = 32f,
        stretch: Float = 1f,
        angle: Float = 0f,
        turbulence: Float = 1f,
        turbulenceFactor: Float = 0.5f,
        colors: List<Color> = listOf(Color(0xFF8B4513), Color(0xFF228B22))
    ) {
        shaderBuilder.uniform("scale", scale)
        shaderBuilder.uniform("stretch", stretch)
        shaderBuilder.uniform("angle", angle)
        shaderBuilder.uniform("turbulence", turbulence)
        shaderBuilder.uniform("turbulenceFactor", turbulenceFactor)
        shaderBuilder.child("colormap", makeMultiStopHorizontalGradientShader(colors))
    }
}
