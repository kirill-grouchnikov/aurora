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

 * An edge detection filter using Sobel operators.
 */
object EdgeFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            half4 main(vec2 fragcoord) {
                // Sobel kernels
                // Gx: -1 0 1  Gy: -1 -2 -1
                //     -2 0 2      0  0  0
                //     -1 0 1      1  2  1
                half tl = content.eval(fragcoord + vec2(-1.0, -1.0)).r;
                half t  = content.eval(fragcoord + vec2(0.0, -1.0)).r;
                half tr = content.eval(fragcoord + vec2(1.0, -1.0)).r;
                half l  = content.eval(fragcoord + vec2(-1.0, 0.0)).r;
                half r  = content.eval(fragcoord + vec2(1.0, 0.0)).r;
                half bl = content.eval(fragcoord + vec2(-1.0, 1.0)).r;
                half b  = content.eval(fragcoord + vec2(0.0, 1.0)).r;
                half br = content.eval(fragcoord + vec2(1.0, 1.0)).r;
                
                half gx = -tl + tr - 2.0*l + 2.0*r - bl + br;
                half gy = -tl - 2.0*t - tr + bl + 2.0*b + br;
                half edge = sqrt(gx*gx + gy*gy) / 1.8;
                edge = clamp(edge, 0.0, 1.0);
                
                // Apply to all channels
                half4 c = content.eval(fragcoord);
                return half4(edge, edge, edge, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }
}
