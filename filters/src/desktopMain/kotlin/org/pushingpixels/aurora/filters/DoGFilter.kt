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
 * A Difference of Gaussians filter for feature enhancement.
 * @param sigma1 first Gaussian sigma
 * @param sigma2 second Gaussian sigma
 */
class DoGFilter(
    val sigma1: Float = 1f,
    val sigma2: Float = 2f
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float sigma1;
            uniform float sigma2;
            
            half gaussianBlur(vec2 coord, float sigma) {
                float r = ceil(sigma * 3.0);
                half sum = 0.0;
                float total = 0.0;
                for (float dx = -r; dx <= r; dx++) {
                    for (float dy = -r; dy <= r; dy++) {
                        float dist2 = dx*dx + dy*dy;
                        float weight = exp(-dist2 / (2.0 * sigma * sigma));
                        sum += content.eval(coord + vec2(dx, dy)).r * weight;
                        total += weight;
                    }
                }
                return sum / total;
            }
            
            half4 main(vec2 fragcoord) {
                half g1 = gaussianBlur(fragcoord, sigma1);
                half g2 = gaussianBlur(fragcoord, sigma2);
                half dog = abs(g1 - g2) * 2.0;
                dog = clamp(dog, 0.0, 1.0);
                half4 c = content.eval(fragcoord);
                return half4(dog, dog, dog, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
