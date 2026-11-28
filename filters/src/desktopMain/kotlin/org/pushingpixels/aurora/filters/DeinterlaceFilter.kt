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
 * A filter which deinterlaces an image by blending alternating rows.
 * @param field field selection (0 = top field, 1 = bottom field)
 */
class DeinterlaceFilter(val field: Int = 0) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int field;
            half4 main(vec2 fragcoord) {
                int y = int(fragcoord.y);
                int row = y % 2;
                if (row == field) {
                    return content.eval(fragcoord);
                } else {
                    half4 above = content.eval(fragcoord + vec2(0.0, -1.0));
                    half4 below = content.eval(fragcoord + vec2(0.0, 1.0));
                    half4 avg = (above + below) / 2.0;
                    return avg;
                }
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }
}
