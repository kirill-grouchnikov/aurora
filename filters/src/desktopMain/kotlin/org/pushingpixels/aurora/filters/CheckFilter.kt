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
 * A filter which generates a checkered pattern overlay.
 * Replicates the JH-Labs CheckFilter.
 *
 * @param xScale the x scale of checks (default 8)
 * @param yScale the y scale of checks (default 8)
 * @param foreground the foreground check color as 0xRRGGBB (default white)
 * @param background the background check color as 0xRRGGBB (default black)
 * @param fuzziness the edge fuzziness (default 0)
 * @param angle the rotation angle in radians (default 0.0f)
 */
class CheckFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float xScale;
            uniform float yScale;
            uniform half3 foreground;
            uniform half3 background;
            uniform float fuzziness;
            uniform float angle;
            $NoiseFunc
            half4 main(vec2 fragcoord) {
                // Rotation matrix from angle
                float cosA = cos(angle);
                float sinA = sin(angle);
                float nx = cosA * fragcoord.x + sinA * fragcoord.y;
                float ny = -sinA * fragcoord.x + cosA * fragcoord.y;

                int x = int(nx / xScale);
                int y = int(ny / yScale);
                half3 check = (x + y) % 2 == 0 ? foreground : background;

                // Fuzziness: add noise at edges
                if (fuzziness > 0.0) {
                    float fx = fract(nx / xScale);
                    float fy = fract(ny / yScale);
                    float edgeX = min(fx, 1.0 - fx);
                    float edgeY = min(fy, 1.0 - fy);
                    float edge = min(edgeX, edgeY);
                    if (edge < fuzziness / xScale) {
                        float n = noise2(fragcoord * 0.1) * 2.0 - 1.0;
                        check = mix(check, mix(foreground, background, n), edge * xScale / fuzziness);
                    }
                }
                return half4(check, 1.0);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun effectModifier(
        xScale: Int = 8,
        yScale: Int = 8,
        foreground: Color = Color.White,
        background: Color = Color.Black,
        fuzziness: Int = 0,
        angle: Float = 0f
    ): Modifier {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, xScale, yScale, foreground, background, fuzziness, angle)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }

    fun imageFilter(
        size: FloatPair,
        xScale: Int = 8,
        yScale: Int = 8,
        foreground: Color = Color.White,
        background: Color = Color.Black,
        fuzziness: Int = 0,
        angle: Float = 0f
    ): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, xScale, yScale, foreground, background, fuzziness, angle)
        return ImageFilter.makeRuntimeShader(builder, "content", null)
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        xScale: Int = 8,
        yScale: Int = 8,
        foreground: Color = Color.White,
        background: Color = Color.Black,
        fuzziness: Int = 0,
        angle: Float = 0f
    ) {
        shaderBuilder.uniform("xScale", xScale.toFloat())
        shaderBuilder.uniform("yScale", yScale.toFloat())
        shaderBuilder.uniform("foreground", foreground.red, foreground.green, foreground.blue)
        shaderBuilder.uniform("background", background.red, background.green, background.blue)
        shaderBuilder.uniform("fuzziness", fuzziness.toFloat())
        shaderBuilder.uniform("angle", angle)
    }
}
