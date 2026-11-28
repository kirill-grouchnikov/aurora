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

 * A median filter for noise reduction.
 * Approximates median using sorted neighborhood values.
 * @param radius neighborhood radius (use 1 for 3x3)
 */
class MedianFilter(val radius: Int = 1) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int radius;
            half4 main(vec2 fragcoord) {
                // For a 3x3 kernel, collect 9 values and approximate median
                // by averaging the middle values after sorting
                half vals[9];
                int idx = 0;
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        half4 c = content.eval(fragcoord + vec2(float(dx), float(dy)));
                        vals[idx++] = length(c.rgb);
                    }
                }
                // Simple bubble sort for 9 elements
                for (int i = 0; i < 8; i++) {
                    for (int j = 0; j < 8 - i; j++) {
                        if (vals[j] > vals[j+1]) {
                            half tmp = vals[j];
                            vals[j] = vals[j+1];
                            vals[j+1] = tmp;
                        }
                    }
                }
                half median = vals[4]; // middle value
                half4 center = content.eval(fragcoord);
                half centerBright = length(center.rgb);
                if (centerBright > 0.001) {
                    half3 rgb = center.rgb * (median / centerBright);
                    return half4(rgb, center.a);
                }
                return center;
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
