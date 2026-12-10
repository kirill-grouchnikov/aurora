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

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

// Shared shader functions reused by both LightFilter and ChromeFilter.
import org.pushingpixels.aurora.filters.composite.*

// Shared shader functions reused by both LightFilter and ChromeFilter.

internal val applyBumpShapeFn = """
            // Apply bump shape transformation to a height value.
            // Replicates the JH-Labs ImageMath functions used in LightFilter bumpShape.
            float applyBumpShape(float v) {
                if (bumpShape == 1) {
                    // SMOOTH_STEP: v *= smoothStep(0.45, 0.55, v)
                    float t = clamp((v - 0.45) / (0.55 - 0.45), 0.0, 1.0);
                    t = t * t * (3.0 - 2.0 * t);
                    v *= t;
                } else if (bumpShape == 2) {
                    // CLAMP_MIN: v = v < 0.5 ? 0.5 : v
                    if (v < 0.5) v = 0.5;
                } else if (bumpShape == 3) {
                    // TRIANGLE: repeating triangle wave, wavelength 1.0
                    v = mod(v, 1.0);
                    v = abs(v - 0.5) * 2.0;
                } else if (bumpShape == 4) {
                    // CIRCLE_DOWN: concave bevel shape, sqrt(1 - (1-v)^2)
                    v = sqrt(max(0.0, 1.0 - (1.0 - v) * (1.0 - v)));
                } else if (bumpShape == 5) {
                    // GAIN: gamma-like contrast adjustment with gain 0.75
                    // gain(a, b) where b=0.75: raises darks, lowers lights toward center
                    float g = 0.75;
                    if (v <= g * g) {
                        v = v * v / (2.0 * g * g - 2.0 * g * v + 1.0);
                    } else {
                        v = 1.0 - (1.0 - v) * (1.0 - v) / (2.0 * (1.0 - g) * (1.0 - g) - 2.0 * (1.0 - g) * (1.0 - v) + 1.0);
                    }
                }
                return v;
            }
""".trimIndent()

internal val sampleBumpHeightFn = """
            // Sample bump height at a pixel, optionally applying Gaussian blur (bumpSoftness).
            // Replicates the JH-Labs LightFilter bumpSoftness preprocessing.
            float sampleBumpHeight(vec2 fragcoord) {
                if (bumpSoftness < 0.5) {
                    // No softness - direct sample
                    float h = length(content.eval(fragcoord).rgb);
                    return applyBumpShape(h);
                }
                // Gaussian-weighted neighborhood sample for softness
                int r = int(ceil(bumpSoftness));
                float sigma = bumpSoftness / 3.0;
                if (sigma < 0.01) sigma = 0.01;
                float sigma22 = 2.0 * sigma * sigma;
                float total = 0.0;
                float sum = 0.0;
                for (int dy = -10; dy <= 10; dy++) {
                    if ((dy < -r) || (dy > r)) {
                        continue;
                    } 
                    for (int dx = -10; dx <= 10; dx++) {
                        if ((dx < -r) || (dx > r)) {
                            continue;
                        } 
                        float dist2 = float(dx * dx + dy * dy);
                        float weight = exp(-dist2 / sigma22);
                        float h = length(content.eval(fragcoord + vec2(dx, dy)).rgb);
                        sum += h * weight;
                        total += weight;
                    }
                }
                float h = sum / total;
                return applyBumpShape(h);
            }
""".trimIndent()

