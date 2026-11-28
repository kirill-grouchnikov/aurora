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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeShader
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.utility.makeMultiStopHorizontalGradientShader

/**
 * A filter which generates a gradient fill.
 * Replicates the JH-Labs GradientFilter.
 *
 * @param angle the angle of the gradient in radians (default 0)
 * @param colors the colormap colors (default black to white)
 * @param repeat whether to repeat the gradient (default false)
 * @param type the gradient type: 0=LINEAR, 1=RADIAL, 2=SQUARE, 3=CONICAL (default 0)
 * @param interpolation the interpolation mode: 0=LINEAR, 1=GAUSSIAN (default 0)
 * @param paintMode the paint mode: 0=NORMAL, 1=ADD, 2=SUBTRACT (default 0)
 */
class GradientFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader colormap;
            uniform float angle;
            uniform int repeat;
            uniform int type;
            uniform int interpolation;
            uniform int paintMode;
            uniform vec2 imageSize;
            half4 main(vec2 fragcoord) {
                vec2 p = fragcoord / imageSize;
                float t;
                if (type == 0) {
                    // Linear gradient
                    float dx = cos(angle);
                    float dy = sin(angle);
                    t = p.x * dx + p.y * dy;
                } else if (type == 1) {
                    // Radial gradient
                    vec2 center = vec2(0.5, 0.5);
                    t = length(p - center) * 1.414;
                } else if (type == 2) {
                    // Square gradient
                    vec2 center = vec2(0.5, 0.5);
                    t = length(abs(p - center)) * 2.828;
                } else {
                    // Conical gradient
                    vec2 center = vec2(0.5, 0.5);
                    t = atan(p.y - center.y, p.x - center.x) / 6.28318 + 0.5;
                }
                if (repeat == 1) {
                    t = fract(t);
                } else {
                    t = clamp(t, 0.0, 1.0);
                }
                // Gaussian interpolation
                if (interpolation == 1) {
                    t = exp(-0.5 * (t - 0.5) * (t - 0.5) / 0.04);
                }
                t = clamp(t, 0.0, 1.0);
                half4 gradient = colormap.eval(vec2(t * 256.0, 0.0));
                half3 rgb = gradient.rgb;
                // Paint mode
                if (paintMode != 0) {
                    half4 c = content.eval(fragcoord);
                    if (paintMode == 1) {
                        rgb += c.rgb;
                    } else {
                        rgb -= c.rgb;
                    }
                }
                rgb = clamp(rgb, 0.0, 1.0);
                return half4(rgb, 1.0);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun effectModifier(
        angle: Float = 0f,
        colors: List<Color> = listOf(Color(0xFF000000), Color(0xFFFFFFFF)),
        repeat: Boolean = false,
        type: Int = 0,
        interpolation: Int = 0,
        paintMode: Int = 0,
        imageWidth: Float = 640f,
        imageHeight: Float = 480f
    ): Modifier {
        return Modifier.drawWithCache {
            val builder = RuntimeShaderBuilder(effect)
            builder.uniform("angle", angle)
            builder.uniform("repeat", if (repeat) 1 else 0)
            builder.uniform("type", type)
            builder.uniform("interpolation", interpolation)
            builder.uniform("paintMode", paintMode)
            builder.uniform("imageSize", size.width, size.height)
            builder.child("colormap", makeMultiStopHorizontalGradientShader(colors))
            val shader = builder.makeShader()
            val shaderBrush = ShaderBrush(shader.asComposeShader())
            onDrawBehind {
                drawRect(brush = shaderBrush)
            }
        }
    }
}
