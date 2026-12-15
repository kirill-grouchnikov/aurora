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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.pushingpixels.aurora.filters.composite.FloatPair
import org.pushingpixels.aurora.filters.utility.createImageBitmapFromArgb

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/** A filter to apply independent Catmull-Rom curves to the red, green, and blue channels. */
object CurvesFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader curves;

            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half r = curves.eval(vec2(c.r * 256.0, 0.0)).r;
                half b = curves.eval(vec2(c.b * 256.0, 1.0)).r;
                half g = curves.eval(vec2(c.g * 256.0, 2.0)).r;
                return half4(r, g, b, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun renderEffect(redCurve: Curve, greenCurve: Curve, blueCurve: Curve): RenderEffect {
        val curvesShaderBuilder = makeShaderBuilder(redCurve, greenCurve, blueCurve)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = curvesShaderBuilder,
            shaderNames = arrayOf("content"),
            inputs = arrayOf(null)
        ).asComposeRenderEffect()
    }

    fun imageFilter(
        size: FloatPair,
        redCurve: Curve,
        greenCurve: Curve,
        blueCurve: Curve
    ): ImageFilter {
        val curvesShaderBuilder = makeShaderBuilder(redCurve, greenCurve, blueCurve)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = curvesShaderBuilder,
            shaderNames = arrayOf("content"),
            inputs = arrayOf(null)
        )
    }

    fun effectModifier(redCurve: Curve, greenCurve: Curve, blueCurve: Curve): Modifier {
        val curvesShaderBuilder = makeShaderBuilder(redCurve, greenCurve, blueCurve)
        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = curvesShaderBuilder,
            shaderNames = arrayOf("content"),
            inputs = arrayOf(null)
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }

    private fun makeShaderBuilder(
        redCurve: Curve,
        greenCurve: Curve,
        blueCurve: Curve
    ): RuntimeShaderBuilder {
        val curvesShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(curvesShaderBuilder, redCurve, greenCurve, blueCurve)
        return curvesShaderBuilder
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        redCurve: Curve,
        greenCurve: Curve,
        blueCurve: Curve
    ) {
        shaderBuilder.child(
            "curves",
            makeCurvesImageBitmap(redCurve, greenCurve, blueCurve).toSkiaShader()
        )
    }

    private fun makeCurvesImageBitmap(
        redCurve: Curve,
        greenCurve: Curve,
        blueCurve: Curve
    ): ImageBitmap {
        val argb = IntArray(256 * 3)
        redCurve.copyArgbPixelsTo(argb, 0)
        blueCurve.copyArgbPixelsTo(argb, 256)
        greenCurve.copyArgbPixelsTo(argb, 512)
        return createImageBitmapFromArgb(argb, 256, 3)
    }

    private fun ImageBitmap.toSkiaShader(): Shader {
        return Image.makeFromBitmap(asSkiaBitmap()).makeShader(
            tmx = FilterTileMode.CLAMP,
            tmy = FilterTileMode.CLAMP,
            sampling = SamplingMode.DEFAULT
        )
    }
}

/** A Catmull-Rom curve defined by its knots, including fixed endpoints at (0, 0) and (1, 1). */
class Curve {
    private var x = floatArrayOf(0.0f, 1.0f)
    private var y = floatArrayOf(0.0f, 1.0f)

    constructor()

    fun addKnot(kx: Float, ky: Float): Int {
        var pos = -1
        val numKnots = x.size
        val nx = FloatArray(numKnots + 1)
        val ny = FloatArray(numKnots + 1)
        var j = 0
        for (i in 0 until numKnots) {
            if (pos == -1 && x[i] > kx) {
                pos = j
                nx[j] = kx
                ny[j] = ky
                j++
            }
            nx[j] = x[i]
            ny[j] = y[i]
            j++
        }
        if (pos == -1) {
            pos = j
            nx[j] = kx
            ny[j] = ky
        }
        x = nx
        y = ny
        return pos
    }

    fun removeKnot(n: Int) {
        val numKnots = x.size
        if (numKnots <= 2) return
        val nx = FloatArray(numKnots - 1)
        val ny = FloatArray(numKnots - 1)
        var j = 0
        for (i in 0 until numKnots - 1) {
            if (i == n) j++
            nx[i] = x[j]
            ny[i] = y[j]
            j++
        }
        x = nx
        y = ny
    }

    private fun sortKnots() {
        val numKnots = x.size
        for (i in 1 until numKnots - 1) {
            for (j in 1 until i) {
                if (x[i] < x[j]) {
                    val tempX = x[i]
                    x[i] = x[j]
                    x[j] = tempX
                    val tempY = y[i]
                    y[i] = y[j]
                    y[j] = tempY
                }
            }
        }
    }

    private fun makeTable(): IntArray {
        val numKnots = x.size
        val nx = FloatArray(numKnots + 2)
        val ny = FloatArray(numKnots + 2)
        x.copyInto(nx, destinationOffset = 1)
        y.copyInto(ny, destinationOffset = 1)
        nx[0] = nx[1]
        ny[0] = ny[1]
        nx[numKnots + 1] = nx[numKnots]
        ny[numKnots + 1] = ny[numKnots]

        val table = IntArray(256)
        for (i in 0 until 1024) {
            val f = i / 1024.0f
            val tableX = (255.0f * spline(f, nx) + 0.5f).toInt().coerceIn(0, 255)
            val tableY = (255.0f * spline(f, ny) + 0.5f).toInt().coerceIn(0, 255)
            table[tableX] = tableY
        }
        return table
    }

    fun toImageBitmap(): ImageBitmap {
        val argb = IntArray(256)
        copyArgbPixelsTo(argb, 0)
        return createImageBitmapFromArgb(argb, 256, 1)
    }

    internal fun copyArgbPixelsTo(destination: IntArray, destinationOffset: Int) {
        val table = makeTable()
        for (index in table.indices) {
            val value = table[index].coerceIn(0, 255)
            destination[destinationOffset + index] =
                (0xFF shl 24) or (value shl 16) or (value shl 8) or value
        }
    }

    private fun spline(input: Float, knots: FloatArray): Float {
        val numKnots = knots.size
        val numSpans = numKnots - 3
        require(numSpans >= 1) { "Too few knots in spline" }

        val scaledInput = input.coerceIn(0.0f, 1.0f) * numSpans
        var span = scaledInput.toInt()
        if (span > numKnots - 4) span = numKnots - 4
        val t = scaledInput - span

        val k0 = knots[span]
        val k1 = knots[span + 1]
        val k2 = knots[span + 2]
        val k3 = knots[span + 3]

        val c3 = -0.5f * k0 + 1.5f * k1 - 1.5f * k2 + 0.5f * k3
        val c2 = 1.0f * k0 - 2.5f * k1 + 2.0f * k2 - 0.5f * k3
        val c1 = -0.5f * k0 + 0.5f * k2
        val c0 = k1
        return ((c3 * t + c2) * t + c1) * t + c0
    }
}
