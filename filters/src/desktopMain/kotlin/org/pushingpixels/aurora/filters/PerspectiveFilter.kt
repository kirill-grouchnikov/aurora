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
 * A filter which applies a perspective transform.
 * @param tlTopLeftX top-left X offset
 * @param tlTopLeftY top-left Y offset
 * @param trTopRightX top-right X offset
 * @param trTopRightY top-right Y offset
 * @param brBottomRightX bottom-right X offset
 * @param brBottomRightY bottom-right Y offset
 * @param blBottomLeftX bottom-left X offset
 * @param blBottomLeftY bottom-left Y offset
 */
class PerspectiveFilter(
    val tlTopLeftX: Float = 0f,
    val tlTopLeftY: Float = 0f,
    val trTopRightX: Float = 0f,
    val trTopRightY: Float = 0f,
    val brBottomRightX: Float = 0f,
    val brBottomRightY: Float = 0f,
    val blBottomLeftX: Float = 0f,
    val blBottomLeftY: Float = 0f
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 imageSize;
            uniform vec2 tl;
            uniform vec2 tr;
            uniform vec2 br;
            uniform vec2 bl;
            half4 main(vec2 fragcoord) {
                float u = fragcoord.x / imageSize.x;
                float v = fragcoord.y / imageSize.y;
                vec2 p0 = mix(tl, tr, u);
                vec2 p1 = mix(bl, br, u);
                vec2 p = mix(p0, p1, v);
                return content.eval(p);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
