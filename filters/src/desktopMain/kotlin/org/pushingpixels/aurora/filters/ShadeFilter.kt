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

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.RuntimeEffect

/**
 * A filter which applies a shade/gradient overlay.
 * @param angle shade angle in degrees
 * @param amount shade intensity (0-1)
 */
class ShadeFilter(
    val angle: Float = 45f,
    val amount: Float = 0.5f
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float angle;
            uniform float amount;
            uniform vec2 imageSize;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float a = angle * 3.14159 / 180.0;
                vec2 dir = normalize(vec2(cos(a), sin(a)));
                float proj = dot(fragcoord, dir) / dot(imageSize, dir);
                proj = clamp(proj, 0.0, 1.0);
                float shade = 1.0 - amount * proj;
                half3 rgb = c.rgb * shade;
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
