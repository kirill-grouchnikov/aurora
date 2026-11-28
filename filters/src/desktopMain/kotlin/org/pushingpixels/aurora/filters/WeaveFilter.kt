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
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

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
 * @param rgbX the horizontal thread color as 0xRRGGBB (default 0xffff8080)
 * @param rgbY the vertical thread color as 0xRRGGBB (default 0xff8080ff)
 * @param useImageColors true to use image colors (default true)
 * @param roundThreads true for rounded threads (default false)
 * @param shadeCrossings true to shade thread crossings (default true)
 */
class WeaveFilter : Filter {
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
            uniform half3 rgbX;
            uniform half3 rgbY;
            uniform int useImageColors;
            uniform int roundThreads;
            uniform int shadeCrossings;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                // Horizontal threads
                float xPhase = fract(fragcoord.x / (xWidth + xGap));
                float yPhase = fract(fragcoord.y / (yWidth + yGap));
                int isXThread = (xPhase < xWidth / (xWidth + xGap)) ? 1 : 0;
                int isYThread = (yPhase < yWidth / (yWidth + yGap)) ? 1 : 0;

                // Determine weave pattern
                int cellX = int(fragcoord.x / (xWidth + xGap));
                int cellY = int(fragcoord.y / (yWidth + yGap));
                int over = ((cellX + cellY) % 2 == 0) ? 1 : 0;

                half3 rgb = c.rgb;
                if (isXThread == 1 && isYThread == 1) {
                    // Crossing point
                    if (shadeCrossings == 1) {
                        rgb *= 0.8;
                    }
                } else if (isXThread == 1) {
                    if (useImageColors == 0) {
                        rgb = mix(rgb, rgbX, 0.3);
                    }
                } else if (isYThread == 1) {
                    if (useImageColors == 0) {
                        rgb = mix(rgb, rgbY, 0.3);
                    }
                }

                // Round thread edges
                if (roundThreads == 1) {
                    float edgeX = min(xPhase, 1.0 - xPhase) * (xWidth + xGap);
                    float edgeY = min(yPhase, 1.0 - yPhase) * (yWidth + yGap);
                    float roundFactor = smoothstep(0.0, 0.5, min(edgeX, edgeY));
                    rgb = mix(c.rgb, rgb, roundFactor);
                }

                rgb = clamp(rgb, 0.0, 1.0);
                return half4(rgb, c.a);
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
        return Modifier.drawWithCache {
            val builder = RuntimeShaderBuilder(effect)
            builder.uniform("xWidth", xWidth)
            builder.uniform("yWidth", yWidth)
            builder.uniform("xGap", xGap)
            builder.uniform("yGap", yGap)
            builder.uniform("rows", rows)
            builder.uniform("cols", cols)
            builder.uniform("rgbX", rgbX.red, rgbX.green, rgbX.blue)
            builder.uniform("rgbY", rgbY.red, rgbY.green, rgbY.blue)
            builder.uniform("useImageColors", if (useImageColors) 1 else 0)
            builder.uniform("roundThreads", if (roundThreads) 1 else 0)
            builder.uniform("shadeCrossings", if (shadeCrossings) 1 else 0)
            val shader = builder.makeShader()
            val shaderBrush = ShaderBrush(shader.asComposeShader())
            onDrawBehind {
                drawRect(brush = shaderBrush)
            }
        }
    }
}
