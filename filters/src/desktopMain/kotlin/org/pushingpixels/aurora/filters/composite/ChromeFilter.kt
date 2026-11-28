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
package org.pushingpixels.aurora.filters.composite

import androidx.compose.ui.graphics.Color

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/**
 * Material properties for lighting calculations in [ChromeFilter].
 * Replicates the JH-Labs LightFilter.Material.
 *
 * @param diffuseColor diffuse color (default gray)
 * @param specularColor specular color (default white)
 * @param ambientIntensity ambient light intensity (0-1, default 0.5)
 * @param diffuseReflectivity diffuse reflectivity (0-1, default 1.0)
 * @param specularReflectivity specular reflectivity (0-1, default 1.0)
 * @param highlight specular highlight exponent (default 3.0)
 * @param reflectivity environment reflectivity (0-1, default 0.0)
 * @param opacity material opacity (0-1, default 1.0)
 */
data class  Material(
    val diffuseColor: Color = Color.Gray,
    val specularColor: Color = Color.White,
    val ambientIntensity: Float = 0.5f,
    val diffuseReflectivity: Float = 1.0f,
    val specularReflectivity: Float = 1.0f,
    val highlight: Float = 3.0f,
    val reflectivity: Float = 0.0f,
    val opacity: Float = 1.0f
) {
    /** Extract the RGB components (0-1) from the Color. */
    val diffuseRGB: FloatArray
        get() = floatArrayOf(diffuseColor.red, diffuseColor.green, diffuseColor.blue)

    /** Extract the RGB components (0-1) from the Color. */
    val specularRGB: FloatArray
        get() = floatArrayOf(specularColor.red, specularColor.green, specularColor.blue)
}

/**
 * Light type for [Light].
 */
enum class LightType {
    AMBIENT, DISTANT, POINT, SPOT
}

/**
 * Bump shape transformation for [ChromeFilter].
 * Replicates the JH-Labs LightFilter bumpShape options.
 */
enum class BumpShape {
    /** No transformation (default). */
    NONE,
    /** Smooth step: raises values above 0.45-0.55 range, suppresses below. */
    SMOOTH_STEP,
    /** Clamp minimum: values below 0.5 are raised to 0.5. */
    CLAMP_MIN,
    /** Triangle wave: creates a repeating triangle pattern from the height values. */
    TRIANGLE,
    /** Circle down: creates a concave bevel shape. */
    CIRCLE_DOWN,
    /** Gain: applies a gamma-like contrast adjustment (gain 0.75). */
    GAIN
}

/**
 * A light source for [ChromeFilter] Phong shading.
 * Replicates the JH-Labs LightFilter.Light.
 *
 * @param type light type (ambient, distant, point, spot)
 * @param color light color (default white)
 * @param intensity light intensity (default 1.0)
 * @param azimuth azimuth angle in radians (default ~270°)
 * @param elevation elevation angle in radians (default ~30°)
 * @param focus spotlight focus 0-1, only for SPOT type (default 0.5)
 * @param centreX light center X as proportion of image width (default 0.5)
 * @param centreY light center Y as proportion of image height (default 0.5)
 * @param coneAngle spotlight cone angle in radians, only for SPOT type (default 30°)
 * @param distance light distance from surface, for POINT/SPOT types (default 100.0)
 */
data class Light(
    val type: LightType = LightType.DISTANT,
    val color: Color = Color.White,
    val intensity: Float = 1.0f,
    val azimuth: Float = 270f * 3.14159265f / 180f,
    val elevation: Float = 0.5235987755982988f,
    val focus: Float = 0.5f,
    val centreX: Float = 0.5f,
    val centreY: Float = 0.5f,
    val coneAngle: Float = 3.14159265f / 6f,
    val distance: Float = 100.0f
) {
    /** Extract the RGB components (0-1) from the Color, scaled by intensity. */
    val colorRGB: FloatArray
        get() = floatArrayOf(color.red * intensity, color.green * intensity, color.blue * intensity)

    /** Precomputed cosine of the cone angle for spotlight. */
    val cosConeAngle: Float
        get() = Math.cos(coneAngle.toDouble()).toFloat()

    /** Precomputed light direction vector (normalized). */
    val direction: FloatArray
        get() {
            val lx = Math.cos(azimuth.toDouble()) * Math.cos(elevation.toDouble())
            val ly = Math.sin(azimuth.toDouble()) * Math.cos(elevation.toDouble())
            val lz = Math.sin(elevation.toDouble())
            val len = Math.sqrt(lx * lx + ly * ly + lz * lz).toFloat()
            return floatArrayOf(lx.toFloat() / len, ly.toFloat() / len, lz.toFloat() / len)
        }

    /** Precomputed light position for POINT/SPOT lights, given image dimensions. */
    fun position(width: Float, height: Float): FloatArray {
        val d = direction
        return when (type) {
            LightType.POINT, LightType.SPOT -> {
                floatArrayOf(
                    d[0] * distance + width * centreX,
                    d[1] * distance + height * centreY,
                    d[2] * distance
                )
            }
            else -> floatArrayOf(0f, 0f, 0f)
        }
    }
}
