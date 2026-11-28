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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair
import org.pushingpixels.aurora.filters.utility.makeMultiStopHorizontalGradientShader

/**
 * A filter which generates a plasma texture overlay.
 * Replicates the JH-Labs PlasmaFilter.
 */
object PlasmaFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader colormap;
            uniform float scaling;
            uniform float turbulence;
            uniform int seed;
            uniform int useColormap;
            $NoiseFunc
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float x = fragcoord.x;
                float y = fragcoord.y;
                // Plasma value from sine waves
                float v = (sin(x * 0.05) + sin(y * 0.05) + sin((x + y) * 0.05) + sin(sqrt(x * x + y * y) * 0.05)) * 0.25;
                // Add turbulence
                if (turbulence > 0.0) {
                    v += turbulence * (noise2(fragcoord * 0.01 + vec2(float(seed), float(seed))) * 2.0 - 1.0);
                }
                // Apply scaling displacement
                if (scaling > 0.0) {
                    v += scaling * (noise2(fragcoord * 0.02) * 2.0 - 1.0);
                }
                // Normalize to 0..1 range
                v = v * 0.5 + 0.5;
                v = clamp(v, 0.0, 1.0);
                half3 plasma;
                if (useColormap == 0) {
                    // Displace image colors
                    float dx = v * scaling;
                    float dy = (noise2(fragcoord * 0.02 + vec2(float(seed), float(seed * 2))) * 2.0 - 1.0) * scaling;
                    plasma = content.eval(fragcoord + vec2(dx, dy)).rgb;
                } else {
                    half4 colormapEval = colormap.eval(vec2(v * 256, 0));
                    plasma = half3(colormapEval.r, colormapEval.g, colormapEval.b);
                }
                return half4(plasma, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun renderEffect(
        turbulence: Float = 1.0f,
        scaling: Float = 0.0f,
        seed: Int = 567,
        colors: List<Color>? = null
    ): RenderEffect {
        val plasmaShaderBuilder = RuntimeShaderBuilder(this.effect)
        plasmaShaderBuilder.uniform("turbulence", turbulence)
        plasmaShaderBuilder.uniform("scaling", scaling)
        plasmaShaderBuilder.uniform("seed", seed)

        if (colors != null) {
            plasmaShaderBuilder.child("colormap",
                makeMultiStopHorizontalGradientShader(stops = colors))
            plasmaShaderBuilder.uniform("useColormap", 1)
        } else {
            plasmaShaderBuilder.uniform("useColormap", 0)
        }

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = plasmaShaderBuilder,
            shaderNames = arrayOf("content"),
            inputs = arrayOf(null)
        ).asComposeRenderEffect()
    }

    fun imageFilter(
        size: FloatPair,
        turbulence: Float = 1.0f,
        scaling: Float = 0.0f,
        seed: Int = 567,
        colors: List<Color>? = null
    ): ImageFilter {
        val plasmaShaderBuilder = RuntimeShaderBuilder(this.effect)
        plasmaShaderBuilder.uniform("turbulence", turbulence)
        plasmaShaderBuilder.uniform("scaling", scaling)
        plasmaShaderBuilder.uniform("seed", seed)

        if (colors != null) {
            plasmaShaderBuilder.child("colormap",
                makeMultiStopHorizontalGradientShader(stops = colors))
            plasmaShaderBuilder.uniform("useColormap", 1)
        } else {
            plasmaShaderBuilder.uniform("useColormap", 0)
        }

       return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = plasmaShaderBuilder,
            shaderNames = arrayOf("content"),
            inputs = arrayOf(null)
        )
    }

    fun effectModifier(
        turbulence: Float = 1.0f,
        scaling: Float = 0.0f,
        seed: Int = 567,
        colors: List<Color>? = null
    ): Modifier {
        val plasmaShaderBuilder = RuntimeShaderBuilder(this.effect)
        plasmaShaderBuilder.uniform("turbulence", turbulence)
        plasmaShaderBuilder.uniform("scaling", scaling)
        plasmaShaderBuilder.uniform("seed", seed)

        if (colors != null) {
            plasmaShaderBuilder.child("colormap",
                makeMultiStopHorizontalGradientShader(stops = colors))
            plasmaShaderBuilder.uniform("useColormap", 1)
        } else {
            plasmaShaderBuilder.uniform("useColormap", 0)
        }

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = plasmaShaderBuilder,
            shaderNames = arrayOf("content"),
            inputs = arrayOf(null)
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }
}
