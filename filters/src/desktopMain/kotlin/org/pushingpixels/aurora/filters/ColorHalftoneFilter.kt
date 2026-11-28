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
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair
import kotlin.math.PI

/**
 * A filter which produces a color halftone effect with CMYK-style screen angles.
 * Replicates the JH-Labs ColorHalftoneFilter.
 */
object ColorHalftoneFilter : Filter {
    const val DefaultDotRadius = 2.0f
    val DefaultCyanAngle = 108.0f * PI.toFloat() / 180.0f
    val DefaultMagentaAngle = 162.0f * PI.toFloat() / 180.0f
    val DefaultYellowAngle = 90.0f * PI.toFloat() / 180.0f

    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float dotRadius;
            uniform float cyanAngle;
            uniform float magentaAngle;
            uniform float yellowAngle;
            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float gridSize = dotRadius * 2.0 * 1.414;
                float halfGrid = gridSize * 0.5;
                float angles[3];
                angles[0] = cyanAngle;
                angles[1] = magentaAngle;
                angles[2] = yellowAngle;
                half3 result = half3(1.0);
                for (int channel = 0; channel < 3; channel++) {
                    float angle = angles[channel];
                    float cos = cos(angle);
                    float sin = sin(angle);
                    // Transform to halftone screen space
                    float tx = fragcoord.x * cos + fragcoord.y * sin;
                    float ty = -fragcoord.x * sin + fragcoord.y * cos;
                    // Find nearest grid point
                    tx = tx - mod(tx - halfGrid, gridSize) + halfGrid;
                    ty = ty - mod(ty - halfGrid, gridSize) + halfGrid;
                    // Transform back to image space
                    float nx = tx * cos - ty * sin;
                    float ny = tx * sin + ty * cos;
                    float dx = fragcoord.x - nx;
                    float dy = fragcoord.y - ny;
                    float dist = sqrt(dx * dx + dy * dy);
                    // Get channel value
                    float val = c.rgb[channel];
                    float l = (1.0 - val * val) * halfGrid * 1.414;
                    float f = 1.0 - smoothstep(dist, dist + 1.0, l);
                    result[channel] = f;
                }
                return half4(result, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun renderEffect(
        dotRadius: Float = DefaultDotRadius,
        cyanAngle: Float = DefaultCyanAngle,
        magentaAngle: Float = DefaultMagentaAngle,
        yellowAngle: Float = DefaultYellowAngle
    ): RenderEffect {
        val colorHalftoneShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(colorHalftoneShaderBuilder, dotRadius, cyanAngle, magentaAngle, yellowAngle)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = colorHalftoneShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()
    }

    /**
     * Constructs an [ImageFilter] for the color halftone effect with the given parameters.
     *
     * @param size the content size (width, height) — accepted for API compatibility but not used
     *             by this filter
     */
    fun imageFilter(
        size: FloatPair,
        dotRadius: Float = DefaultDotRadius,
        cyanAngle: Float = DefaultCyanAngle,
        magentaAngle: Float = DefaultMagentaAngle,
        yellowAngle: Float = DefaultYellowAngle
    ): ImageFilter {
        val colorHalftoneShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(colorHalftoneShaderBuilder, dotRadius, cyanAngle, magentaAngle, yellowAngle)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = colorHalftoneShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(
        dotRadius: Float = DefaultDotRadius,
        cyanAngle: Float = DefaultCyanAngle,
        magentaAngle: Float = DefaultMagentaAngle,
        yellowAngle: Float = DefaultYellowAngle
    ): Modifier {
        val colorHalftoneShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(colorHalftoneShaderBuilder, dotRadius, cyanAngle, magentaAngle, yellowAngle)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = colorHalftoneShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        dotRadius: Float = DefaultDotRadius,
        cyanAngle: Float = DefaultCyanAngle,
        magentaAngle: Float = DefaultMagentaAngle,
        yellowAngle: Float = DefaultYellowAngle) {

        shaderBuilder.uniform("dotRadius", dotRadius)
        shaderBuilder.uniform("cyanAngle", cyanAngle)
        shaderBuilder.uniform("magentaAngle", magentaAngle)
        shaderBuilder.uniform("yellowAngle", yellowAngle)
    }
}
