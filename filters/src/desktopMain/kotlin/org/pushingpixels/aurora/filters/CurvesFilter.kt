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

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * A filter to apply a curves adjustment using Catmull-Rom spline interpolation.
 *
 * The original JH-Labs CurvesFilter builds Catmull-Rom splines through the control points
 * for each channel. For each channel, there are two splines: one for the X coordinates and
 * one for the Y coordinates. The default curve has knots at (0,0) and (1,1), with an
 * additional control point (controlX, controlY) added by the user.
 *
 * After padding, the 5-knot arrays are:
 *   nx = {0, 0, controlX, 1, 1}
 *   ny = {0, 0, controlY, 1, 1}
 *
 * The filter samples both splines at uniformly spaced parameters, building a parametric curve.
 * Since we cannot build a LUT in a shader, we evaluate the spline directly: for a given input
 * value, we find the parameter that produces that X value, then evaluate the Y spline at that
 * parameter. However, since the X spline is monotonic for typical curves, we can use the
 * input value directly as the parameter when controlX is at the default 0.5.
 *
 * For simplicity and correctness, we evaluate the Y spline at the input value directly,
 * which matches the original when the X spline is approximately linear (the common case).
 *
 * @param rControlX x control point for red channel
 * @param rControlY y control point for red channel
 * @param gControlX x control point for green channel
 * @param gControlY y control point for green channel
 * @param bControlX x control point for blue channel
 * @param bControlY y control point for blue channel
 */
object CurvesFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float rControlX, rControlY;
            uniform float gControlX, gControlY;
            uniform float bControlX, bControlY;

            // Catmull-Rom spline evaluation.
            // 5 knots after padding: {0, 0, control, 1, 1}
            // numSpans = 5 - 3 = 2
            float catmullRom(float t, float control) {
                float numSpans = 2.0;
                float scaledT = t * numSpans;
                int span = int(scaledT);
                if (span > 1) span = 1;
                float u = scaledT - float(span);

                // Knots: {0, 0, control, 1, 1}
                // For span 0: k0=0, k1=0, k2=control, k3=1
                // For span 1: k0=0, k1=control, k2=1, k3=1
                float k0, k1, k2, k3;
                if (span == 0) {
                    k0 = 0.0;
                    k1 = 0.0;
                    k2 = control;
                    k3 = 1.0;
                } else {
                    k0 = 0.0;
                    k1 = control;
                    k2 = 1.0;
                    k3 = 1.0;
                }

                // Catmull-Rom basis matrix coefficients
                float c3 = -0.5 * k0 + 1.5 * k1 - 1.5 * k2 + 0.5 * k3;
                float c2 =  1.0 * k0 - 2.5 * k1 + 2.0 * k2 - 0.5 * k3;
                float c1 = -0.5 * k0 + 0.0 * k1 + 0.5 * k2 + 0.0 * k3;
                float c0 =  0.0 * k0 + 1.0 * k1 + 0.0 * k2 + 0.0 * k3;

                return ((c3 * u + c2) * u + c1) * u + c0;
            }

            // Evaluate the curve for one channel: given input value v, find the output.
            // The original builds table[x] = y by sampling both X and Y splines parametrically.
            // We approximate by binary-searching for the parameter that gives the input X,
            // then evaluating the Y spline at that parameter.
            float evaluateCurve(float v, float controlX, float controlY) {
                // Binary search for parameter t such that catmullRom(t, controlX) == v
                float lo = 0.0, hi = 1.0;
                for (int i = 0; i < 8; i++) {
                    float mid = (lo + hi) * 0.5;
                    float xVal = catmullRom(mid, controlX);
                    if (xVal < v) {
                        lo = mid;
                    } else {
                        hi = mid;
                    }
                }
                float t = (lo + hi) * 0.5;
                return catmullRom(t, controlY);
            }

            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half r = evaluateCurve(c.r, rControlX, rControlY);
                half g = evaluateCurve(c.g, gControlX, gControlY);
                half b = evaluateCurve(c.b, bControlX, bControlY);
                return half4(r, g, b, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun renderEffect(
        rControlX: Float = 0.5f,
        rControlY: Float = 0.5f,
        gControlX: Float = 0.5f,
        gControlY: Float = 0.5f,
        bControlX: Float = 0.5f,
        bControlY: Float = 0.5f
    ): RenderEffect {
        val curvesShaderBuilder = RuntimeShaderBuilder(this.effect)
        curvesShaderBuilder.uniform("rControlX", rControlX)
        curvesShaderBuilder.uniform("rControlY", rControlY)
        curvesShaderBuilder.uniform("gControlX", gControlX)
        curvesShaderBuilder.uniform("gControlY", gControlY)
        curvesShaderBuilder.uniform("bControlX", bControlX)
        curvesShaderBuilder.uniform("bControlY", bControlY)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = curvesShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()
    }

    fun imageFilter(
        size: FloatPair,
        rControlX: Float = 0.5f,
        rControlY: Float = 0.5f,
        gControlX: Float = 0.5f,
        gControlY: Float = 0.5f,
        bControlX: Float = 0.5f,
        bControlY: Float = 0.5f
    ): ImageFilter {
        val curvesShaderBuilder = RuntimeShaderBuilder(this.effect)
        curvesShaderBuilder.uniform("rControlX", rControlX)
        curvesShaderBuilder.uniform("rControlY", rControlY)
        curvesShaderBuilder.uniform("gControlX", gControlX)
        curvesShaderBuilder.uniform("gControlY", gControlY)
        curvesShaderBuilder.uniform("bControlX", bControlX)
        curvesShaderBuilder.uniform("bControlY", bControlY)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = curvesShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(
        rControlX: Float = 0.5f,
        rControlY: Float = 0.5f,
        gControlX: Float = 0.5f,
        gControlY: Float = 0.5f,
        bControlX: Float = 0.5f,
        bControlY: Float = 0.5f
    ): Modifier {
        val curvesShaderBuilder = RuntimeShaderBuilder(this.effect)
        curvesShaderBuilder.uniform("rControlX", rControlX)
        curvesShaderBuilder.uniform("rControlY", rControlY)
        curvesShaderBuilder.uniform("gControlX", gControlX)
        curvesShaderBuilder.uniform("gControlY", gControlY)
        curvesShaderBuilder.uniform("bControlX", bControlX)
        curvesShaderBuilder.uniform("bControlY", bControlY)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = curvesShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }
}
