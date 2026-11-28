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
import androidx.compose.ui.graphics.Color
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.RuntimeEffect

/**
 * A filter which adds glint highlights to bright areas.
 * Replicates the JH-Labs GlintFilter.
 *
 * @param threshold brightness threshold for glint (default 1.0f)
 * @param length glint streak length (default 5)
 * @param blur glint blur amount (default 0.0f)
 * @param amount glint intensity (default 0.1f)
 * @param glintOnly true to show only glint, false to overlay (default false)
 * @param colors optional colormap colors for glint gradient (default white to black)
 */
class GlintFilter(
    val threshold: Float = 1.0f,
    val length: Int = 5,
    val blur: Float = 0.0f,
    val amount: Float = 0.1f,
    val glintOnly: Boolean = false,
    val colors: List<Color>? = null
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader colormap;
            uniform float threshold;
            uniform int length;
            uniform float blur;
            uniform float amount;
            uniform int glintOnly;
            uniform int useColormap;
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float brightness = dot(c.rgb, half3(0.299, 0.587, 0.114));
                half4 glint = half4(0);
                // Sample along a diagonal for glint streak
                for (int i = 0; i < length; i++) {
                    float fi = float(i);
                    vec2 offset = vec2(fi, -fi) * 2.0;
                    half4 s = content.eval(fragcoord + offset);
                    float b = dot(s.rgb, half3(0.299, 0.587, 0.114));
                    if (b > threshold) {
                        glint += s * (b - threshold);
                    }
                }
                glint /= float(length);
                half3 rgb;
                if (useColormap == 1) {
                    // Use colormap for glint color based on position
                    float t = fragcoord.x / 256.0;
                    t = clamp(t, 0.0, 1.0);
                    half4 colormapEval = colormap.eval(vec2(t * 256.0, 0.0));
                    half3 glintColor = colormapEval.rgb;
                    if (colormapEval.a != 0.0) {
                        glintColor = glintColor / colormapEval.a;
                    }
                    if (glintOnly == 1) {
                        rgb = glintColor * amount;
                    } else {
                        rgb = c.rgb + glintColor * amount;
                    }
                } else {
                    if (glintOnly == 1) {
                        rgb = glint.rgb * amount;
                    } else {
                        rgb = c.rgb + glint.rgb * amount;
                    }
                }
                rgb = clamp(rgb, 0.0, 1.0);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
