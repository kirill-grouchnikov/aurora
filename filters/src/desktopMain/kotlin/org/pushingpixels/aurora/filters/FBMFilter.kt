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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair
import org.pushingpixels.aurora.filters.utility.makeMultiStopHorizontalGradientShader

/**
 * A filter which generates an FBM (Fractal Brownian Motion) texture overlay.
 * Replicates the JH-Labs FBMFilter.
 *
 * @param scale the scale of the texture (default 32.0f)
 * @param stretch the stretch factor (default 1.0f)
 * @param angle the rotation angle in radians (default 0.0f)
 * @param amount the overlay intensity (default 1.0f)
 * @param H the H parameter for FBM (default 1.0f)
 * @param octaves the number of FBM octaves (default 4.0f)
 * @param lacunarity the FBM lacunarity (default 2.0f)
 * @param gain the FBM gain (default 0.5f)
 * @param bias the FBM bias (default 0.5f)
 * @param operation the blend operation: 0=ADD, 1=SUBTRACT, 2=MULTIPLY (default 0)
 * @param ridged true for ridged FBM (default false)
 * @param colors optional colormap colors; when provided, the FBM value is mapped through the gradient
 */
class FBMFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader colormap;
            uniform float scale;
            uniform float stretch;
            uniform float angle;
            uniform float amount;
            uniform float H;
            uniform float octaves;
            uniform float lacunarity;
            uniform float gain;
            uniform float bias;
            uniform int operation;
            uniform int ridged;
            uniform int useColormap;
            $NoiseFunc
            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                // Rotation matrix from angle
                float cosA = cos(angle);
                float sinA = sin(angle);
                float nx = cosA * fragcoord.x + sinA * fragcoord.y;
                float ny = -sinA * fragcoord.x + cosA * fragcoord.y;
                nx /= scale * stretch;
                ny /= scale;

                float value = 0.0;
                float amplitude = bias;
                int intOctaves = int(octaves);
                for (int i = 0; i < 8; i++) {
                    if (i >= intOctaves) break;
                    float n = noise2(vec2(nx * pow(lacunarity, float(i)), ny * pow(lacunarity, float(i))));
                    if (ridged == 1) {
                        n = 1.0 - abs(n * 2.0 - 1.0);
                    }
                    n *= pow(amplitude, H);
                    if (operation == 0) {
                        value += n;
                    } else if (operation == 1) {
                        value -= n;
                    } else {
                        value *= n;
                    }
                    amplitude *= gain;
                }
                // Normalize to 0..1
                value = value * 0.5 + 0.5;
                value = clamp(value, 0.0, 1.0);
                half3 rgb;
                if (useColormap == 1) {
                    half4 colormapEval = colormap.eval(vec2(value * 256.0, 0.0));
                    rgb = colormapEval.rgb;
                    if (colormapEval.a != 0.0) {
                        rgb = rgb / colormapEval.a;
                    }
                    rgb = mix(c.rgb, rgb, amount);
                } else {
                    half3 fbm = half3(value);
                    if (operation == 0) {
                        rgb = mix(c.rgb, fbm, amount);
                    } else if (operation == 1) {
                        rgb = c.rgb - fbm * amount;
                    } else {
                        rgb = c.rgb * fbm * amount;
                    }
                }
                rgb = clamp(rgb, 0.0, 1.0);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun effectModifier(
        scale: Float = 32f,
        stretch: Float = 1f,
        angle: Float = 0f,
        amount: Float = 1f,
        H: Float = 1f,
        octaves: Float = 4f,
        lacunarity: Float = 2f,
        gain: Float = 0.5f,
        bias: Float = 0.5f,
        operation: Int = 0,
        ridged: Boolean = false,
        colors: List<Color>
    ): Modifier {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, scale, stretch, angle, amount, H, octaves, lacunarity, gain, bias, operation, ridged, colors)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }

    fun imageFilter(
        size: FloatPair,
        scale: Float = 32f,
        stretch: Float = 1f,
        angle: Float = 0f,
        amount: Float = 1f,
        H: Float = 1f,
        octaves: Float = 4f,
        lacunarity: Float = 2f,
        gain: Float = 0.5f,
        bias: Float = 0.5f,
        operation: Int = 0,
        ridged: Boolean = false,
        colors: List<Color>
    ): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(builder, scale, stretch, angle, amount, H, octaves, lacunarity, gain, bias, operation, ridged, colors)
        return ImageFilter.makeRuntimeShader(builder, "content", null)
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        scale: Float = 32f,
        stretch: Float = 1f,
        angle: Float = 0f,
        amount: Float = 1f,
        H: Float = 1f,
        octaves: Float = 4f,
        lacunarity: Float = 2f,
        gain: Float = 0.5f,
        bias: Float = 0.5f,
        operation: Int = 0,
        ridged: Boolean = false,
        colors: List<Color>
    ) {
        shaderBuilder.uniform("scale", scale)
        shaderBuilder.uniform("stretch", stretch)
        shaderBuilder.uniform("angle", angle)
        shaderBuilder.uniform("amount", amount)
        shaderBuilder.uniform("H", H)
        shaderBuilder.uniform("octaves", octaves)
        shaderBuilder.uniform("lacunarity", lacunarity)
        shaderBuilder.uniform("gain", gain)
        shaderBuilder.uniform("bias", bias)
        shaderBuilder.uniform("operation", operation)
        shaderBuilder.uniform("ridged", if (ridged) 1 else 0)
        shaderBuilder.uniform("useColormap", 1)
        shaderBuilder.child("colormap", makeMultiStopHorizontalGradientShader(colors))
    }
}
