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

 * A filter which performs a box blur on an image.
 * Replicates the JH-Labs BoxBlurFilter.
 * @param hRadius horizontal radius of blur
 * @param vRadius vertical radius of blur
 * @param iterations number of iterations (default 1)
 */
class BoxBlurFilter(
    val hRadius: Float = 3f,
    val vRadius: Float = 3f,
    val iterations: Int = 1
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float hRadius;
            uniform float vRadius;
            uniform int iterations;
            half4 main(vec2 fragcoord) {
                half4 result = content.eval(fragcoord);
                for (int iter = 0; iter < 3; iter++) {
                    if (iter >= iterations) break;
                    // Horizontal pass
                    half4 hSum = half4(0);
                    int hR = int(ceil(hRadius));
                    if (hR < 1) hR = 1;
                    int hCount = 0;
                    for (int dx = -hR; dx <= hR; dx++) {
                        hSum += content.eval(fragcoord + vec2(float(dx), 0.0));
                        hCount++;
                    }
                    result = hSum / float(hCount);
                    // Vertical pass
                    half4 vSum = half4(0);
                    int vR = int(ceil(vRadius));
                    if (vR < 1) vR = 1;
                    int vCount = 0;
                    for (int dy = -vR; dy <= vR; dy++) {
                        vSum += result;
                        vCount++;
                    }
                    result = vSum / float(vCount);
                }
                return result;
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
