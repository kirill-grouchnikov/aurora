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
 * A filter which adds a drop shadow effect.
 * @param offsetX shadow offset X in pixels
 * @param offsetY shadow offset Y in pixels
 * @param blur shadow blur radius
 * @param opacity shadow opacity (0-1)
 * @param color shadow color
 */
class ShadowFilter(
    val offsetX: Float = 5f,
    val offsetY: Float = 5f,
    val blur: Float = 3f,
    val opacity: Float = 0.5f,
    val color: FloatArray = floatArrayOf(0f, 0f, 0f)
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 offset;
            uniform float blur;
            uniform float opacity;
            uniform half3 color;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                // Sample shadow area
                half4 shadow = half4(0);
                int r = int(ceil(blur));
                if (r < 1) r = 1;
                int count = 0;
                for (int dy = -r; dy <= r; dy++) {
                    for (int dx = -r; dx <= r; dx++) {
                        vec2 pos = fragcoord + offset + vec2(float(dx), float(dy));
                        shadow += content.eval(pos);
                        count++;
                    }
                }
                shadow /= float(count);
                // Invert alpha for shadow mask
                half shadowAlpha = (1.0 - shadow.a) * opacity;
                half3 rgb = mix(c.rgb, color * shadowAlpha, shadowAlpha);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
