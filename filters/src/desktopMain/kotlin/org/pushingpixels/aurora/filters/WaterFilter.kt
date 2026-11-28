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
 * A filter that simulates water ripples distortion.
 * Replicates the JH-Labs WaterFilter.
 *
 * @param wavelength the wavelength of ripples (default 16)
 * @param amplitude the ripple amplitude (default 10)
 * @param phase the phase offset (default 0)
 * @param centerX the center X of ripples as fraction of width (default 0.5)
 * @param centerY the center Y of ripples as fraction of height (default 0.5)
 * @param radius the ripple radius in pixels (default 50)
 */
class WaterFilter(
    val wavelength: Float = 16f,
    val amplitude: Float = 10f,
    val phase: Float = 0f,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val radius: Float = 50f
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float wavelength;
            uniform float amplitude;
            uniform float phase;
            uniform float centerX;
            uniform float centerY;
            uniform float radius;
            uniform vec2 imageSize;
            half4 main(vec2 fragcoord) {
                vec2 p = fragcoord / imageSize;
                vec2 center = vec2(centerX, centerY);
                float dx = p.x - center.x;
                float dy = p.y - center.y;
                float dist = sqrt(dx * dx + dy * dy);
                float maxR = radius / imageSize.x;
                float amount = 0.0;
                if (dist < maxR) {
                    amount = 1.0 - dist / maxR;
                }
                float angle = atan(dy, dx);
                float wave = sin(dist / (wavelength / imageSize.x) * 6.2831853 + phase);
                float dx2 = wave * amplitude * amount * cos(angle);
                float dy2 = wave * amplitude * amount * sin(angle);
                vec2 src = fragcoord + vec2(dx2, dy2);
                return content.eval(src);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
