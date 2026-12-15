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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

/**
 * A filter which generates random scratch lines overlay.
 * Replicates the JH-Labs ScratchFilter.
 *
 * @param density the density of scratches (default 0.1f)
 * @param angle the base angle of scratches in radians (default 0)
 * @param angleVariation the variation of angle (default 1.0f)
 * @param width the line width (default 0.5f)
 * @param length the scratch length factor (default 0.5f)
 * @param color the scratch color as 0xRRGGBB (default white)
 * @param seed the random seed (default 0)
 */
class ScratchFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float density;
            uniform float angle;
            uniform float angleVariation;
            uniform float width;
            uniform float length;
            uniform half3 color;
            uniform int seed;
            uniform vec2 imageSize;
            float hash(vec2 p, int s) {
                return fract(sin(dot(p, vec2(127.1 + s, 311.7 + s * 2))) * 43758.5453 + s);
            }
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float w = imageSize.x;
                float h = imageSize.y;
                float numScratches = density * w * h / 100.0;
                float l = length * w;
                float alpha = 0.0;
                // Check nearby scratch lines
                for (int i = 0; i < 20; i++) {
                    float fi = float(i) + seed;
                    float sx = hash(vec2(fi, fi * 1.1), seed) * w;
                    float sy = hash(vec2(fi * 1.3, fi * 1.7), seed) * h;
                    float a = angle + 6.2831853 * angleVariation * (hash(vec2(fi * 2.0, fi * 3.0), seed) - 0.5);
                    float s_sin = sin(a) * l;
                    float s_cos = cos(a) * l;
                    float x1 = sx - s_cos;
                    float y1 = sy - s_sin;
                    float x2 = sx + s_cos;
                    float y2 = sy + s_sin;
                    // Distance from point to line segment
                    float dx = x2 - x1;
                    float dy = y2 - y1;
                    float len2 = dx * dx + dy * dy;
                    float t = clamp(((fragcoord.x - x1) * dx + (fragcoord.y - y1) * dy) / len2, 0.0, 1.0);
                    float px = x1 + t * dx;
                    float py = y1 + t * dy;
                    float dist = length(fragcoord - vec2(px, py));
                    if (dist < width) {
                        alpha = max(alpha, 1.0 - dist / width);
                    }
                }
                half3 rgb = mix(c.rgb, color, alpha);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        density: Float = 0.1f,
        angle: Float = 0f,
        angleVariation: Float = 1.0f,
        width: Float = 0.5f,
        length: Float = 0.5f,
        color: Color = Color(0xFFFFFF),
        seed: Int = 0
    ): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, size, density, angle, angleVariation, width, length, color, seed)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        density: Float = 0.1f,
        angle: Float = 0f,
        angleVariation: Float = 1.0f,
        width: Float = 0.5f,
        length: Float = 0.5f,
        color: Color = Color(0xFFFFFF),
        seed: Int = 0
    ): Modifier {
        val contentSize = remember { mutableStateOf<FloatPair?>(null) }
        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize.value = FloatPair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize.value ?: return@graphicsLayer
            val builder = RuntimeShaderBuilder(effect)
            configureUniforms(builder, size, density, angle, angleVariation, width, length, color, seed)
            val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = builder,
                shaderName = "content",
                input = null
            ).asComposeRenderEffect()
            this.renderEffect = renderEffect
            clip = true
        }
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        density: Float = 0.1f,
        angle: Float = 0f,
        angleVariation: Float = 1.0f,
        width: Float = 0.5f,
        length: Float = 0.5f,
        color: Color = Color(0xFFFFFF),
        seed: Int = 0
    ) {
        shaderBuilder.uniform("density", density)
        shaderBuilder.uniform("angle", angle)
        shaderBuilder.uniform("angleVariation", angleVariation)
        shaderBuilder.uniform("width", width)
        shaderBuilder.uniform("length", length)
        shaderBuilder.uniform("color", color.red, color.green, color.blue)
        shaderBuilder.uniform("seed", seed)
        shaderBuilder.uniform("imageSize", size.first, size.second)
    }
}
