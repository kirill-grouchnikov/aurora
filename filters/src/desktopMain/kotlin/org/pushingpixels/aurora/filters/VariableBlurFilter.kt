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
 * A variable blur filter with different radii for different regions.
 * @param minRadius minimum blur radius
 * @param maxRadius maximum blur radius
 */
class VariableBlurFilter(
    val minRadius: Float = 1f,
    val maxRadius: Float = 5f
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float minRadius;
            uniform float maxRadius;
            uniform vec2 imageSize;
            half4 main(vec2 fragcoord) {
                // Distance from center determines blur amount
                vec2 center = imageSize * 0.5;
                float dist = length(fragcoord - center) / length(center);
                float radius = mix(minRadius, maxRadius, dist);
                int r = int(ceil(radius));
                if (r < 1) r = 1;
                half4 sum = half4(0);
                int count = 0;
                for (int dy = -r; dy <= r; dy++) {
                    for (int dx = -r; dx <= r; dx++) {
                        sum += content.eval(fragcoord + vec2(float(dx), float(dy)));
                        count++;
                    }
                }
                return sum / float(count);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
