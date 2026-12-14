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

/**
 * A filter which creates a weave/interlaced effect.
 * Replicates the JH-Labs WeaveFilter.
 *
 * @param xWidth the horizontal thread width (default 16)
 * @param yWidth the vertical thread width (default 16)
 * @param xGap the horizontal gap between threads (default 6)
 * @param yGap the vertical gap between threads (default 6)
 * @param rows the number of rows (default 4)
 * @param cols the number of columns (default 4)
 * @param rgbX the horizontal thread color (default [Color] `0xffff8080`)
 * @param rgbY the vertical thread color (default [Color] `0xff8080ff`)
 * @param useImageColors true to use image colors (default true)
 * @param roundThreads true for rounded threads (default false)
 * @param shadeCrossings true to shade thread crossings (default true)
 */
object WeaveFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float xWidth;
            uniform float yWidth;
            uniform float xGap;
            uniform float yGap;
            uniform int rows;
            uniform int cols;
            uniform half4 rgbX;
            uniform half4 rgbY;
            uniform int useImageColors;
            uniform int roundThreads;
            uniform int shadeCrossings;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float xPeriod = xWidth + xGap;
                float yPeriod = yWidth + yGap;
                // WeaveFilter.java operates on integer pixel coordinates and truncates
                // the float offset when adding it to its integer x / y parameters.
                float x = floor(floor(fragcoord.x) + xWidth + xGap * 0.5);
                float y = floor(floor(fragcoord.y) + yWidth + yGap * 0.5);
                float nx = mod(x, xPeriod);
                float ny = mod(y, yPeriod);
                int cellX = int(x / xPeriod);
                int cellY = int(y / yPeriod);
                int matrixColumn = int(mod(float(cellX), float(cols)));
                int matrixRow = int(mod(float(cellY), float(rows)));
                // The Java default matrix is [0,1,0,1] / [1,0,1,0] in alternating rows.
                // For the default 4x4 dimensions, this parity value is that matrix entry.
                int over = int(mod(float(matrixColumn + matrixRow), 2.0));
                int overNextRow = int(mod(float(matrixColumn + int(mod(float(matrixRow + 1), float(rows)))), 2.0));
                int overNextColumn = int(mod(float(int(mod(float(matrixColumn + 1), float(cols))) + matrixRow), 2.0));
                bool inX = nx < xWidth;
                bool inY = ny < yWidth;

                float dX = roundThreads == 1 ? abs(xWidth * 0.5 - nx) / xWidth / 2.0 : 0.0;
                float dY = roundThreads == 1 ? abs(yWidth * 0.5 - ny) / yWidth / 2.0 : 0.0;
                float cX = shadeCrossings == 1
                    ? smoothstep(xWidth * 0.5, xWidth * 0.5 + xGap, abs(xWidth * 0.5 - nx))
                    : 0.0;
                float cY = shadeCrossings == 1
                    ? smoothstep(yWidth * 0.5, yWidth * 0.5 + yGap, abs(yWidth * 0.5 - ny))
                    : 0.0;

                half4 colorX = useImageColors == 1 ? c : rgbX;
                half4 colorY = useImageColors == 1 ? c : rgbY;
                half4 black = half4(0.0, 0.0, 0.0, 1.0);
                half4 result;
                if (inX && inY) {
                    result = over == 1 ? colorX : colorY;
                    float edgeShade = over == 1 ? 2.0 * dX : 2.0 * dY;
                    result = mix(result, black, edgeShade);
                } else if (inX) {
                    if (shadeCrossings == 1) {
                        if (over != overNextRow) {
                            if (over == 0) {
                                cY = 1.0 - cY;
                            }
                            cY *= 0.5;
                            colorX = mix(colorX, black, cY);
                        } else if (over == 0) {
                            colorX = mix(colorX, black, 0.5);
                        }
                    }
                    result = mix(colorX, black, 2.0 * dX);
                } else if (inY) {
                    if (shadeCrossings == 1) {
                        if (over != overNextColumn) {
                            if (over == 1) {
                                cX = 1.0 - cX;
                            }
                            cX *= 0.5;
                            colorY = mix(colorY, black, cX);
                        } else if (over == 1) {
                            colorY = mix(colorY, black, 0.5);
                        }
                    }
                    result = mix(colorY, black, 2.0 * dY);
                } else {
                    return half4(0.0, 0.0, 0.0, c.a);
                }

                return clamp(result, 0.0, 1.0);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun effectModifier(
        xWidth: Float = 16f,
        yWidth: Float = 16f,
        xGap: Float = 6f,
        yGap: Float = 6f,
        rows: Int = 4,
        cols: Int = 4,
        rgbX: Color = Color(0xFFFF8080),
        rgbY: Color = Color(0xFF8080FF),
        useImageColors: Boolean = true,
        roundThreads: Boolean = false,
        shadeCrossings: Boolean = true
    ): Modifier {
        val renderEffect: RenderEffect = imageFilter(
            size = FloatPair(0f, 0f),
            xWidth = xWidth,
            yWidth = yWidth,
            xGap = xGap,
            yGap = yGap,
            rows = rows,
            cols = cols,
            rgbX = rgbX,
            rgbY = rgbY,
            useImageColors = useImageColors,
            roundThreads = roundThreads,
            shadeCrossings = shadeCrossings
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }

    /**
     * Constructs an [ImageFilter] for the weave effect with the given parameters.
     *
     * @param size the content size (width, height) — accepted for API compatibility but not used
     *             by this filter
     */
    fun imageFilter(
        size: FloatPair,
        xWidth: Float = 16f,
        yWidth: Float = 16f,
        xGap: Float = 6f,
        yGap: Float = 6f,
        rows: Int = 4,
        cols: Int = 4,
        rgbX: Color = Color(0xFFFF8080),
        rgbY: Color = Color(0xFF8080FF),
        useImageColors: Boolean = true,
        roundThreads: Boolean = false,
        shadeCrossings: Boolean = true
    ): ImageFilter {
        val shaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(
            shaderBuilder,
            xWidth,
            yWidth,
            xGap,
            yGap,
            rows,
            cols,
            rgbX,
            rgbY,
            useImageColors,
            roundThreads,
            shadeCrossings
        )

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = shaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        xWidth: Float = 16f,
        yWidth: Float = 16f,
        xGap: Float = 6f,
        yGap: Float = 6f,
        rows: Int = 4,
        cols: Int = 4,
        rgbX: Color = Color(0xFFFF8080),
        rgbY: Color = Color(0xFF8080FF),
        useImageColors: Boolean = true,
        roundThreads: Boolean = false,
        shadeCrossings: Boolean = true
    ) {
        shaderBuilder.uniform("xWidth", xWidth)
        shaderBuilder.uniform("yWidth", yWidth)
        shaderBuilder.uniform("xGap", xGap)
        shaderBuilder.uniform("yGap", yGap)
        shaderBuilder.uniform("rows", rows.coerceAtLeast(1))
        shaderBuilder.uniform("cols", cols.coerceAtLeast(1))
        shaderBuilder.uniform("rgbX", rgbX.red, rgbX.green, rgbX.blue, rgbX.alpha)
        shaderBuilder.uniform("rgbY", rgbY.red, rgbY.green, rgbY.blue, rgbY.alpha)
        shaderBuilder.uniform("useImageColors", if (useImageColors) 1 else 0)
        shaderBuilder.uniform("roundThreads", if (roundThreads) 1 else 0)
        shaderBuilder.uniform("shadeCrossings", if (shadeCrossings) 1 else 0)
    }
}
