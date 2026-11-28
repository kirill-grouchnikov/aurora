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
 * A filter which creates a swim/water distortion effect.
 * @param amplitude wave amplitude in pixels
 * @param wavelength wave length in pixels
 */
class SwimFilter(
    val amplitude: Float = 5f,
    val wavelength: Float = 50f
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float amplitude;
            uniform float wavelength;
            half4 main(vec2 fragcoord) {
                float dx = amplitude * sin(fragcoord.y / wavelength * 6.28318);
                float dy = amplitude * cos(fragcoord.x / wavelength * 6.28318);
                vec2 src = fragcoord + vec2(dx, dy);
                return content.eval(src);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
