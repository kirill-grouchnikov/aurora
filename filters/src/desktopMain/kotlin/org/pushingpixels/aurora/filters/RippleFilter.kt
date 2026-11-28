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
 * A filter which distorts an image by rippling it in the X or Y directions.
 * Replicates the JH-Labs RippleFilter.
 * @param xAmplitude amplitude of ripple in X direction (pixels)
 * @param yAmplitude amplitude of ripple in Y direction (pixels)
 * @param xWavelength wavelength of ripple in X direction (pixels)
 * @param yWavelength wavelength of ripple in Y direction (pixels)
 * @param waveType type of wave: 0=SINE, 1=SAWTOOTH, 2=TRIANGLE, 3=NOISE
 */
class RippleFilter(
    val xAmplitude: Float = 5f,
    val yAmplitude: Float = 0f,
    val xWavelength: Float = 16f,
    val yWavelength: Float = 16f,
    val waveType: Int = 0
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float xAmplitude;
            uniform float yAmplitude;
            uniform float xWavelength;
            uniform float yWavelength;
            uniform int waveType;
            half4 main(vec2 fragcoord) {
                float nx = fragcoord.y / xWavelength;
                float ny = fragcoord.x / yWavelength;
                float fx, fy;
                if (waveType == 0) {
                    // SINE
                    fx = sin(nx * 6.28318);
                    fy = sin(ny * 6.28318);
                } else if (waveType == 1) {
                    // SAWTOOTH
                    fx = fract(nx);
                    fy = fract(ny);
                } else if (waveType == 2) {
                    // TRIANGLE
                    fx = abs(fract(nx) * 2.0 - 1.0);
                    fy = abs(fract(ny) * 2.0 - 1.0);
                } else {
                    // NOISE approximation
                    fx = fract(sin(dot(vec2(nx, 0.0), vec2(127.1, 311.7))) * 43758.5453) * 2.0 - 1.0;
                    fy = fract(sin(dot(vec2(ny, 0.0), vec2(127.1, 311.7))) * 43758.5453) * 2.0 - 1.0;
                }
                vec2 src = fragcoord + vec2(xAmplitude * fx, yAmplitude * fy);
                return content.eval(src);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
