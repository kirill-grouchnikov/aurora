/*
 * Copyright 2020-2027 Aurora, Kirill Grouchnikov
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
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair
import org.pushingpixels.aurora.filters.utility.makeMultiStopHorizontalGradientShader

/** A filter which produces the effect of light rays shining out of an image. */
object RaysFilter : SizeAwareFilter {
    const val DefaultCentreX = 0.5f
    const val DefaultCentreY = 0.5f
    const val DefaultDistance = 10f
    const val DefaultAngle = 0f
    const val DefaultRotation = 0f
    const val DefaultZoom = 0f
    const val DefaultOpacity = 1f
    const val DefaultThreshold = 0f
    const val DefaultStrength = 0.5f
    private const val MaxMotionBlurSteps = 9
    private const val MaxMotionBlurLevels = MaxMotionBlurSteps - 1

    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader colormap;
            uniform vec2 center;
            uniform float distanceAmount;
            uniform float blurAngle;
            uniform float rotation;
            uniform float zoom;
            uniform float opacity;
            uniform float threshold;
            uniform float strength;
            uniform int raysOnly;
            uniform int useColormap;

            half4 prepareRayColor(vec2 sampleCoord) {
                half4 source = content.eval(sampleCoord);
                float alpha = float(source.a);
                float3 sourceRgb = alpha > 0.0 ? float3(source.rgb) / alpha : float3(0.0);
                sourceRgb = clamp(sourceRgb, float3(0.0), float3(1.0));
                float3 sourceBytes = floor(sourceRgb * 255.0 + 0.5);
                float luminance = sourceBytes.r + sourceBytes.g + sourceBytes.b;
                int threshold3 = int(threshold * 3.0 * 255.0);
                if (luminance < float(threshold3)) {
                    return half4(0.0, 0.0, 0.0, 1.0);
                }
                float gray = floor(luminance / 3.0) / 255.0;
                return half4(gray * alpha, gray * alpha, gray * alpha, alpha);
            }