internal val computeNormalFn = """
            // Compute the surface normal from the bump map (image brightness).
            // Replicates the JH-Labs LightFilter algorithm:
            // samples a 3x3 height grid, computes cross products of gradient vectors
            // for up to 4 corner normals, and averages them.
            half3 computeNormal(vec2 fragcoord, float width, float height) {
                // Scale factor for height differences, matching original: |6.0 * bumpHeight|
                float width45 = abs(6.0 * bumpHeight);
                bool invertBumps = bumpHeight < 0.0;

                // Sample the 3x3 height grid (heightWindow equivalent), with optional softness and shape
                // h[y+1][x-1], h[y+1][x], h[y+1][x+1]
                // h[y  ][x-1], h[y  ][x], h[y  ][x+1]
                // h[y-1][x-1], h[y-1][x], h[y-1][x+1]
                float h00 = sampleBumpHeight(fragcoord);
                float hL  = sampleBumpHeight(fragcoord + vec2(-1.0, 0.0));
                float hR  = sampleBumpHeight(fragcoord + vec2(1.0, 0.0));
                float hU  = sampleBumpHeight(fragcoord + vec2(0.0, -1.0));
                float hD  = sampleBumpHeight(fragcoord + vec2(0.0, 1.0));
                float hUL = sampleBumpHeight(fragcoord + vec2(-1.0, -1.0));
                float hUR = sampleBumpHeight(fragcoord + vec2(1.0, -1.0));
                float hDL = sampleBumpHeight(fragcoord + vec2(-1.0, 1.0));
                float hDR = sampleBumpHeight(fragcoord + vec2(1.0, 1.0));

                // Scale heights by width45, matching original
                float m0 = width45 * h00;
                float m1 = width45 * hL;   // left
                float m2 = width45 * hU;   // up
                float m3 = width45 * hR;   // right
                float m4 = width45 * hD;   // down
                float mUL = width45 * hUL; // up-left
                float mUR = width45 * hUR; // up-right
                float mDL = width45 * hDL; // down-left
                float mDR = width45 * hDR; // down-right

                // Check boundary conditions
                bool x0 = fragcoord.x > 0.0;
                bool x1 = fragcoord.x < width - 1.0;
                bool y0 = fragcoord.y > 0.0;
                bool y1 = fragcoord.y < height - 1.0;

                // Calculate four normals using cross products of gradient vectors
                // matching the original LightFilter algorithm
                half3 normal = half3(0.0, 0.0, 0.0);
                int count = 0;

                // Bottom-left corner: vectors to left and down
                if (x0 && y1) {
                    half3 v1 = half3(-1.0, 0.0, m1 - m0);
                    half3 v2 = half3(0.0, 1.0, m4 - m0);
                    half3 n = cross(v1, v2);
                    n = normalize(n);
                    if (n.z < 0.0) n.z = -n.z;
                    normal += n;
                    count++;
                }

                // Top-left corner: vectors to left and up
                if (x0 && y0) {
                    half3 v1 = half3(-1.0, 0.0, m1 - m0);
                    half3 v2 = half3(0.0, -1.0, m2 - m0);
                    half3 n = cross(v1, v2);
                    n = normalize(n);
                    if (n.z < 0.0) n.z = -n.z;
                    normal += n;
                    count++;
                }

                // Top-right corner: vectors to up and right
                if (y0 && x1) {
                    half3 v1 = half3(0.0, -1.0, m2 - m0);
                    half3 v2 = half3(1.0, 0.0, m3 - m0);
                    half3 n = cross(v1, v2);
                    n = normalize(n);
                    if (n.z < 0.0) n.z = -n.z;
                    normal += n;
                    count++;
                }

                // Bottom-right corner: vectors to right and down
                if (x1 && y1) {
                    half3 v1 = half3(1.0, 0.0, m3 - m0);
                    half3 v2 = half3(0.0, 1.0, m4 - m0);
                    half3 n = cross(v1, v2);
                    n = normalize(n);
                    if (n.z < 0.0) n.z = -n.z;
                    normal += n;
                    count++;
                }

                // Average the normals
                if (count > 0) {
                    normal /= float(count);
                } else {
                    // Fallback for edge pixels with no neighbors
                    normal = half3(0.0, 0.0, 1.0);
                }

                // Handle inverted bumps
                if (invertBumps) {
                    normal.x = -normal.x;
                    normal.y = -normal.y;
                }

                return normal;
            }
""".trimIndent()

