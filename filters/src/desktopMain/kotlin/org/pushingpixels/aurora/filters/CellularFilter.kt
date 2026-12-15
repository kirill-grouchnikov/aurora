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
import org.pushingpixels.aurora.filters.utility.makePassthroughShader

/**
 * A filter which produces an image with a cellular/Worley noise texture.
 * Replicates the JH-Labs CellularFilter (extends WholeImageFilter).
 *
 * Uses the same cellular noise evaluation pipeline as [CrystallizeFilter] and [PointillizeFilter],
 * with support for grid types, distance metrics, turbulence, and colormap-based coloring.
 *
 * @param scale the scale of the texture (default 32.0f)
 * @param stretch the stretch factor (default 1.0f)
 * @param angle the rotation angle in radians (default 0.0f)
 * @param amount the effect intensity (default 1.0f)
 * @param turbulence turbulence frequency for fractal noise; 1.0 means single evaluation (default 1.0f)
 * @param distancePower the distance metric power: 1=Manhattan, 2=Euclidean (default 2.0f)
 * @param gridType the grid type for cell point arrangement (default [GridType.Hexagonal])
 * @param randomness the randomness amount perturbing cell points (default 0.0f)
 * @param f1 coefficient for nearest cell distance (default 1.0f)
 * @param f2 coefficient for second-nearest cell distance (default 0.0f)
 * @param f3 coefficient for third-nearest cell distance (default 0.0f)
 * @param f4 coefficient for fourth-nearest cell distance (default 0.0f)
 * @param angleCoefficient angle coefficient for angular variation (default 0.0f)
 * @param gradientCoefficient gradient noise coefficient (default 0.0f)
 * @param colors optional colormap colors; when provided, the cellular value is mapped through the gradient
 */
class CellularFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader colormap;
            uniform float scale;
            uniform float stretch;
            uniform float angle;
            uniform float amount;
            uniform float turbulence;
            uniform float distancePower;
            uniform int gridType;
            uniform float randomness;
            uniform float f1;
            uniform float f2;
            uniform float f3;
            uniform float f4;
            uniform float angleCoefficient;
            uniform float gradientCoefficient;
            uniform int useColormap;
            $NoiseFunc
            $CellHashFunc
            $ComputeDistanceFunc
            $CheckCubeFunc
            $EvaluateFunc

            half4 main(vec2 fragcoord) {
                // Rotation matrix from angle
                float cosA = cos(angle);
                float sinA = sin(angle);
                float nx = cosA * fragcoord.x + sinA * fragcoord.y;
                float ny = -sinA * fragcoord.x + cosA * fragcoord.y;
                nx /= scale * stretch;
                ny /= scale;
                nx += 1000.0;
                ny += 1000.0;

                // Evaluate cellular noise (with turbulence if > 1.0)
                float f;
                if (turbulence <= 1.0) {
                    f = evaluate(nx, ny, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)[0][0];
                } else {
                    f = 0.0;
                    float freq = 1.0;
                    while (freq <= turbulence) {
                        f += evaluate(freq * nx, freq * ny, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)[0][0] / freq;
                        freq *= 2.0;
                    }
                }

                // Apply amount scaling
                f *= amount;
                f = clamp(f, 0.0, 1.0);

                half4 c = content.eval(fragcoord);
                half3 rgb;

                if (useColormap == 1) {
                    half4 colormapEval = colormap.eval(vec2(f * 256.0, 0.0));
                    rgb = colormapEval.rgb;
                    if (colormapEval.a != 0.0) {
                        rgb = rgb / colormapEval.a;
                    }
                } else {
                    rgb = half3(f);
                }

                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun effectModifier(
        scale: Float = 32f,
        stretch: Float = 1f,
        angle: Float = 0f,
        amount: Float = 1f,
        turbulence: Float = 1f,
        distancePower: Float = 2f,
        gridType: GridType = GridType.Hexagonal,
        randomness: Float = 0f,
        f1: Float = 1f,
        f2: Float = 0f,
        f3: Float = 0f,
        f4: Float = 0f,
        angleCoefficient: Float = 0f,
        gradientCoefficient: Float = 0f,
        colors: List<Color>
    ): Modifier {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(
            builder, scale, stretch, angle, amount, turbulence, distancePower, gridType, randomness,
            f1, f2, f3, f4, angleCoefficient, gradientCoefficient, colors
        )

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }

    fun imageFilter(
        size: FloatPair,
        scale: Float = 32f,
        stretch: Float = 1f,
        angle: Float = 0f,
        amount: Float = 1f,
        turbulence: Float = 1f,
        distancePower: Float = 2f,
        gridType: GridType = GridType.Hexagonal,
        randomness: Float = 0f,
        f1: Float = 1f,
        f2: Float = 0f,
        f3: Float = 0f,
        f4: Float = 0f,
        angleCoefficient: Float = 0f,
        gradientCoefficient: Float = 0f,
        colors: List<Color>
    ): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(
            builder, scale, stretch, angle, amount, turbulence, distancePower, gridType, randomness,
            f1, f2, f3, f4, angleCoefficient, gradientCoefficient, colors
        )
        return ImageFilter.makeRuntimeShader(builder, "content", null)
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        scale: Float = 32f,
        stretch: Float = 1f,
        angle: Float = 0f,
        amount: Float = 1f,
        turbulence: Float = 1f,
        distancePower: Float = 2f,
        gridType: GridType = GridType.Hexagonal,
        randomness: Float = 0f,
        f1: Float = 1f,
        f2: Float = 0f,
        f3: Float = 0f,
        f4: Float = 0f,
        angleCoefficient: Float = 0f,
        gradientCoefficient: Float = 0f,
        colors: List<Color>
    ) {
        shaderBuilder.uniform("scale", scale)
        shaderBuilder.uniform("stretch", stretch)
        shaderBuilder.uniform("angle", angle)
        shaderBuilder.uniform("amount", amount)
        shaderBuilder.uniform("turbulence", turbulence)
        shaderBuilder.uniform("distancePower", distancePower)
        shaderBuilder.uniform("gridType", gridType.ordinal)
        shaderBuilder.uniform("randomness", randomness)
        shaderBuilder.uniform("f1", f1)
        shaderBuilder.uniform("f2", f2)
        shaderBuilder.uniform("f3", f3)
        shaderBuilder.uniform("f4", f4)
        shaderBuilder.uniform("angleCoefficient", angleCoefficient)
        shaderBuilder.uniform("gradientCoefficient", gradientCoefficient)
        shaderBuilder.uniform("useColormap", if (colors.isNotEmpty()) 1 else 0)
        shaderBuilder.child(
            "colormap",
            if (colors.isNotEmpty()) makeMultiStopHorizontalGradientShader(colors) else makePassthroughShader()
        )
    }
}
