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

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

private const val LENS_BLUR_MAX_R = 25

/**
 * A lens blur filter that simulates out-of-focus lens bokeh.
 * Replicates the JH-Labs LensBlurFilter using a spatial-domain approximation
 * of the original FFT-based polygonal aperture convolution.
 */
object LensBlurFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float radius;
            uniform float bloom;
            uniform float bloomThreshold;
            uniform float angle;
            uniform int sides;

            half4 main(vec2 fragcoord) {
                half4 center = content.eval(fragcoord);

                // Apply bloom: amplify bright pixels above the threshold
                // (threshold is in 0-255 range, matching original Java)
                half3 rgb = center.rgb * 255.0;
                if (rgb.r > bloomThreshold) rgb.r *= bloom;
                if (rgb.g > bloomThreshold) rgb.g *= bloom;
                if (rgb.b > bloomThreshold) rgb.b *= bloom;
                rgb /= 255.0;

                // Compute blur amount based on brightness (brighter = more blur)
                // brightness is in 0-1 range (length of normalized RGB), so use a fixed smoothstep
                float brightness = length(center.rgb);
                float blurAmount = smoothstep(0.0, 1.0, brightness);

                half4 sum = half4(rgb, center.a);
                int count = 1;

                // Polygonal aperture parameters (matching original Java algorithm)
                float polyAngle = 3.14159265 / float(sides);
                float polyScale = 1.0 / cos(polyAngle);
                float rAngle = angle;
                float r2 = radius * radius;

                for (int dy = -$LENS_BLUR_MAX_R; dy <= $LENS_BLUR_MAX_R; dy++) {
                    for (int dx = -$LENS_BLUR_MAX_R; dx <= $LENS_BLUR_MAX_R; dx++) {
                        float d2 = float(dx*dx + dy*dy);
                        if (d2 <= r2) {
                            // Check polygonal aperture shape
                            float f = 1.0;
                            if (sides > 0) {
                                float d = sqrt(d2);
                                float a = atan(float(dy), float(dx)) + rAngle;
                                // mod(a, polyAngle*2) - polyAngle
                                a = mod(a, polyAngle * 2.0) - polyAngle;
                                f = cos(a) * polyScale;
                                if (f * d > radius) f = 0.0;
                            }
                            if (f > 0.0) {
                                half4 sample = content.eval(fragcoord + vec2(float(dx), float(dy)));
                                // Apply bloom to sample
                                half3 srgb = sample.rgb * 255.0;
                                if (srgb.r > bloomThreshold) srgb.r *= bloom;
                                if (srgb.g > bloomThreshold) srgb.g *= bloom;
                                if (srgb.b > bloomThreshold) srgb.b *= bloom;
                                srgb /= 255.0;
                                sum += half4(srgb, sample.a);
                                count++;
                            }
                        }
                    }
                }

                half4 blurred = sum / float(count);
                half3 result = mix(rgb, blurred.rgb, blurAmount);
                return half4(result, center.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        radius: Float = 10f,
        bloom: Float = 2f,
        bloomThreshold: Float = 255f,
        angle: Float = 0f,
        sides: Int = 5
    ): ImageFilter {
        val lensBlurShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(lensBlurShaderBuilder, radius, bloom, bloomThreshold, angle, sides)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = lensBlurShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        radius: Float = 10f,
        bloom: Float = 2f,
        bloomThreshold: Float = 255f,
        angle: Float = 0f,
        sides: Int = 5
    ): Modifier {
        val lensBlurShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(lensBlurShaderBuilder, radius, bloom, bloomThreshold, angle, sides)

        val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = lensBlurShaderBuilder,
            shaderName = "content",
            input = null
        ).asComposeRenderEffect()

        return Modifier.graphicsLayer(renderEffect = renderEffect, clip = true)
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        radius: Float = 10f,
        bloom: Float = 2f,
        bloomThreshold: Float = 255f,
        angle: Float = 0f,
        sides: Int = 5
    ) {
        shaderBuilder.uniform("radius", radius)
        shaderBuilder.uniform("bloom", bloom)
        shaderBuilder.uniform("bloomThreshold", bloomThreshold)
        shaderBuilder.uniform("angle", angle)
        shaderBuilder.uniform("sides", sides)
    }
}
