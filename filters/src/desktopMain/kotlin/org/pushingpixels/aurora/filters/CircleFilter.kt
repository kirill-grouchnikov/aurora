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
 * A filter which clips the image to a circle.
 * @param centerX center X as proportion of image width (0-1)
 * @param centerY center Y as proportion of image height (0-1)
 * @param radius radius as proportion of image size (0-1)
 */
class CircleFilter(
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val radius: Float = 0.5f
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 center;
            uniform float radius;
            uniform vec2 imageSize;
            half4 main(vec2 fragcoord) {
                vec2 icenter = imageSize * center;
                float r = radius * min(imageSize.x, imageSize.y) * 0.5;
                float dist = length(fragcoord - icenter);
                if (dist > r) {
                    return half4(0.0, 0.0, 0.0, 0.0);
                }
                return content.eval(fragcoord);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
