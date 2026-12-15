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
 * A filter which performs ordered dithering on an image.
 *
 * Replicates the JH-Labs DitherFilter API:
 * @param matrix the 4x4 dither matrix (row-major), default is the ordered 4x4 dither pattern
 * @param levels the number of dither levels (default 6)
 * @param colorDither whether to dither color channels independently (default true);
 *   when false, converts to luminance before dithering
 */
object DitherFilter : Filter {
    /**
     * 4x4 ordered dither matrix (matching JH-Labs ditherOrdered4x4Matrix).
     */
    val Ordered4X4 = floatArrayOf(
        0f, 8f, 2f, 10f,
        12f, 4f, 14f, 6f,
        3f, 11f, 1f, 9f,
        15f, 7f, 13f, 5f
    )

    /**
     * 4x4 magic square dither matrix (matching JH-Labs ditherMagic4x4Matrix).
     */
    val Magic4X4 = floatArrayOf(
        0f, 14f, 3f, 13f,
        11f, 5f, 8f, 6f,
        12f, 2f, 15f, 1f,
        7f, 9f, 4f, 10f
    )

    /**
     * 4x4 lines dither matrix (matching JH-Labs ditherLines4x4Matrix).
     */
    val Lines4X4 = floatArrayOf(
        0f, 1f, 2f, 3f,
        4f, 5f, 6f, 7f,
        8f, 9f, 10f, 11f,
        12f, 13f, 14f, 15f
    )

    /**
     * Default 4x4 dither matrix (alias for [Magic4X4]).
     */
    val DefaultMatrix = Magic4X4

    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float matrix[16];
            uniform int levels;
            uniform int colorDither;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                int col = int(mod(fragcoord.x, 4.0));
                int row = int(mod(fragcoord.y, 4.0));
                // Unroll dynamic indexing: use constant indices into the matrix uniform
                int v;
                if (row == 0) {
                    if (col == 0) v = int(matrix[0]);
                    else if (col == 1) v = int(matrix[1]);
                    else if (col == 2) v = int(matrix[2]);
                    else v = int(matrix[3]);
                } else if (row == 1) {
                    if (col == 0) v = int(matrix[4]);
                    else if (col == 1) v = int(matrix[5]);
                    else if (col == 2) v = int(matrix[6]);
                    else v = int(matrix[7]);
                } else if (row == 2) {
                    if (col == 0) v = int(matrix[8]);
                    else if (col == 1) v = int(matrix[9]);
                    else if (col == 2) v = int(matrix[10]);
                    else v = int(matrix[11]);
                } else {
                    if (col == 0) v = int(matrix[12]);
                    else if (col == 1) v = int(matrix[13]);
                    else if (col == 2) v = int(matrix[14]);
                    else v = int(matrix[15]);
                }
                half3 val;
                if (colorDither == 0) {
                    half lum = dot(c.rgb, half3(0.299, 0.587, 0.114));
                    val = half3(lum);
                } else {
                    val = c.rgb;
                }
                half3 result;
                for (int i = 0; i < 3; i++) {
                    float divVal = floor((float(levels) - 1.0) * val[i]);
                    float modVal = floor(val[i] * 17.0);
                    result[i] = (modVal > float(v) ? divVal + 1.0 : divVal) / (float(levels) - 1.0);
                }
                return half4(result, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun renderEffect(
        matrix: FloatArray = DefaultMatrix,
        levels: Int = 6,
        colorDither: Boolean = true
    ): RenderEffect {
        val ditherShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(ditherShaderBuilder, matrix, levels, colorDither)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = ditherShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()
    }

    fun imageFilter(
        size: FloatPair,
        matrix: FloatArray = DefaultMatrix,
        levels: Int = 6,
        colorDither: Boolean = true
    ): ImageFilter {
        val ditherShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(ditherShaderBuilder, matrix, levels, colorDither)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = ditherShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    fun effectModifier(
        matrix: FloatArray = DefaultMatrix,
        levels: Int = 6,
        colorDither: Boolean = true
    ): Modifier {
        val ditherShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(ditherShaderBuilder, matrix, levels, colorDither)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = ditherShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        matrix: FloatArray = DefaultMatrix,
        levels: Int = 6,
        colorDither: Boolean = true
    ) {
        shaderBuilder.uniform("matrix", matrix)
        shaderBuilder.uniform("levels", levels)
        shaderBuilder.uniform("colorDither", if (colorDither) 1 else 0)
    }
}
