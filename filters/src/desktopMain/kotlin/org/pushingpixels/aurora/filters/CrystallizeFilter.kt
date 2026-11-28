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

/**
 * Grid type for cellular noise in [CrystallizeFilter].
 * Determines the arrangement of sample points within each grid cell.
 */
enum class GridType {
    /** Fully random point placement (Poisson-like distribution). */
    Random,
    /** Single point at the center of each square cell. */
    Square,
    /** Single point in a hexagonal lattice pattern. */
    Hexagonal,
    /** Two points per cell forming an octagonal pattern. */
    Octagonal,
    /** Two points per cell forming a triangular pattern. */
    Triangular
}

/**
 * A filter which creates a crystallize/faceted effect.
 * Replicates the JH-Labs CrystallizeFilter (extends CellularFilter).
 *
 * Inherits CellularFilter parameters: scale, stretch, angle, randomness, gridType,
 * distancePower, gradientCoefficient, angleCoefficient, coefficients (F1-F4), turbulence, amount.
 *
 * @param scale the scale of the cells (default 16, matching original CrystallizeFilter constructor)
 * @param stretch the stretch factor (default 1.0f)
 * @param angle the rotation angle in radians (default 0.0f)
 * @param randomness the randomness amount perturbing cell points (default 0.0f)
 * @param gridType the grid type for cell point arrangement (default [GridType.Hexagonal])
 * @param distancePower the distance metric power: 1=Manhattan, 2=Euclidean (default 2.0f)
 * @param gradientCoefficient gradient noise coefficient (default 0.0f)
 * @param angleCoefficient angle coefficient for angular variation (default 0.0f)
 * @param f1 coefficient for nearest cell distance (default 1.0f)
 * @param f2 coefficient for second-nearest cell distance (default 0.0f)
 * @param f3 coefficient for third-nearest cell distance (default 0.0f)
 * @param f4 coefficient for fourth-nearest cell distance (default 0.0f)
 * @param turbulence turbulence frequency for fractal noise (default 1.0f)
 * @param amount the effect intensity (default 1.0f)
 * @param edgeThickness the edge line thickness (default 0.4f)
 * @param fadeEdges true to fade edges by blending adjacent cells (default false)
 * @param edgeColor the edge color (default black)
 */
object CrystallizeFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float scale;
            uniform float stretch;
            uniform float angle;
            uniform float randomness;
            uniform int gridType;
            uniform float distancePower;
            uniform float gradientCoefficient;
            uniform float angleCoefficient;
            uniform float f1;
            uniform float f2;
            uniform float f3;
            uniform float f4;
            uniform float turbulence;
            uniform float amount;
            uniform float edgeThickness;
            uniform int fadeEdges;
            uniform half3 edgeColor;
            uniform vec2 contentSize;

            $NoiseFunc
            $CellHashFunc
            $ComputeDistanceFunc
            $CheckCubeFunc
            $EvaluateFunc

            half4 main(vec2 fragcoord) {
                float cosA = cos(angle);
                float sinA = sin(angle);
                float nx = cosA * fragcoord.x + sinA * fragcoord.y;
                float ny = -sinA * fragcoord.x + cosA * fragcoord.y;
                nx /= scale;
                ny /= scale * stretch;
                nx += 1000.0;
                ny += 1000.0;

                mat3 result = evaluate(nx, ny, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
                float r0d = result[1][0];
                float r1d = result[2][0];
                float r0x = result[0][1];
                float r0y = result[1][1];
                float r1x = result[2][1];
                float r1y = result[0][2];
                float r2x = result[1][2];
                float r2y = result[2][2];

                float srcX = (r0x - 1000.0) * scale;
                float srcY = (r0y - 1000.0) * scale;
                vec2 srcCoord = clamp(vec2(srcX, srcY), vec2(1.0), contentSize - 1.0);
                half4 cellColor = content.eval(srcCoord);
                
                float edgeF = (r1d - r0d) / edgeThickness;
                float edge = smoothstep(0.0, edgeThickness, edgeF);
                
                if (fadeEdges == 1) {
                    float srcX2 = (r1x - 1000.0) * scale;
                    float srcY2 = (r1y - 1000.0) * scale;
                    vec2 srcCoord2 = clamp(vec2(srcX2, srcY2), vec2(1.0), contentSize - 1.0);
                    half4 cellColor2 = content.eval(srcCoord2);
                    half3 blended = mix(cellColor2.rgb, cellColor.rgb, 0.5);
                    half3 rgb = mix(blended, cellColor.rgb, edge);
                    return half4(rgb, cellColor.a);
                } else {
                    half3 rgb = mix(edgeColor, cellColor.rgb, edge);
                    return half4(rgb, cellColor.a);
                }
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        scale: Float = 16f,
        stretch: Float = 1f,
        angle: Float = 0f,
        randomness: Float = 0f,
        gridType: GridType = GridType.Hexagonal,
        distancePower: Float = 2f,
        gradientCoefficient: Float = 0f,
        angleCoefficient: Float = 0f,
        f1: Float = 1f,
        f2: Float = 0f,
        f3: Float = 0f,
        f4: Float = 0f,
        turbulence: Float = 1f,
        amount: Float = 1f,
        edgeThickness: Float = 0.4f,
        fadeEdges: Boolean = false,
        edgeColor: Color = Color.Black
    ): ImageFilter {
        val crystallizeShaderBuilder = RuntimeShaderBuilder(this@CrystallizeFilter.effect)

        crystallizeShaderBuilder.uniform("scale", scale)
        crystallizeShaderBuilder.uniform("stretch", stretch)
        crystallizeShaderBuilder.uniform("angle", angle)
        crystallizeShaderBuilder.uniform("randomness", randomness)
        crystallizeShaderBuilder.uniform("gridType", gridType.ordinal)
        crystallizeShaderBuilder.uniform("distancePower", distancePower)
        crystallizeShaderBuilder.uniform("gradientCoefficient", gradientCoefficient)
        crystallizeShaderBuilder.uniform("angleCoefficient", angleCoefficient)
        crystallizeShaderBuilder.uniform("f1", f1)
        crystallizeShaderBuilder.uniform("f2", f2)
        crystallizeShaderBuilder.uniform("f3", f3)
        crystallizeShaderBuilder.uniform("f4", f4)
        crystallizeShaderBuilder.uniform("turbulence", turbulence)
        crystallizeShaderBuilder.uniform("amount", amount)
        crystallizeShaderBuilder.uniform("edgeThickness", edgeThickness)
        crystallizeShaderBuilder.uniform("fadeEdges", if (fadeEdges) 1 else 0)
        crystallizeShaderBuilder.uniform(
            "edgeColor", edgeColor.red, edgeColor.green, edgeColor.blue
        )
        crystallizeShaderBuilder.uniform(
            "contentSize", size.first, size.second
        )

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = crystallizeShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        scale: Float = 16f,
        stretch: Float = 1f,
        angle: Float = 0f,
        randomness: Float = 0f,
        gridType: GridType = GridType.Hexagonal,
        distancePower: Float = 2f,
        gradientCoefficient: Float = 0f,
        angleCoefficient: Float = 0f,
        f1: Float = 1f,
        f2: Float = 0f,
        f3: Float = 0f,
        f4: Float = 0f,
        turbulence: Float = 1f,
        amount: Float = 1f,
        edgeThickness: Float = 0.4f,
        fadeEdges: Boolean = false,
        edgeColor: Color = Color.Black
    ): Modifier {
        var contentSize by remember { mutableStateOf<Pair<Float, Float>?>(null) }

        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize = Pair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize ?: return@graphicsLayer
            val crystallizeShaderBuilder = RuntimeShaderBuilder(this@CrystallizeFilter.effect)

            crystallizeShaderBuilder.uniform("scale", scale)
            crystallizeShaderBuilder.uniform("stretch", stretch)
            crystallizeShaderBuilder.uniform("angle", angle)
            crystallizeShaderBuilder.uniform("randomness", randomness)
            crystallizeShaderBuilder.uniform("gridType", gridType.ordinal)
            crystallizeShaderBuilder.uniform("distancePower", distancePower)
            crystallizeShaderBuilder.uniform("gradientCoefficient", gradientCoefficient)
            crystallizeShaderBuilder.uniform("angleCoefficient", angleCoefficient)
            crystallizeShaderBuilder.uniform("f1", f1)
            crystallizeShaderBuilder.uniform("f2", f2)
            crystallizeShaderBuilder.uniform("f3", f3)
            crystallizeShaderBuilder.uniform("f4", f4)
            crystallizeShaderBuilder.uniform("turbulence", turbulence)
            crystallizeShaderBuilder.uniform("amount", amount)
            crystallizeShaderBuilder.uniform("edgeThickness", edgeThickness)
            crystallizeShaderBuilder.uniform("fadeEdges", if (fadeEdges) 1 else 0)
            crystallizeShaderBuilder.uniform(
                "edgeColor", edgeColor.red, edgeColor.green, edgeColor.blue
            )
            crystallizeShaderBuilder.uniform(
                "contentSize", size.first, size.second
            )

            renderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = crystallizeShaderBuilder,
                shaderName = "content",
                input = null
            ).asComposeRenderEffect()
            clip = true
        }
    }
}
