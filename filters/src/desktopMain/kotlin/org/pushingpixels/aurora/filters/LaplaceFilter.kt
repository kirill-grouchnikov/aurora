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

 * A Laplacian edge detection filter.
 */
object LaplaceFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            half4 main(vec2 fragcoord) {
                // Laplacian kernel:
                //  0 -1  0
                // -1  4 -1
                //  0 -1  0
                half center = content.eval(fragcoord).r * 4.0;
                half sum = content.eval(fragcoord + vec2(-1.0, 0.0)).r;
                sum += content.eval(fragcoord + vec2(1.0, 0.0)).r;
                sum += content.eval(fragcoord + vec2(0.0, -1.0)).r;
                sum += content.eval(fragcoord + vec2(0.0, 1.0)).r;
                half edge = center - sum;
                edge = clamp(abs(edge), 0.0, 1.0);
                half4 c = content.eval(fragcoord);
                return half4(edge, edge, edge, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }
}