internal val phongShadeFn = """
            // Phong shade a single pixel with all lights
            half3 phongShade(
                vec2 fragcoord, half3 normal, half3 viewpoint, half3 diffuseColor, half3 specularColor
            ) {
                // Ambient component
                half3 shadedColor = diffuseColor * ambientIntensity;

                for (int i = 0; i < 4; i++) {
                    if (i >= lightCount) {
                        break;
                    }
                    int lightType = int(lightTypes[i]);
                    half3 lightColor = half3(lightColorRGB[i*3], lightColorRGB[i*3+1], lightColorRGB[i*3+2]);
                    half3 lightDir = half3(lightDirections[i*3], lightDirections[i*3+1], lightDirections[i*3+2]);
                    half3 lightPos = half3(lightPositions[i*3], lightPositions[i*3+1], lightPositions[i*3+2]);
                    float lightDistance = lightDistances[i];
                    float cosConeAngle = lightCosConeAngles[i];
                    float spotFocus = lightFocus[i];
                    half3 spotSourceToFragment = half3(0.0);
                    float spotAxialDistance = 0.0;
                    if (lightType == 3) { // SPOT
                        spotSourceToFragment = half3(
                            fragcoord.x - lightPos.x, fragcoord.y - lightPos.y, -lightPos.z
                        );
                        spotAxialDistance = dot(spotSourceToFragment, -lightDir);
                    }

                    // Keep non-DISTANT shading orientation independent of range.
                    half3 L;
                    if (lightType == 0 || lightType == 1 || lightType == 2 || lightType == 3) {
                        // AMBIENT, DISTANT, POINT or SPOT
                        L = lightDir;
                    } else {
                        L = normalize(half3(lightPos.x - fragcoord.x, lightPos.y - fragcoord.y, lightPos.z));
                    }

                    float lightAttenuation = 1.0;
                    if (lightType == 0) { // AMBIENT
                        float dx = lightPos.x - fragcoord.x;
                        float dy = lightPos.y - fragcoord.y;
                        float z = float(lightPos.z);
                        float softening = 1.0;
                        float distanceSquared = dx * dx + dy * dy + z * z;
                        float centerIntensity = z * z + softening * softening;
                        float referenceDistance = 100.0;
                        float attenuationExponent = 0.5 * min(
                            1.0,
                            referenceDistance / max(abs(lightDistance), referenceDistance)
                        );
                        lightAttenuation = pow(
                            centerIntensity / (distanceSquared + softening * softening),
                            attenuationExponent
                        );
                    } else if (lightType == 2) { // POINT
                        float dx = lightPos.x - fragcoord.x;
                        float dy = lightPos.y - fragcoord.y;
                        float z = float(lightPos.z);
                        float softening = 1.0;
                        float distanceSquared = dx * dx + dy * dy + z * z;
                        float centerIntensity = z * z + softening * softening;
                        lightAttenuation = centerIntensity / (distanceSquared + softening * softening);
                    } else if (lightType == 3) { // SPOT
                        // Attenuate according to each fragment's distance along the beam axis.
                        float spotDistance = max(spotAxialDistance, 0.0);
                        float referenceDistance = 100.0;
                        float softening = referenceDistance;
                        float referenceIntensity = referenceDistance * referenceDistance + softening * softening;
                        float distanceSquared = spotDistance * spotDistance + softening * softening;
                        lightAttenuation = sqrt(min(1.0, referenceIntensity / distanceSquared));
                    }

                    float NdotL = dot(normal, L);
                    float diffuseNdotL = NdotL;
                    float smoothNormalResponse = 1.0;
                    if (lightType == 0 || lightType == 2 || lightType == 3) { // AMBIENT, POINT or SPOT
                        // Keep the normal response smooth across the surface horizon.
                        diffuseNdotL = pow(max(0.0, 0.5 * NdotL + 0.5), 2.0);
                        smoothNormalResponse = diffuseNdotL;
                        NdotL = max(NdotL, 0.0);
                    } else if (NdotL < 0.0) {
                        continue;
                    }

                    float spotFactor = 1.0;
                    if (lightType == 3) { // SPOT
                        // The beam points from the source opposite to lightDir.
                        float axialDistance = spotAxialDistance;
                        float coneAngle = acos(clamp(cosConeAngle, -1.0, 1.0));
                        float coneEdge;
                        if (coneAngle < 1.5707) {
                            float edgeAngle = max(coneAngle * 0.15, 0.005);
                            float coneRadius = max(axialDistance, 0.0) * tan(coneAngle);
                            float edgeWidth = max(max(axialDistance, 0.0) * tan(edgeAngle), 1.0);
                            half3 radialOffset = spotSourceToFragment + lightDir * axialDistance;
                            float radialDistance = length(float3(radialOffset));
                            coneEdge = 1.0 - smoothstep(
                                max(coneRadius - edgeWidth, 0.0),
                                coneRadius + edgeWidth,
                                radialDistance
                            );
                            coneEdge *= step(0.0, axialDistance);
                        } else {
                            float sourceDistance = max(length(float3(spotSourceToFragment)), 0.001);
                            float dDotL = axialDistance / sourceDistance;
                            float coneSoftness = max((1.0 - cosConeAngle) * 0.3, 0.005);
                            coneEdge = smoothstep(
                                cosConeAngle - coneSoftness,
                                cosConeAngle + coneSoftness,
                                dDotL
                            );
                        }
                        spotFactor = pow(coneEdge, max(spotFocus * 2.0, 0.01));
                    }

                    // Specular: reflect light around normal
                    half3 R = normalize(2.0 * NdotL * normal - L);
                    half3 V = normalize(viewpoint);
                    float RdotV = dot(R, V);

                    float specular = 0.0;
                    if (RdotV > 0.0) {
                        // Fast approximation to pow(RdotV, highlight)
                        specular = RdotV / (highlight - highlight * RdotV + RdotV);
                    }

                    // Accumulate diffuse and specular
                    half3 diffuseContrib = diffuseColor * diffuseReflectivity * lightColor * diffuseNdotL * lightAttenuation * spotFactor;
                    half3 specularContrib = specularColor * specularReflectivity * lightColor * specular * lightAttenuation * smoothNormalResponse * spotFactor;
                    shadedColor += diffuseContrib + specularContrib;
                }

                return clamp(shadedColor, 0.0, 1.0);
            }
""".trimIndent()

