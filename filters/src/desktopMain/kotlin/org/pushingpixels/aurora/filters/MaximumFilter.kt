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

 * A maximum filter — replaces each pixel with the maximum value in its neighborhood.
 * @param radius neighborhood radius
 */
class MaximumFilter(val radius: Int = 1) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int radius;
            half4 main(vec2 fragcoord) {
                half3 maxVal = content.eval(fragcoord).rgb;
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        half3 c = content.eval(fragcoord + vec2(float(dx), float(dy))).rgb;
                        maxVal = max(maxVal, c);
                    }
                }
                half4 orig = content.eval(fragcoord);
                return half4(maxVal, orig.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
