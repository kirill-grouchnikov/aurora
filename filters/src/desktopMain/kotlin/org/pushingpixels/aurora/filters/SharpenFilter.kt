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

 * A sharpen filter using a 3x3 convolution kernel.
 * Kernel: {0, -0.2, 0, -0.2, 1.8, -0.2, 0, -0.2, 0}
 */
object SharpenFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            half4 main(vec2 fragcoord) {
                half4 center = content.eval(fragcoord);
                half4 sum = half4(0);
                // Sum of 4 neighbors
                sum += content.eval(fragcoord + vec2(-1.0, 0.0));
                sum += content.eval(fragcoord + vec2(1.0, 0.0));
                sum += content.eval(fragcoord + vec2(0.0, -1.0));
                sum += content.eval(fragcoord + vec2(0.0, 1.0));
                half3 rgb = center.rgb * 1.8 - sum.rgb * 0.2;
                rgb = clamp(rgb, 0.0, 1.0);
                return half4(rgb, center.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }
}
