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

/**
 * A filter which creates an oil painting effect.
 * Replicates the JH-Labs OilFilter.
 *
 * @param range the neighborhood range (default 3)
 * @param levels the number of color levels (default 256)
 */
class OilFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int range;
            uniform int levels;
            half4 main(vec2 fragcoord) {
                int bins = min(levels, 20);
                if (bins < 1) bins = 1;
                half counts[20];
                half3 sums[20];
                for (int i = 0; i < 20; i++) {
                    counts[i] = 0.0;
                    sums[i] = half3(0.0);
                }
                int count = 0;
                for (int dy = -range; dy <= range; dy++) {
                    for (int dx = -range; dx <= range; dx++) {
                        half4 c = content.eval(fragcoord + vec2(float(dx), float(dy)));
                        int bin = int(c.r * float(bins));
                        if (bin >= 20) bin = 19;
                        counts[bin] += 1.0;
                        sums[bin] += c.rgb;
                        count++;
                    }
                }
                int maxBin = 0;
                half maxCount = 0.0;
                for (int i = 0; i < 20; i++) {
                    if (counts[i] > maxCount) {
                        maxCount = counts[i];
                        maxBin = i;
                    }
                }
                half3 rgb = sums[maxBin] / max(maxCount, 0.001);
                half4 orig = content.eval(fragcoord);
                return half4(rgb, orig.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun effectModifier(
        range: Int = 3,
        levels: Int = 256
    ): Modifier {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, range, levels)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }

    fun imageFilter(size: FloatPair, range: Int = 3, levels: Int = 256): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, range, levels)
        return ImageFilter.makeRuntimeShader(builder, "content", null)
    }

    fun configureUniforms(shaderBuilder: RuntimeShaderBuilder, range: Int = 3, levels: Int = 256) {
        shaderBuilder.uniform("range", range)
        shaderBuilder.uniform("levels", levels)
    }
}
