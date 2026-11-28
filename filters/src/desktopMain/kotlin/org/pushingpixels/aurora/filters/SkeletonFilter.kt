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
 * A skeleton filter that reduces binary images to skeletons using the Zhang-Suen thinning algorithm.
 * Based on JH-Labs SkeletonFilter extending BinaryFilter.
 *
 * @param newColor the color of the skeleton lines (default white, 0xffffffff)
 * @param pixelBlackLumaThreshold luma threshold below which a pixel is considered black (default 0.0)
 */
class SkeletonFilter(val newColor: Color = Color.White, val pixelBlackLumaThreshold: Float = 0f) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform half3 newColor;
            uniform float pixelBlackLumaThreshold;

            // Zhang-Suen skeleton lookup table (256 entries)
            // Each entry: 0=keep black, 1=remove in pass1, 2=remove in pass2, 3=remove in both
            // Table index built from 8 neighbors: TL=1, T=2, TR=4, R=8, BR=16, B=32, BL=64, L=128
            const int skeletonTable[256] = int[256](
                0, 0, 0, 1, 0, 0, 1, 3, 0, 0, 3, 1, 1, 0, 1, 3,
                0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 2, 0, 3, 0, 3, 3,
                0, 0, 0, 0, 0, 0, 0, 0, 3, 0, 0, 0, 0, 0, 0, 0,
                2, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 3, 0, 2, 2,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                2, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 2, 0, 0, 0,
                3, 0, 0, 0, 0, 0, 0, 0, 3, 0, 0, 0, 3, 0, 2, 0,
                0, 1, 3, 1, 0, 0, 1, 3, 0, 0, 0, 0, 0, 0, 0, 1,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1,
                3, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                2, 3, 1, 3, 0, 0, 1, 3, 0, 0, 0, 0, 0, 0, 0, 1,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                2, 3, 0, 1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0,
                3, 3, 0, 1, 0, 0, 0, 0, 2, 2, 0, 0, 2, 0, 0, 0
            );

            half4 main(vec2 fragcoord) {
                half4 center = content.eval(fragcoord);
                half centerLuma = dot(center.rgb, half3(0.299, 0.587, 0.114));

                // If background (non-black), keep it
                if (centerLuma > pixelBlackLumaThreshold) {
                    return center;
                }

                // Build table index from 8 neighbors (black=1, white=0)
                // TL=1, T=2, TR=4, R=8, BR=16, B=32, BL=64, L=128
                int tableIndex = 0;
                if (dot(content.eval(fragcoord + vec2(-1.0, -1.0)).rgb, half3(0.299, 0.587, 0.114)) <= pixelBlackLumaThreshold)
                    tableIndex |= 1;
                if (dot(content.eval(fragcoord + vec2(0.0, -1.0)).rgb, half3(0.299, 0.587, 0.114)) <= pixelBlackLumaThreshold)
                    tableIndex |= 2;
                if (dot(content.eval(fragcoord + vec2(1.0, -1.0)).rgb, half3(0.299, 0.587, 0.114)) <= pixelBlackLumaThreshold)
                    tableIndex |= 4;
                if (dot(content.eval(fragcoord + vec2(1.0, 0.0)).rgb, half3(0.299, 0.587, 0.114)) <= pixelBlackLumaThreshold)
                    tableIndex |= 8;
                if (dot(content.eval(fragcoord + vec2(1.0, 1.0)).rgb, half3(0.299, 0.587, 0.114)) <= pixelBlackLumaThreshold)
                    tableIndex |= 16;
                if (dot(content.eval(fragcoord + vec2(0.0, 1.0)).rgb, half3(0.299, 0.587, 0.114)) <= pixelBlackLumaThreshold)
                    tableIndex |= 32;
                if (dot(content.eval(fragcoord + vec2(-1.0, 1.0)).rgb, half3(0.299, 0.587, 0.114)) <= pixelBlackLumaThreshold)
                    tableIndex |= 64;
                if (dot(content.eval(fragcoord + vec2(-1.0, 0.0)).rgb, half3(0.299, 0.587, 0.114)) <= pixelBlackLumaThreshold)
                    tableIndex |= 128;

                int code = skeletonTable[tableIndex];

                // Single-pass approximation: remove if code indicates removal in either pass
                // code 1 = remove in pass1, code 2 = remove in pass2, code 3 = remove in both
                if (code != 0) {
                    // This pixel would be removed by thinning — keep as background (black)
                    return half4(0.0, 0.0, 0.0, center.a);
                }
                // Keep as skeleton — set to newColor
                return half4(newColor, center.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }
}
