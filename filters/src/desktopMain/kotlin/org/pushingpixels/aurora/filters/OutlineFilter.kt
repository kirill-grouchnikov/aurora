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

import androidx.compose.ui.graphics.Color
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.RuntimeEffect

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * An outline filter that converts binary images to outlines by replacing interior black pixels with newColor.
 * Based on JH-Labs OutlineFilter extending BinaryFilter.
 *
 * @param newColor the color to set interior pixels to (default white, 0xffffffff)
 * @param pixelBlackLumaThreshold luma threshold below which a pixel is considered black (default 0.0)
 */
class OutlineFilter(val newColor: Color = Color.White, val pixelBlackLumaThreshold: Float = 0f) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform half3 newColor;
            uniform float pixelBlackLumaThreshold;
            half4 main(vec2 fragcoord) {
                half4 center = content.eval(fragcoord);
                half centerLuma = dot(center.rgb, half3(0.299, 0.587, 0.114));
                // Only process black pixels
                if (centerLuma <= pixelBlackLumaThreshold) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            if (dx == 0 && dy == 0) continue;
                            half4 c = content.eval(fragcoord + vec2(float(dx), float(dy)));
                            half luma = dot(c.rgb, half3(0.299, 0.587, 0.114));
                            if (luma <= pixelBlackLumaThreshold) {
                                blackNeighbors++;
                            }
                        }
                    }
                    if (blackNeighbors == 8) {
                        return half4(newColor, center.a);
                    }
                }
                return center;
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }
}
