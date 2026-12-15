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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
 * A motion blur filter that simulates linear motion, spin, and zoom blur.
 * Replicates the JH-Labs MotionBlurFilter.
 */
object MotionBlurFilter : Filter {
    private const val MOTION_BLUR_MAX_REPETITIONS = 64

    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float angle;
            uniform float distanceAmount;
            uniform float rotation;
            uniform float zoom;
            uniform vec2 center;
            half4 main(vec2 fragcoord) {
                half4 sum = half4(0);
                float translateX = distanceAmount * cos(angle);
                float translateY = -distanceAmount * sin(angle);
                int repetitions = int(ceil(distanceAmount));
                if (repetitions < 1) repetitions = 1;
                for (int i = 0; i < $MOTION_BLUR_MAX_REPETITIONS; i++) {
                    if (i >= repetitions) break;
                    float f = float(i) / float(repetitions);
                    float s = 1.0 - zoom * f;
                    float rx = -rotation * f;
                    // Transform point relative to center
                    float px = fragcoord.x - center.x + f * translateX;
                    float py = fragcoord.y - center.y + f * translateY;
                    float sx = px * s;
                    float sy = py * s;
                    if (rx != 0.0) {
                        float cr = cos(rx);
                        float sr = sin(rx);
                        float rpx = sx * cr - sy * sr;
                        float rpy = sx * sr + sy * cr;
                        sx = rpx;
                        sy = rpy;
                    }
                    px = sx + center.x;
                    py = sy + center.y;
                    sum += content.eval(vec2(px, py));
                }
                return sum / float(repetitions);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    /**
     * Constructs an [ImageFilter] for the motion blur effect with the given parameters.
     *
     * @param size the content size (width, height) used to compute the center point
     */
    fun imageFilter(
        size: org.pushingpixels.aurora.filters.composite.FloatPair,
        angle: Float = 0f,
        distanceAmount: Float = 1f,
        rotation: Float = 0f,
        zoom: Float = 0f,
        centreX: Float = 0.5f,
        centreY: Float = 0.5f
    ): ImageFilter {
        val motionBlurShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(motionBlurShaderBuilder, size, angle, distanceAmount, rotation, zoom, centreX, centreY)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = motionBlurShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        angle: Float = 0f,
        distanceAmount: Float = 1f,
        rotation: Float = 0f,
        zoom: Float = 0f,
        centreX: Float = 0.5f,
        centreY: Float = 0.5f
    ): Modifier {
        val contentSize = remember { mutableStateOf<FloatPair?>(null) }

        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize.value = FloatPair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize.value ?: return@graphicsLayer
            val motionBlurShaderBuilder = RuntimeShaderBuilder(this@MotionBlurFilter.effect)
            configureUniforms(
                motionBlurShaderBuilder, size, angle, distanceAmount, rotation, zoom, centreX, centreY
            )
            renderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = motionBlurShaderBuilder,
                shaderName = "content",
                input = null
            ).asComposeRenderEffect()
            clip = true
        }
    }


    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        angle: Float = 0f,
        distanceAmount: Float = 1f,
        rotation: Float = 0f,
        zoom: Float = 0f,
        centreX: Float = 0.5f,
        centreY: Float = 0.5f
    ) {
        shaderBuilder.uniform("angle", angle)
        shaderBuilder.uniform("distanceAmount", distanceAmount)
        shaderBuilder.uniform("rotation", rotation)
        shaderBuilder.uniform("zoom", zoom)
        shaderBuilder.uniform("center", centreX * size.first, centreY * size.second)
    }
}