/**
 * A filter which simulates realistic lighting with full Phong shading.
 * Replicates the JH-Labs LightFilter which is the base class of ChromeFilter.
 *
 * The filter applies Phong shading with configurable material properties and multiple
 * light sources, supporting bump mapping, bump softness, and bump shape transformations.
 */
object LightFilter : Filter {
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
            uniform float lightDistances[4];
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

    /**
     * Constructs a Compose [RenderEffect] for the lighting effect with the given content size.
     *
     * @param size the content size (width, height) used for light positions and viewpoint
     * @param material material properties for Phong shading
     * @param lights list of light sources (default: one distant light)
     * @param bumpHeight bump map height scale (default 1.0)
     * @param bumpSoftness radius for Gaussian blur preprocessing of the bump map (default 0.0, disabled)
     * @param bumpShape bump height transformation shape (default NONE)
     * @param viewDistance viewer distance from surface for specular calculations (default 10000.0)
     * @param useImageColors if true, use image colors as diffuse; if false, use material diffuseColor (default true)
     */
    fun renderEffect(
        size: FloatPair,
        material: Material = Material(),
        lights: List<Light> = listOf(Light(type = LightType.DISTANT)),
        bumpHeight: Float = 1.0f,
        bumpSoftness: Float = 0f,
        bumpShape: BumpShape = BumpShape.NONE,
        viewDistance: Float = 10000.0f,
        useImageColors: Boolean = true
    ): RenderEffect = imageFilter(
        size = size,
        material = material,
        lights = lights,
        bumpHeight = bumpHeight,
        bumpSoftness = bumpSoftness,
        bumpShape = bumpShape,
        viewDistance = viewDistance,
        useImageColors = useImageColors
    ).asComposeRenderEffect()

