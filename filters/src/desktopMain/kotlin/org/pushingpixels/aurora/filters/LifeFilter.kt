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
 * A filter implementing one round of Conway's Game of Life on the image.
 * Based on JH-Labs LifeFilter extending BinaryFilter.
 *
 * The filter treats dark pixels (luma below threshold) as alive and bright pixels as dead,
 * then applies standard Game of Life rules: a dead cell with exactly 3 alive
 * neighbors becomes alive; an alive cell with 2 or 3 alive neighbors survives.
 * Surviving cells keep their original color; dead cells become white; newly born cells become black.
 *
 * @param pixelBlackLumaThreshold luma threshold below which a pixel is considered black/alive (default 0.0)
 */
class LifeFilter(val pixelBlackLumaThreshold: Float = 0f) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float pixelBlackLumaThreshold;
            half4 main(vec2 fragcoord) {
                half4 center = content.eval(fragcoord);
                half centerLuma = dot(center.rgb, half3(0.299, 0.587, 0.114));
                int alive = centerLuma <= pixelBlackLumaThreshold ? 1 : 0;

                // Count alive (black) neighbors in 3x3 neighborhood, excluding center
                int aliveNeighbors = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dy == 0) continue;
                        half4 c = content.eval(fragcoord + vec2(float(dx), float(dy)));
                        half luma = dot(c.rgb, half3(0.299, 0.587, 0.114));
                        if (luma <= pixelBlackLumaThreshold) {
                            aliveNeighbors++;
                        }
                    }
                }

                // Conway's Game of Life rules — preserve original pixel colors
                if (alive == 1) {
                    // Alive cell survives with 2 or 3 neighbors, otherwise dies (white)
                    if (aliveNeighbors == 2 || aliveNeighbors == 3) {
                        return center;
                    } else {
                        return half4(1.0, 1.0, 1.0, center.a);
                    }
                } else {
                    // Dead cell becomes alive with exactly 3 neighbors (black), otherwise stays
                    if (aliveNeighbors == 3) {
                        return half4(0.0, 0.0, 0.0, center.a);
                    } else {
                        return center;
                    }
                }
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }
}
