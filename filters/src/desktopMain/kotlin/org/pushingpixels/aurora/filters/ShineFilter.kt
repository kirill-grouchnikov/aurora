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
 * A filter which adds a shine/gloss effect.
 * @param centerX shine center X as proportion of image width (0-1)
 * @param centerY shine center Y as proportion of image height (0-1)
 * @param intensity shine intensity (0-1)
 */
class ShineFilter(
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val intensity: Float = 0.5f
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 center;
            uniform float intensity;
            uniform vec2 imageSize;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                vec2 icenter = imageSize * center;
                vec2 delta = fragcoord - icenter;
                float dist = length(delta);
                float maxDist = length(imageSize * 0.5);
                float t = dist / maxDist;
                float shine = exp(-t * 4.0) * intensity;
                half3 rgb = c.rgb + shine;
                rgb = clamp(rgb, 0.0, 1.0);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