    /**
     * Constructs an [ImageFilter] for the lighting effect with the given content size.
     *
     * @param size the content size (width, height) used for light positions and viewpoint
     * @param material material properties for Phong shading
     * @param lights list of light sources (default: one distant light)
     * @param bumpHeight bump map height scale (default 1.0)
     * @param bumpSoftness radius for Gaussian blur preprocessing of the bump map (default 0.0, disabled)
     * @param bumpShape bump height transformation shape (default NONE)
     * @param viewDistance viewer distance from surface for specular calculations (default 10000.0)
     * @param useImageColors if true, use image colors as diffuse; if false, use material diffuseColor (default true)
     */
    fun imageFilter(
        size: FloatPair,
        material: Material = Material(),
        lights: List<Light> = listOf(Light(type = LightType.DISTANT)),
        bumpHeight: Float = 1.0f,
        bumpSoftness: Float = 0f,
        bumpShape: BumpShape = BumpShape.NONE,
        viewDistance: Float = 10000.0f,
        useImageColors: Boolean = true
    ): ImageFilter {
        val lightShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(
            shaderBuilder = lightShaderBuilder,
            size = size,
            material = material,
            lights = lights,
            bumpHeight = bumpHeight,
            bumpSoftness = bumpSoftness,
            bumpShape = bumpShape,
            viewDistance = viewDistance,
            useImageColors = useImageColors
        )

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = lightShaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    /**
     * Constructs a modifier that applies the lighting effect, updating its uniforms to match the
     * content size.
     *
     * @param material material properties for Phong shading
     * @param lights list of light sources (default: one distant light)
     * @param bumpHeight bump map height scale (default 1.0)
     * @param bumpSoftness radius for Gaussian blur preprocessing of the bump map (default 0.0, disabled)
     * @param bumpShape bump height transformation shape (default NONE)
     * @param viewDistance viewer distance from surface for specular calculations (default 10000.0)
     * @param useImageColors if true, use image colors as diffuse; if false, use material diffuseColor (default true)
     */
    @Composable
    fun effectModifier(
        material: Material = Material(),
        lights: List<Light> = listOf(Light(type = LightType.DISTANT)),
        bumpHeight: Float = 1.0f,
        bumpSoftness: Float = 0f,
        bumpShape: BumpShape = BumpShape.NONE,
        viewDistance: Float = 10000.0f,
        useImageColors: Boolean = true
    ): Modifier {
        val contentSize = remember { mutableStateOf<FloatPair?>(null) }
        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize.value = FloatPair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize.value ?: return@graphicsLayer
            val lightShaderBuilder = RuntimeShaderBuilder(effect)
            configureUniforms(
                shaderBuilder = lightShaderBuilder,
                size = size,
                material = material,
                lights = lights,
                bumpHeight = bumpHeight,
                bumpSoftness = bumpSoftness,
                bumpShape = bumpShape,
                viewDistance = viewDistance,
                useImageColors = useImageColors
            )
            renderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = lightShaderBuilder,
                shaderName = "content",
                input = null
            ).asComposeRenderEffect()
            clip = true
        }
    }

    /**
     * Configures the runtime shader with the lighting parameters and the content size.
     *
     * @param shaderBuilder the runtime shader builder to configure
     * @param size the content size (width, height) used for light positions and viewpoint
     * @param material material properties for Phong shading
     * @param lights list of light sources (default: one distant light)
     * @param bumpHeight bump map height scale (default 1.0)
     * @param bumpSoftness radius for Gaussian blur preprocessing of the bump map (default 0.0, disabled)
     * @param bumpShape bump height transformation shape (default NONE)
     * @param viewDistance viewer distance from surface for specular calculations (default 10000.0)
     * @param useImageColors if true, use image colors as diffuse; if false, use material diffuseColor (default true)
     */
    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        material: Material = Material(),
        lights: List<Light> = listOf(Light(type = LightType.DISTANT)),
        bumpHeight: Float = 1.0f,
        bumpSoftness: Float = 0f,
        bumpShape: BumpShape = BumpShape.NONE,
        viewDistance: Float = 10000.0f,
        useImageColors: Boolean = true
    ) {
        val maxLights = 4
        val activeLights = lights.take(maxLights)

        shaderBuilder.uniform("imageSize", size.first, size.second)
        shaderBuilder.uniform(
            "materialDiffuseRGB",
            material.diffuseRGB[0], material.diffuseRGB[1], material.diffuseRGB[2]
        )
        shaderBuilder.uniform(
            "materialSpecularRGB",
            material.specularRGB[0], material.specularRGB[1], material.specularRGB[2]
        )
        shaderBuilder.uniform("ambientIntensity", material.ambientIntensity)
        shaderBuilder.uniform("diffuseReflectivity", material.diffuseReflectivity)
        shaderBuilder.uniform("specularReflectivity", material.specularReflectivity)
        shaderBuilder.uniform("highlight", material.highlight)
        shaderBuilder.uniform("reflectivity", material.reflectivity)
        shaderBuilder.uniform("opacity", material.opacity)
        shaderBuilder.uniform("lightCount", activeLights.size)

        val lightTypes = FloatArray(maxLights)
        val lightColorRGB = FloatArray(maxLights * 3)
        val lightDirections = FloatArray(maxLights * 3)
        val lightPositions = FloatArray(maxLights * 3)
        val lightDistances = FloatArray(maxLights)
        val lightCosConeAngles = FloatArray(maxLights)
        val lightFocus = FloatArray(maxLights)

        activeLights.forEachIndexed { index, light ->
            lightTypes[index] = light.type.ordinal.toFloat()
            lightDistances[index] = light.distance
            lightCosConeAngles[index] = light.cosConeAngle
            lightFocus[index] = light.focus

            val arrayIndex = index * 3
            val color = light.colorRGB
            val direction = light.direction
            val position = light.position(size.first, size.second)
            for (component in 0..2) {
                lightColorRGB[arrayIndex + component] = color[component]
                lightDirections[arrayIndex + component] = direction[component]
                lightPositions[arrayIndex + component] = position[component]
            }
        }

        shaderBuilder.uniform("lightTypes", lightTypes)
        shaderBuilder.uniform("lightColorRGB", lightColorRGB)
        shaderBuilder.uniform("lightDirections", lightDirections)
        shaderBuilder.uniform("lightPositions", lightPositions)
        shaderBuilder.uniform("lightDistances", lightDistances)
        shaderBuilder.uniform("lightCosConeAngles", lightCosConeAngles)
        shaderBuilder.uniform("lightFocus", lightFocus)
        shaderBuilder.uniform("bumpHeight", bumpHeight)
        shaderBuilder.uniform("bumpSoftness", bumpSoftness)
        shaderBuilder.uniform("bumpShape", bumpShape.ordinal)
        shaderBuilder.uniform("viewDistance", viewDistance)
        shaderBuilder.uniform("useImageColors", if (useImageColors) 1 else 0)
    }
}
