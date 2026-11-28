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
 * A filter which applies bicubic scaling interpolation.
 * @param scaleX horizontal scale factor
 * @param scaleY vertical scale factor
 */
class BicubicScaleFilter(
    val scaleX: Float = 1f,
    val scaleY: Float = 1f
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 scale;
            uniform vec2 imageSize;
            half4 main(vec2 fragcoord) {
                vec2 src = fragcoord * scale;
                vec2 uv = src / imageSize;
                vec2 i0 = floor(uv * imageSize - 0.5);
                vec2 f = uv * imageSize - i0 - 0.5;
                vec2 f2 = f * f;
                vec2 f3 = f2 * f;
                vec2 w0 = f3 - 2.5 * f2 + 2.0;
                vec2 w1 = -3.0 * f3 + 4.0 * f2 + 0.5;
                vec2 w2 = 3.0 * f3 - 2.0 * f2;
                vec2 w3 = f3 - 0.5 * f2;
                half4 sum = half4(0);
                for (int vy = -1; vy <= 2; vy++) {
                    for (int vx = -1; vx <= 2; vx++) {
                        vec2 idx = vec2(float(vx), float(vy));
                        vec2 pos = i0 + idx + 0.5;
                        half4 c = content.eval(pos);
                        sum += c * w0[vx+1].x * w0[vy+1].y;
                    }
                }
                return sum;
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }
}
