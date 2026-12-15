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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

/**
 * A filter which creates a rubber-stamp type of effect by performing a thresholded Gaussian blur.
 * Replicates the JH-Labs StampFilter.
 *
 * The algorithm first blurs the source image with a Gaussian kernel whose radius is controlled
 * by the [radius] parameter, then thresholds each pixel's brightness (R+G+B sum) to produce
 * a high-contrast stamp effect. The [threshold] controls the cutoff point and [softness]
 * controls the transition width via smoothstep.
 *
 * @param threshold the brightness threshold in the range 0..1 (default 0.5f)
 * @param softness the edge softness in the range 0..1 (default 0f)
 * @param radius the Gaussian blur radius in pixels (default 5)
 * @param white the color for pixels above the upper threshold (default white)
 * @param black the color for pixels below the lower threshold (default black)
 */
object StampFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader blurred;
            uniform float threshold;
            uniform float softness;
            uniform half3 white;
            uniform half3 black;
            half4 main(vec2 fragcoord) {
                vec4 blurredContent = blurred.eval(fragcoord);
                float blurR = blurredContent.r;
                float blurG = blurredContent.g;
                float blurB = blurredContent.b;
                
                // Threshold the blurred brightness, matching JH-Labs logic
                half l = 0.2126 * blurR + 0.7152 * blurG + 0.0722 * blurB;
                half lowerThreshold = (threshold - softness * 0.5);
                half upperThreshold = (threshold + softness * 0.5);
                float f = smoothstep(lowerThreshold, upperThreshold, l);
                
                half3 rgb = mix(black, white, f);
                half4 orig = content.eval(fragcoord);
                return half4(rgb, orig.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        threshold: Float = 0.5f,
        softness: Float = 0f,
        radius: Float = 5f,
        white: Color = Color.White,
        black: Color = Color.Black
    ): ImageFilter {
        val stampShaderBuilder = RuntimeShaderBuilder(this@StampFilter.effect)
        configureUniforms(stampShaderBuilder, threshold, softness, radius, white, black)

        val blurImageFilter = ImageFilter.makeBlur(
            sigmaX = radius, sigmaY = radius, mode = FilterTileMode.DECAL)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = stampShaderBuilder,
            shaderNames = arrayOf("content", "blurred"),
            inputs = arrayOf(null, blurImageFilter)
        )
    }

    @Composable
    fun effectModifier(
        threshold: Float = 0.5f,
        softness: Float = 0f,
        radius: Float = 5f,
        white: Color = Color.White,
        black: Color = Color.Black
    ): Modifier {
        return Modifier
            .graphicsLayer {
                val stampShaderBuilder = RuntimeShaderBuilder(this@StampFilter.effect)
                configureUniforms(stampShaderBuilder, threshold, softness, radius, white, black)

                val blurImageFilter = ImageFilter.makeBlur(
                    sigmaX = radius, sigmaY = radius, mode = FilterTileMode.DECAL)

                renderEffect = ImageFilter.makeRuntimeShader(
                    runtimeShaderBuilder = stampShaderBuilder,
                    shaderNames = arrayOf("content", "blurred"),
                    inputs = arrayOf(null, blurImageFilter)
                ).asComposeRenderEffect()
                clip = true
            }
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        threshold: Float = 0.5f,
        softness: Float = 0f,
        radius: Float = 5f,
        white: Color = Color.White,
        black: Color = Color.Black
    ) {
        shaderBuilder.uniform("threshold", threshold)
        shaderBuilder.uniform("softness", softness)
        shaderBuilder.uniform("radius", radius)
        shaderBuilder.uniform("white", white.red, white.green, white.blue)
        shaderBuilder.uniform("black", black.red, black.green, black.blue)
    }
}
