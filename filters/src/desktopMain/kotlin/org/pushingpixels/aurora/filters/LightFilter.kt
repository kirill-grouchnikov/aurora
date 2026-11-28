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

import org.intellij.lang.annotations.Language
import org.jetbrains.skia.RuntimeEffect

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

// Shared shader functions reused by both LightFilter and ChromeFilter.
import org.pushingpixels.aurora.filters.composite.*

/**
 * A filter which simulates realistic lighting with full Phong shading.
 * Replicates the JH-Labs LightFilter which is the base class of ChromeFilter.
 *
 * The filter applies Phong shading with configurable material properties and multiple
 * light sources, supporting bump mapping, bump softness, and bump shape transformations.
 *
 * @param material material properties for Phong shading
 * @param lights list of light sources (default: one distant light)
 * @param bumpHeight bump map height scale (default 1.0)
 * @param bumpSoftness radius for Gaussian blur preprocessing of the bump map (default 0.0, disabled)
 * @param bumpShape bump height transformation shape (default NONE)
 * @param viewDistance viewer distance from surface for specular calculations (default 10000.0)
 * @param useImageColors if true, use image colors as diffuse; if false, use material diffuseColor
 */
class LightFilter(
    val material: Material = Material(),
    val lights: List<Light> = listOf(Light(type = LightType.DISTANT)),
    val bumpHeight: Float = 1.0f,
    val bumpSoftness: Float = 0f,
    val bumpShape: BumpShape = BumpShape.NONE,
    val viewDistance: Float = 10000.0f,
    val useImageColors: Boolean = false
) : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float materialDiffuseRGB[3];
            uniform float materialSpecularRGB[3];
            uniform float ambientIntensity;
            uniform float diffuseReflectivity;
            uniform float specularReflectivity;
            uniform float highlight;
            uniform float reflectivity;
            uniform float opacity;
            uniform int lightCount;
            uniform float lightTypes[4];  // easier to pass floats in
            uniform float lightColorRGB[4*3];
            uniform float lightDirections[4*3];
            uniform float lightPositions[4*3];
            uniform float lightCosConeAngles[4];
            uniform float lightFocus[4];
            uniform float bumpHeight;
            uniform float bumpSoftness;
            uniform int bumpShape;
            uniform float viewDistance;
            uniform int useImageColors;
            uniform float2 imageSize;

            $applyBumpShapeFn

            $sampleBumpHeightFn

            $computeNormalFn

            $phongShadeFn

            half4 main(vec2 fragcoord) {
                half4 c = content.eval(fragcoord);

                // Compute surface normal from bump map using the original LightFilter algorithm
                half3 normal = computeNormal(fragcoord, imageSize.x, imageSize.y);

                // Viewpoint for specular calculations
                half3 viewpoint = half3(
                    imageSize.x * 0.5 - fragcoord.x,
                    imageSize.y * 0.5 - fragcoord.y,
                    viewDistance
                );

                // Get diffuse color - from image or from material
                half3 diffuseColor;
                if (useImageColors != 0) {
                    diffuseColor = c.rgb;
                } else {
                    diffuseColor = half3(materialDiffuseRGB[0], materialDiffuseRGB[1], materialDiffuseRGB[2]);
                }

                // Specular color from material
                half3 specularColor = half3(materialSpecularRGB[0], materialSpecularRGB[1], materialSpecularRGB[2]);

                // Apply environment reflectivity (simple approximation)
                if (reflectivity > 0.0) {
                    half3 envColor = c.rgb;
                    diffuseColor = mix(diffuseColor, envColor, reflectivity);
                }

                // Phong shading
                half3 result = phongShade(fragcoord, normal, viewpoint, diffuseColor, specularColor);

                return half4(result, c.a * opacity);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

}
