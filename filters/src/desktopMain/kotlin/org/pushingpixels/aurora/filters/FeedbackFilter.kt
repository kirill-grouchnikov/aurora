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
import androidx.compose.ui.graphics.RenderEffect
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

/** A filter that creates a feedback effect by repeatedly transforming and compositing the image. */
object FeedbackFilter : Filter {
    private const val MAX_ITERATIONS = 64

    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float translationDistance;
            uniform float angle;
            uniform float rotation;
            uniform float zoom;
            uniform float startAlpha;
            uniform float endAlpha;
            uniform float iterations;
            uniform vec2 center;

            half4 main(vec2 fragcoord) {
                half4 result = content.eval(fragcoord);
                int iterationCount = int(iterations);
                if (iterationCount <= 0) return result;

                float translateX = translationDistance * cos(angle);
                float translateY = -translationDistance * sin(angle);
                float scale = exp(zoom);
                float cosRotation = cos(rotation);
                float sinRotation = sin(rotation);
                vec2 sourceCoord = fragcoord;

                for (int i = 0; i < $MAX_ITERATIONS; i++) {
                    if (i >= iterationCount) break;

                    vec2 relative = sourceCoord - center - vec2(translateX, translateY);
                    sourceCoord = center + vec2(
                        cosRotation * relative.x + sinRotation * relative.y,
                        -sinRotation * relative.x + cosRotation * relative.y
                    ) / scale;

                    half4 overlay = content.eval(sourceCoord);
                    float alpha = iterationCount > 1
                        ? mix(startAlpha, endAlpha, float(i) / float(iterationCount - 1))
                        : startAlpha;
                    float overlayAlpha = float(overlay.a) * alpha;
                    result = half4(
                        overlay.rgb * alpha + result.rgb * (1.0 - overlayAlpha),
                        overlayAlpha + float(result.a) * (1.0 - overlayAlpha)
                    );
                }

                return result;
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    /**
     * Constructs an [ImageFilter] for the feedback effect.
     *
     * @param size the content size (width, height) used to compute the effect center
     * @param distance translation distance per iteration in pixels
     * @param angle translation angle in radians
     * @param rotation rotation per iteration in radians
     * @param zoom exponential scale amount per iteration
     * @param startAlpha overlay opacity on the first iteration, in the range 0-1
     * @param endAlpha overlay opacity on the last iteration, in the range 0-1
     * @param iterations number of feedback iterations, in the range 0-64
     * @param centerX effect center as a fraction of image width
     * @param centerY effect center as a fraction of image height
     */
    fun imageFilter(
        size: FloatPair,
        distance: Float = 0f,
        angle: Float = 0f,
        rotation: Float = 0f,
        zoom: Float = 0f,
        startAlpha: Float = 1f,
        endAlpha: Float = 1f,
        iterations: Int = 0,
        centerX: Float = 0.5f,
        centerY: Float = 0.5f
    ): ImageFilter {
        val builder = makeShaderBuilder(
            size, distance, angle, rotation, zoom, startAlpha, endAlpha, iterations, centerX, centerY
        )
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        )
    }

    fun renderEffect(
        size: FloatPair,
        distance: Float = 0f,
        angle: Float = 0f,
        rotation: Float = 0f,
        zoom: Float = 0f,
        startAlpha: Float = 1f,
        endAlpha: Float = 1f,
        iterations: Int = 0,
        centerX: Float = 0.5f,
        centerY: Float = 0.5f
    ): RenderEffect = imageFilter(
        size, distance, angle, rotation, zoom, startAlpha, endAlpha, iterations, centerX, centerY
    ).asComposeRenderEffect()

    @Composable
    fun effectModifier(
        distance: Float = 0f,
        angle: Float = 0f,
        rotation: Float = 0f,
        zoom: Float = 0f,
        startAlpha: Float = 1f,
        endAlpha: Float = 1f,
        iterations: Int = 0,
        centerX: Float = 0.5f,
        centerY: Float = 0.5f
    ): Modifier {
        val contentSize = remember { mutableStateOf<FloatPair?>(null) }
        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize.value = FloatPair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize.value ?: return@graphicsLayer
            val builder = makeShaderBuilder(
                size,
                distance, angle, rotation, zoom, startAlpha, endAlpha, iterations, centerX, centerY
            )
            renderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = builder,
                shaderName = "content",
                input = null
            ).asComposeRenderEffect()
            clip = true
        }
    }

    private fun makeShaderBuilder(
        size: FloatPair,
        distance: Float,
        angle: Float,
        rotation: Float,
        zoom: Float,
        startAlpha: Float,
        endAlpha: Float,
        iterations: Int,
        centerX: Float,
        centerY: Float
    ): RuntimeShaderBuilder {
        return RuntimeShaderBuilder(this.effect).apply {
            configureUniforms(this, size, distance, angle, rotation, zoom, startAlpha, endAlpha, iterations, centerX, centerY)
        }
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        distance: Float = 0f,
        angle: Float = 0f,
        rotation: Float = 0f,
        zoom: Float = 0f,
        startAlpha: Float = 1f,
        endAlpha: Float = 1f,
        iterations: Int = 0,
        centerX: Float = 0.5f,
        centerY: Float = 0.5f
    ) {
        require(iterations in 0..MAX_ITERATIONS) {
            "iterations must be between 0 and $MAX_ITERATIONS"
        }
        require(startAlpha in 0f..1f && endAlpha in 0f..1f) {
            "startAlpha and endAlpha must be between 0 and 1"
        }
        shaderBuilder.uniform("translationDistance", distance)
        shaderBuilder.uniform("angle", angle)
        shaderBuilder.uniform("rotation", rotation)
        shaderBuilder.uniform("zoom", zoom)
        shaderBuilder.uniform("startAlpha", startAlpha)
        shaderBuilder.uniform("endAlpha", endAlpha)
        shaderBuilder.uniform("iterations", iterations.toFloat())
        shaderBuilder.uniform("center", centerX * size.first, centerY * size.second)
    }
}