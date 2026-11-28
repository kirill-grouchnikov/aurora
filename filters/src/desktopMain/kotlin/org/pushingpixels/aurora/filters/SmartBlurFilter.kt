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
 * A filter which performs a "smart blur" — blurs smooth parts while preserving edges.
 * Replicates the JH-Labs SmartBlurFilter.
 *
 * @param hRadius horizontal blur radius (default 5)
 * @param vRadius vertical blur radius (default 5)
 * @param threshold difference threshold below which to blur (default 10)
 */
class SmartBlurFilter(
    val hRadius: Int = 5,
    val vRadius: Int = 5,
    val threshold: Int = 10
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int hRadius;
            uniform int vRadius;
            uniform float threshold;
            half4 main(vec2 fragcoord) {
                half4 center = content.eval(fragcoord);
                half4 sum = half4(0);
                int count = 0;
                for (int dy = -vRadius; dy <= vRadius; dy++) {
                    for (int dx = -hRadius; dx <= hRadius; dx++) {
                        half4 neighbor = content.eval(fragcoord + vec2(float(dx), float(dy)));
                        // Only include neighbors within the threshold (edge preservation)
                        if (length((center.rgb - neighbor.rgb) * 255.0) < threshold) {
                            sum += neighbor;
                            count++;
                        }
                    }
                }
                if (count > 0) {
                    return sum / float(count);
                }
                return center;
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
