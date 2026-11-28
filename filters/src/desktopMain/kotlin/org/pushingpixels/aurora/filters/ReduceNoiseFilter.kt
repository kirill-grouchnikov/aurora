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

import org.intellij.lang.annotations.Language
import org.jetbrains.skia.RuntimeEffect

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * A noise reduction filter using bilateral-like smoothing.
 * @param radius neighborhood radius
 * @param sigma color similarity threshold
 */
class ReduceNoiseFilter(
    val radius: Int = 2,
    val sigma: Float = 0.1f
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int radius;
            uniform float sigma;
            half4 main(vec2 fragcoord) {
                half4 center = content.eval(fragcoord);
                half4 sum = half4(0);
                float weightSum = 0.0;
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        half4 c = content.eval(fragcoord + vec2(float(dx), float(dy)));
                        float colorDist = length(c.rgb - center.rgb);
                        float weight = exp(-colorDist * colorDist / (2.0 * sigma * sigma));
                        sum += c * weight;
                        weightSum += weight;
                    }
                }
                return sum / weightSum;
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
