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

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * An experimental filter for rendering lens flares.
 * Replicates the JH-Labs FlareFilter (extends PointFilter).
 *
 * @param centerX flare center X as proportion of image width (0-1)
 * @param centerY flare center Y as proportion of image height (0-1)
 * @param radius radius of the flare effect
 * @param baseAmount amount of the base glow (0-1+)
 * @param ringAmount amount of the ring effect (0-1+)
 * @param rayAmount amount of the ray effect (0-1+)
 * @param color the flare color (default white)
 * @param ringWidth width of the ring around the radius
 * @param linear linear falloff coefficient for the base glow
 * @param gauss Gaussian falloff coefficient for the base glow
 * @param mixFactor mix between Gaussian and linear falloff (0=linear, 1=Gaussian)
 * @param falloff falloff rate for the ring edge transition
 */
object FlareFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 icenter;
            uniform float radius;
            uniform float baseAmount;
            uniform float ringAmount;
            uniform float rayAmount;
            uniform half3 flareColor;
            uniform float ringWidth;
            uniform float linearCoeff;
            uniform float gaussCoeff;
            uniform float mixFactor;
            uniform float falloff;

            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float dx = fragcoord.x - icenter.x;
                float dy = fragcoord.y - icenter.y;
                float distance = sqrt(dx*dx + dy*dy);

                // Base glow: mixFactor of Gaussian and exponential falloff
                float a = exp(-distance*distance*gaussCoeff)*mixFactor + exp(-distance*linearCoeff)*(1.0-mixFactor);
                a *= baseAmount;

                // Fade out beyond ring
                if (distance > radius + ringWidth) {
                    float fade = (distance - (radius + ringWidth))/falloff;
                    a = mix(a, 0.0, clamp(fade, 0.0, 1.0));
                }

                // Ring effect: smooth ring at radius
                if (distance >= radius - ringWidth && distance <= radius + ringWidth) {
                    float ring = abs(distance - radius)/ringWidth;
                    ring = 1.0 - ring*ring*(3.0 - 2.0*ring);
                    a += ring * ringAmount;
                }

                // Ray effect: angle-based rays
                float angle = atan(dx, dy) + 3.14159265359;
                // Approximate the 17-ray pattern with noise-like variation
                float rayAngle = mod(angle/3.14159265359*17.0 + 1.0, 1.0);
                rayAngle = abs((rayAngle - 0.5)*2.0);
                rayAngle = pow(rayAngle, 5.0);
                float b = rayAmount * rayAngle / (1.0 + distance*0.1);
                a += b;

                // Clamp and blend with flare color
                a = clamp(a, 0.0, 1.0);
                half3 rgb = c.rgb + flareColor * a;
                rgb = clamp(rgb, 0.0, 1.0);
                return half4(rgb, c.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        centerX: Float = 0.5f,
        centerY: Float = 0.5f,
        radius: Float = 50f,
        baseAmount: Float = 1f,
        ringAmount: Float = 0.2f,
        rayAmount: Float = 0.1f,
        color: Color = Color.White,
        ringWidth: Float = 1.6f,
        linear: Float = 0.03f,
        gauss: Float = 0.006f,
        mixFactor: Float = 0.5f,
        falloff: Float = 6f
    ): ImageFilter {
        val icenterX = centerX * size.first
        val icenterY = centerY * size.second

        val flareShaderBuilder = RuntimeShaderBuilder(this@FlareFilter.effect)
        flareShaderBuilder.uniform("icenter", icenterX, icenterY)
        flareShaderBuilder.uniform("radius", radius)
        flareShaderBuilder.uniform("baseAmount", baseAmount)
        flareShaderBuilder.uniform("ringAmount", ringAmount)
        flareShaderBuilder.uniform("rayAmount", rayAmount)
        flareShaderBuilder.uniform("flareColor", color.red, color.green, color.blue)
        flareShaderBuilder.uniform("ringWidth", ringWidth)
        flareShaderBuilder.uniform("linearCoeff", linear)
        flareShaderBuilder.uniform("gaussCoeff", gauss)
        flareShaderBuilder.uniform("mixFactor", mixFactor)
        flareShaderBuilder.uniform("falloff", falloff)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = flareShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        centerX: Float = 0.5f,
        centerY: Float = 0.5f,
        radius: Float = 50f,
        baseAmount: Float = 1f,
        ringAmount: Float = 0.2f,
        rayAmount: Float = 0.1f,
        color: Color = Color.White,
        ringWidth: Float = 1.6f,
        linear: Float = 0.03f,
        gauss: Float = 0.006f,
        mixFactor: Float = 0.5f,
        falloff: Float = 6f
    ): Modifier {
        var contentSize by remember { mutableStateOf<Pair<Float, Float>?>(null) }

        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize = Pair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize ?: return@graphicsLayer
            val icenterX = centerX * size.first
            val icenterY = centerY * size.second

            val flareShaderBuilder = RuntimeShaderBuilder(this@FlareFilter.effect)
            flareShaderBuilder.uniform("icenter", icenterX, icenterY)
            flareShaderBuilder.uniform("radius", radius)
            flareShaderBuilder.uniform("baseAmount", baseAmount)
            flareShaderBuilder.uniform("ringAmount", ringAmount)
            flareShaderBuilder.uniform("rayAmount", rayAmount)
            flareShaderBuilder.uniform("flareColor", color.red, color.green, color.blue)
            flareShaderBuilder.uniform("ringWidth", ringWidth)
            flareShaderBuilder.uniform("linearCoeff", linear)
            flareShaderBuilder.uniform("gaussCoeff", gauss)
            flareShaderBuilder.uniform("mixFactor", mixFactor)
            flareShaderBuilder.uniform("falloff", falloff)
            renderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = flareShaderBuilder,
                shaderName = "content",
                input = null
            ).asComposeRenderEffect()
            clip = true
        }
    }
}
