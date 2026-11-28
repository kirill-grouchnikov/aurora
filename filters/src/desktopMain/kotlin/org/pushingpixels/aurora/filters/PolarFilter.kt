/**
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
 * A filter which converts between Cartesian and polar coordinates.
 * @param radius maximum radius as proportion of image size
 * @param polar true for polar, false for inverse polar
 */
class PolarFilter(
    val radius: Float = 0.5f,
    val polar: Boolean = true
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float radius;
            uniform int polar;
            uniform vec2 imageSize;
            half4 main(vec2 fragcoord) {
                vec2 center = imageSize * 0.5;
                vec2 delta = fragcoord - center;
                float r = radius * min(imageSize.x, imageSize.y) * 0.5;
                if (polar != 0) {
                    // Cartesian to polar
                    float angle = atan(delta.y, delta.x);
                    float dist = length(delta);
                    vec2 src = center + vec2((angle / 3.14159 + 1.0) * 0.5, dist / r) * center;
                    return content.eval(src);
                } else {
                    // Polar to Cartesian
                    float theta = (delta.y / center.y) * 3.14159;
                    float phi = (delta.x / center.x) * 3.14159 * 2.0 - 3.14159;
                    vec2 src = center + vec2(cos(phi), sin(phi)) * theta * r / 3.14159;
                    return content.eval(src);
                }
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
