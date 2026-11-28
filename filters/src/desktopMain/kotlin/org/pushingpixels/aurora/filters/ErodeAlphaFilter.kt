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

 * An alpha erosion filter — erodes the alpha channel.
 * @param radius neighborhood radius
 */
class ErodeAlphaFilter(val radius: Int = 1) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int radius;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                half minA = c.a;
                for (int dy = -radius; dy <= radius; dy++) {
                    for (int dx = -radius; dx <= radius; dx++) {
                        half a = content.eval(fragcoord + vec2(float(dx), float(dy))).a;
                        if (a < minA) minA = a;
                    }
                }
                return half4(c.rgb, minA);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
