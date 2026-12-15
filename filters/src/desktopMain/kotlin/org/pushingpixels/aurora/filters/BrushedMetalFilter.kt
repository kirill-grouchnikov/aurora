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
 * A filter which produces an image simulating brushed metal.
 * Replicates the JH-Labs BrushedMetalFilter.
 *
 * @param radius the blur radius (default 10)
 * @param amount the amount of texture (default 0.1f)
 * @param color the metal color as 0xRRGGBB (default 0x888888)
 * @param shine the shine amount (default 0.1f)
 * @param monochrome true for monochrome texture (default true)
 */
object BrushedMetalFilter: Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform int radius;
            uniform float amount;
            uniform float color[4];
            uniform float shine;
            uniform int monochrome;
            uniform float contentWidth;
            $NoiseFunc
            half4 main(vec2 fragcoord) {
                float r = color[0];
                float g = color[1];
                float b = color[2];
                float tr = r;
                float tg = g;
                float tb = b;
                // Shine: sine wave based on x position
                if (shine > 0.0) {
                    float f = shine * sin(fragcoord.x / contentWidth * 3.14159265);
                    tr += f;
                    tg += f;
                    tb += f;
                }
                // Random noise texture
                float n = noise2(fragcoord) * 2.0 - 1.0;
                if (monochrome == 1) {
                    float noiseVal = n * amount;
                    tr += noiseVal;
                    tg += noiseVal;
                    tb += noiseVal;
                } else {
                    tr += (noise2(fragcoord + vec2(17.0, 0.0)) * 2.0 - 1.0) * amount;
                    tg += (noise2(fragcoord + vec2(0.0, 17.0)) * 2.0 - 1.0) * amount;
                    tb += (noise2(fragcoord + vec2(17.0, 17.0)) * 2.0 - 1.0) * amount;
                }
                half3 rgb = clamp(half3(tr, tg, tb), 0.0, 1.0);
                // Horizontal box blur
                if (radius > 0) {
                    half4 sum = half4(rgb, 1.0);
                    int r2 = radius * 2 + 1;
                    for (int i = 0; i <= 10; i++) {
                        if (i < -radius) { 
                            break;
                        }
                        if (i > radius) {
                            break;
                        }
                        vec2 offset = vec2(float(i), 0.0);
                        vec2 sampleCoord = fragcoord + offset;
                        float sr = color[0];
                        float sg = color[1];
                        float sb = color[2];
                        float str = sr;
                        float stg = sg;
                        float stb = sb;
                        if (shine > 0.0) {
                            float f2 = shine * sin(sampleCoord.x / contentWidth * 3.14159265);
                            str += f2;
                            stg += f2;
                            stb += f2;
                        }
                        float n2 = noise2(sampleCoord) * 2.0 - 1.0;
                        if (monochrome == 1) {
                            str += n2 * amount;
                            stg += n2 * amount;
                            stb += n2 * amount;
                        } else {
                            str += (noise2(sampleCoord + vec2(17.0, 0.0)) * 2.0 - 1.0) * amount;
                            stg += (noise2(sampleCoord + vec2(0.0, 17.0)) * 2.0 - 1.0) * amount;
                            stb += (noise2(sampleCoord + vec2(17.0, 17.0)) * 2.0 - 1.0) * amount;
                        }
                        half3 blurred = clamp(half3(str, stg, stb), 0.0, 1.0);
                        sum.rgb += blurred;
                    }
                    return half4(sum.rgb / float(r2), 1.0);
                }
                return half4(rgb, 1.0);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        radius: Int = 10,
        amount: Float = 0.1f,
        color: Color = Color.Gray,
        shine: Float = 0.1f,
        monochrome: Boolean = true
    ): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, size, radius, amount, color, shine, monochrome)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        radius: Int = 10,
        amount: Float = 0.1f,
        color: Color = Color.Gray,
        shine: Float = 0.1f,
        monochrome: Boolean = true
    ): Modifier {
        val contentSize = remember { mutableStateOf<FloatPair?>(null) }
        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize.value = FloatPair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize.value ?: return@graphicsLayer
            val builder = RuntimeShaderBuilder(effect)
            configureUniforms(builder, size, radius, amount, color, shine, monochrome)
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
        radius: Int = 10,
        amount: Float = 0.1f,
        color: Color = Color.Gray,
        shine: Float = 0.1f,
        monochrome: Boolean = true
    ) {
        shaderBuilder.uniform("radius", radius)
        shaderBuilder.uniform("amount", amount)
        shaderBuilder.uniform("color", color.red, color.green, color.blue, 1f)
        shaderBuilder.uniform("shine", shine)
        shaderBuilder.uniform("monochrome", if (monochrome) 1 else 0)
        shaderBuilder.uniform("contentWidth", size.first)
    }
}