            vec2 inverseTransform(vec2 coord, float factor, float maxDistance) {
                float stepTranslateX = distanceAmount * cos(blurAngle) * factor / maxDistance;
                float stepTranslateY = -distanceAmount * sin(blurAngle) * factor / maxDistance;
                float stepScale = 1.0001 + zoom * factor / maxDistance;
                float stepRotation = rotation * factor / maxDistance;
                vec2 translated = coord - center - vec2(stepTranslateX, stepTranslateY);
                float cosine = cos(stepRotation);
                float sine = sin(stepRotation);
                vec2 unrotated = vec2(
                    translated.x * cosine + translated.y * sine,
                    -translated.x * sine + translated.y * cosine
                );
                return center + unrotated / stepScale;
            }

            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);
                float imageRadius = length(center);
                float rotationDistance = rotation * imageRadius;
                if (rotationDistance < 0.0) rotationDistance = -rotationDistance;
                float maxDistance = distanceAmount + rotationDistance + zoom * imageRadius;
                float integerMaxDistance = maxDistance > 0.0 ? floor(maxDistance) : 0.0;

                int steps = 0;
                float powerOfTwo = 1.0;
                for (int i = 0; i < $MaxMotionBlurSteps; i++) {
                    if (powerOfTwo < integerMaxDistance) {
                        steps++;
                        powerOfTwo *= 2.0;
                    } else {
                        break;
                    }
                }
                int levels = steps > 0 ? steps - 1 : 0;
                int sampleCount = 1;
                for (int i = 0; i < $MaxMotionBlurLevels; i++) {
                    if (i < levels) sampleCount *= 2;
                }

                half4 rays = half4(0);
                for (int path = 0; path < 256; path++) {
                    if (path >= sampleCount) break;
                    vec2 sampleCoord = fragcoord;
                    for (int stage = 0; stage < $MaxMotionBlurLevels; stage++) {
                        if (stage < levels) {
                            int transformIndex = levels - stage - 1;
                            float factor = pow(2.0, float(transformIndex));
                            float selected = mod(floor(float(path) / factor), 2.0);
                            if (selected > 0.5) {
                                sampleCoord = inverseTransform(sampleCoord, factor, maxDistance);
                            }
                        }
                    }
                    rays += prepareRayColor(sampleCoord);
                }
                rays /= float(sampleCount);

                float rayAlpha = float(rays.a);
                float3 rayRgb = rayAlpha > 0.0 ? float3(rays.rgb) / rayAlpha : float3(0.0);
                float3 premultipliedRayRgb;
                if (useColormap == 1) {
                    float t = (rayRgb.r + rayRgb.g + rayRgb.b) * strength / 3.0;
                    t = clamp(t, 0.0, 1.0);
                    half4 colormapEval = colormap.eval(vec2(t * 256.0, 0.0));
                    premultipliedRayRgb = float3(colormapEval.rgb);
                    rayAlpha = float(colormapEval.a);
                } else {
                    rayRgb = floor(rayRgb * 255.0 * strength) / 255.0;
                    rayRgb = clamp(rayRgb, float3(0.0), float3(1.0));
                    premultipliedRayRgb = rayRgb * rayAlpha;
                }

                if (raysOnly == 1) {
                    return half4(premultipliedRayRgb * opacity, rayAlpha * opacity);
                } else {
                    half3 finalRgb = half3(c.rgb) + half3(premultipliedRayRgb * opacity);
                    finalRgb = clamp(finalRgb, 0.0, 1.0);
                    return half4(finalRgb, c.a);
                }
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        centreX: Float = DefaultCentreX,
        centreY: Float = DefaultCentreY,
        distance: Float = DefaultDistance,
        angle: Float = DefaultAngle,
        rotation: Float = DefaultRotation,
        zoom: Float = DefaultZoom,
        opacity: Float = DefaultOpacity,
        threshold: Float = DefaultThreshold,
        strength: Float = DefaultStrength,
        raysOnly: Boolean = false,
        colors: List<Color>? = null
    ): ImageFilter {
        val shaderBuilder = RuntimeShaderBuilder(effect)
        configureUniforms(
            shaderBuilder, size, centreX, centreY, distance, angle, rotation, zoom,
            opacity, threshold, strength, raysOnly, colors
        )
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = shaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        centreX: Float = DefaultCentreX,
        centreY: Float = DefaultCentreY,
        distance: Float = DefaultDistance,
        angle: Float = DefaultAngle,
        rotation: Float = DefaultRotation,
        zoom: Float = DefaultZoom,
        opacity: Float = DefaultOpacity,
        threshold: Float = DefaultThreshold,
        strength: Float = DefaultStrength,
        raysOnly: Boolean = false,
        colors: List<Color>? = null
    ): Modifier = sizeAwareEffectModifier { size ->
        imageFilter(
            size, centreX, centreY, distance, angle, rotation, zoom,
            opacity, threshold, strength, raysOnly, colors
        )
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        centreX: Float = DefaultCentreX,
        centreY: Float = DefaultCentreY,
        distance: Float = DefaultDistance,
        angle: Float = DefaultAngle,
        rotation: Float = DefaultRotation,
        zoom: Float = DefaultZoom,
        opacity: Float = DefaultOpacity,
        threshold: Float = DefaultThreshold,
        strength: Float = DefaultStrength,
        raysOnly: Boolean = false,
        colors: List<Color>? = null
    ) {
        shaderBuilder.uniform("center", centreX * size.first, centreY * size.second)
        shaderBuilder.uniform("distanceAmount", distance)
        shaderBuilder.uniform("blurAngle", angle)
        shaderBuilder.uniform("rotation", rotation)
        shaderBuilder.uniform("zoom", zoom)
        shaderBuilder.uniform("opacity", opacity)
        shaderBuilder.uniform("threshold", threshold)
        shaderBuilder.uniform("strength", strength)
        shaderBuilder.uniform("raysOnly", if (raysOnly) 1 else 0)
        shaderBuilder.uniform("useColormap", if (colors != null) 1 else 0)
        if (colors != null) {
            shaderBuilder.child("colormap", makeMultiStopHorizontalGradientShader(colors))
        }
    }
}
