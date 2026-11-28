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

 * A bump mapping filter that simulates surface relief.
 * @param bumpHeight height of the bump effect
 */
class BumpFilter(val bumpHeight: Float = 1f) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float bumpHeight;
            half4 main(vec2 fragcoord) {
                float h = length(content.eval(fragcoord).rgb);
                float hL = length(content.eval(fragcoord + vec2(-1.0, 0.0)).rgb);
                float hR = length(content.eval(fragcoord + vec2(1.0, 0.0)).rgb);
                float hU = length(content.eval(fragcoord + vec2(0.0, -1.0)).rgb);
                float hD = length(content.eval(fragcoord + vec2(0.0, 1.0)).rgb);
                
                float dx = (hR - hL) * bumpHeight;
                float dy = (hD - hU) * bumpHeight;
                float dz = 1.0 / (bumpHeight * 3.0);
                
                vec3 normal = normalize(vec3(-dx, -dy, dz));
                vec3 light = normalize(vec3(0.5, 0.5, 1.0));
                float diff = max(dot(normal, light), 0.0);
                
                half4 c = content.eval(fragcoord);
                half3 rgb = c.rgb * (0.5 + 0.5 * diff);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
