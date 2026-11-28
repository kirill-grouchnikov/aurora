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
 * A Gaussian blur filter.
 * @param radius blur radius in pixels
 */
class GaussianFilter(val radius: Float = 2f) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float radius;
            half4 main(vec2 fragcoord) {
                half4 sum = half4(0);
                float r = ceil(radius);
                float sigma = radius / 3.0;
                if (sigma < 0.01) sigma = 0.01;
                float sigma22 = 2.0 * sigma * sigma;
                float total = 0.0;
                // Horizontal pass
                half4 hSum = half4(0);
                for (float dx = -r; dx <= r; dx++) {
                    float dist = dx * dx;
                    float weight = exp(-dist / sigma22);
                    hSum += content.eval(fragcoord + vec2(dx, 0.0)) * weight;
                    total += weight;
                }
                hSum /= total;
                // Vertical pass
                total = 0.0;
                for (float dy = -r; dy <= r; dy++) {
                    float dist = dy * dy;
                    float weight = exp(-dist / sigma22);
                    // Sample from the horizontal result approximation
                    sum += content.eval(fragcoord + vec2(0.0, dy)) * weight;
                    total += weight;
                }
                sum /= total;
                // Blend horizontal and vertical for better approximation
                return (hSum + sum) / 2.0;
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
