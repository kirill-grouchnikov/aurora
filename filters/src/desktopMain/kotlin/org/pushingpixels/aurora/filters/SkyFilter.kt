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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

/**
 * A filter which generates a sky with clouds, sun glow, and atmospheric haze.
 * Replicates the JH-Labs SkyFilter.
 *
 * @param scale the scale of the cloud pattern (default 0.1f)
 * @param stretch the vertical stretch of the cloud pattern (default 1.0f)
 * @param angle the rotation angle of the cloud pattern (default 0.0f)
 * @param amount the cloud overlay intensity (default 1.0f)
 * @param H the H parameter for FBM (default 1.0f)
 * @param octaves the number of FBM octaves (default 8.0f)
 * @param lacunarity the FBM lacunarity (default 2.0f)
 * @param gain the exposure gain (default 1.0f)
 * @param bias the FBM bias (default 0.6f)
 * @param cloudCover the cloud cover threshold (default 0.5f)
 * @param cloudSharpness the cloud edge sharpness (default 0.5f)
 * @param time the time offset for animation (default 0.3f)
 * @param glow the sun glow intensity (default 0.5f)
 * @param glowFalloff the sun glow falloff exponent (default 0.5f)
 * @param haziness the atmospheric haziness (default 0.96f)
 * @param t the time offset for noise animation (default 0.0f)
 * @param sunColor the sun color as 0xRRGGBB (default 0xFFFFFFFF white)
 * @param sunAzimuth the sun horizontal position 0-1 (default 0.5f)
 * @param sunElevation the sun vertical position 0-1 (default 0.5f)
 * @param windSpeed the wind speed affecting cloud movement (default 0.0f)
 * @param cameraAzimuth the camera azimuth angle (default 0.0f)
 * @param cameraElevation the camera elevation angle (default 0.0f)
 * @param fov the field of view (default 1.0f)
 */
object SkyFilter : Filter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform float scale;
            uniform float stretch;
            uniform float angle;
            uniform float amount;
            uniform float H;
            uniform float octaves;
            uniform float lacunarity;
            uniform float gain;
            uniform float bias;
            uniform float cloudCover;
            uniform float cloudSharpness;
            uniform float time;
            uniform float glow;
            uniform float glowFalloff;
            uniform float haziness;
            uniform float t;
            uniform half3 sunColor;
            uniform float sunAzimuth;
            uniform float sunElevation;
            uniform float windSpeed;
            uniform float cameraAzimuth;
            uniform float cameraElevation;
            uniform float fov;
            uniform vec2 imageSize;
            $NoiseFunc
            float noise3(vec3 p) {
                // Simple 3D value noise using hash
                vec3 i = floor(p);
                vec3 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float n = i.x + i.y * 157.0 + 113.0 * i.z;
                float a = fract(sin(n) * 43758.5453);
                float b = fract(sin(n + 1.0) * 43758.5453);
                float c = fract(sin(n + 157.0) * 43758.5453);
                float d = fract(sin(n + 158.0) * 43758.5453);
                float e = fract(sin(n + 113.0) * 43758.5453);
                float f2 = fract(sin(n + 114.0) * 43758.5453);
                float g = fract(sin(n + 270.0) * 43758.5453);
                float h = fract(sin(n + 271.0) * 43758.5453);
                float v1 = mix(mix(mix(a, b, f.x), mix(c, d, f.x), f.y), mix(mix(e, f2, f.x), mix(g, h, f.x), f.y), f.z);
                return v1;
            }
            float evaluate(float x, float y, float timeT) {
                float value = 0.0;
                // to prevent cascading effects
                x += 371.0;
                y += 529.0;
                int intOctaves = int(octaves);
                float frequency = 1.0;
                for (int i = 0; i <= 10; i++) {
                    if (i > intOctaves) {
                        break;
                    }
                    float exponent = pow(2.0, -float(i));
                    value += noise3(vec3(x, y, timeT)) * exponent;
                    x *= lacunarity;
                    y *= lacunarity;
                    frequency *= lacunarity;
                }
                float remainder = octaves - float(intOctaves);
                if (remainder > 0.0) {
                    int idx = intOctaves;
                    float exponent = pow(2.0, -float(idx));
                    value += remainder * noise3(vec3(x, y, timeT)) * exponent;
                }
                return value;
            }
            half4 main(vec2 fragcoord) {
                float width = imageSize.x;
                float height = imageSize.y;
                float x = fragcoord.x;
                float y = fragcoord.y;

                // Sky gradient background (approximation of SkyColors.png lookup)
                float fy = y / height;
                // Time-based sky color index
                int tIdx = int(63.0 * time);
                // Approximate sky gradient based on time of day
                half3 skyTop, skyBottom;
                if (tIdx < 16) {
                    // Night to dawn
                    skyTop = half3(0.02, 0.02, 0.08);
                    skyBottom = half3(0.1, 0.05, 0.15);
                } else if (tIdx < 32) {
                    // Dawn to day
                    skyTop = half3(0.2, 0.4, 0.8);
                    skyBottom = half3(0.6, 0.7, 0.9);
                } else if (tIdx < 48) {
                    // Day to dusk
                    skyTop = half3(0.15, 0.3, 0.6);
                    skyBottom = half3(0.8, 0.4, 0.2);
                } else {
                    // Dusk to night
                    skyTop = half3(0.05, 0.05, 0.15);
                    skyBottom = half3(0.15, 0.08, 0.1);
                }
                half3 sky = mix(skyBottom, skyTop, fy);
                half r = sky.r;
                half g = sky.g;
                half b = sky.b;

                // FOV distortion
                float fx = x / width;
                float ny = tan(fov * fy * 3.14159265 * 0.5);
                float nx = (fx - 0.5) * (1.0 + ny);
                ny += t * windSpeed;

                // Scale and stretch
                nx /= scale;
                ny /= scale * stretch;

                // FBM noise for clouds
                float f = evaluate(nx, ny, t);
                // Normalize to 0..1
                f = (f + 1.23) / 2.46;

                // Cloud cover
                float c = f - cloudCover;
                if (c < 0.0) c = 0.0;
                float cloudAlpha = 1.0 - pow(cloudSharpness, c);

                // Sun glow
                float centreX = width * sunAzimuth;
                float centreY = height * sunElevation;
                float dx = x - centreX;
                float dy = y - centreY;
                float distance2 = dx * dx + dy * dy;
                distance2 = pow(distance2, glowFalloff);
                float sun = 10.0 * exp(-distance2 * glow * 0.1);

                // Sun glow onto sky
                r += sun * sunColor.r;
                g += sun * sunColor.g;
                b += sun * sunColor.b;

                // Clouds get darker as they get thicker
                float ca = (1.0 - cloudAlpha * cloudAlpha * cloudAlpha * cloudAlpha) * amount;
                float cloudR = sunColor.r * ca;
                float cloudG = sunColor.g * ca;
                float cloudB = sunColor.b * ca;

                // Apply haziness
                float haze = pow(haziness, 100.0 * fy * fy);
                cloudAlpha *= haze;

                // Composite clouds on sky
                float iCloudAlpha = 1.0 - cloudAlpha;
                r = iCloudAlpha * r + cloudAlpha * cloudR;
                g = iCloudAlpha * g + cloudAlpha * cloudG;
                b = iCloudAlpha * b + cloudAlpha * cloudB;

                // Exposure
                float exposure = gain;
                r = 1.0 - exp(-r * exposure);
                g = 1.0 - exp(-g * exposure);
                b = 1.0 - exp(-b * exposure);

                return half4(clamp(r, 0.0, 1.0), clamp(g, 0.0, 1.0), clamp(b, 0.0, 1.0), 1.0);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        scale: Float = 0.1f,
        stretch: Float = 1.0f,
        angle: Float = 0.0f,
        amount: Float = 1.0f,
        H: Float = 1.0f,
        octaves: Float = 8.0f,
        lacunarity: Float = 2.0f,
        gain: Float = 1.0f,
        bias: Float = 0.6f,
        cloudCover: Float = 0.5f,
        cloudSharpness: Float = 0.5f,
        time: Float = 0.3f,
        glow: Float = 0.5f,
        glowFalloff: Float = 0.5f,
        haziness: Float = 0.96f,
        t: Float = 0.0f,
        sunColor: Int = -1,
        sunAzimuth: Float = 0.5f,
        sunElevation: Float = 0.5f,
        windSpeed: Float = 0.0f,
        cameraAzimuth: Float = 0.0f,
        cameraElevation: Float = 0.0f,
        fov: Float = 1.0f
    ): ImageFilter {
        val builder = RuntimeShaderBuilder(effect)
        configureUniforms(
            builder, size, scale, stretch, angle, amount, H, octaves, lacunarity, gain, bias,
            cloudCover, cloudSharpness, time, glow, glowFalloff, haziness, t, sunColor,
            sunAzimuth, sunElevation, windSpeed, cameraAzimuth, cameraElevation, fov
        )
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = builder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(
        scale: Float = 0.1f,
        stretch: Float = 1.0f,
        angle: Float = 0.0f,
        amount: Float = 1.0f,
        H: Float = 1.0f,
        octaves: Float = 8.0f,
        lacunarity: Float = 2.0f,
        gain: Float = 1.0f,
        bias: Float = 0.6f,
        cloudCover: Float = 0.5f,
        cloudSharpness: Float = 0.5f,
        time: Float = 0.3f,
        glow: Float = 0.5f,
        glowFalloff: Float = 0.5f,
        haziness: Float = 0.96f,
        t: Float = 0.0f,
        sunColor: Int = -1,
        sunAzimuth: Float = 0.5f,
        sunElevation: Float = 0.5f,
        windSpeed: Float = 0.0f,
        cameraAzimuth: Float = 0.0f,
        cameraElevation: Float = 0.0f,
        fov: Float = 1.0f,
        imageWidth: Float = 640f,
        imageHeight: Float = 480f
    ): Modifier {
        val contentSize = remember { mutableStateOf<FloatPair?>(null) }
        val sizeChangedModifier = Modifier.onSizeChanged { newSize ->
            contentSize.value = FloatPair(newSize.width.toFloat(), newSize.height.toFloat())
        }

        return sizeChangedModifier.graphicsLayer {
            val size = contentSize.value ?: return@graphicsLayer
            val builder = RuntimeShaderBuilder(effect)
            configureUniforms(
                builder, size, scale, stretch, angle, amount, H, octaves, lacunarity, gain, bias,
                cloudCover, cloudSharpness, time, glow, glowFalloff, haziness, t, sunColor,
                sunAzimuth, sunElevation, windSpeed, cameraAzimuth, cameraElevation, fov
            )
            val renderEffect: RenderEffect = ImageFilter.makeRuntimeShader(
                runtimeShaderBuilder = builder,
                shaderName = "content",
                input = null
            ).asComposeRenderEffect()
            this.renderEffect = renderEffect
            clip = true
        }
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        scale: Float = 0.1f,
        stretch: Float = 1.0f,
        angle: Float = 0.0f,
        amount: Float = 1.0f,
        H: Float = 1.0f,
        octaves: Float = 8.0f,
        lacunarity: Float = 2.0f,
        gain: Float = 1.0f,
        bias: Float = 0.6f,
        cloudCover: Float = 0.5f,
        cloudSharpness: Float = 0.5f,
        time: Float = 0.3f,
        glow: Float = 0.5f,
        glowFalloff: Float = 0.5f,
        haziness: Float = 0.96f,
        t: Float = 0.0f,
        sunColor: Int = -1,
        sunAzimuth: Float = 0.5f,
        sunElevation: Float = 0.5f,
        windSpeed: Float = 0.0f,
        cameraAzimuth: Float = 0.0f,
        cameraElevation: Float = 0.0f,
        fov: Float = 1.0f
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
        shaderBuilder.uniform("cloudCover", cloudCover)
        shaderBuilder.uniform("cloudSharpness", cloudSharpness)
        shaderBuilder.uniform("time", time)
        shaderBuilder.uniform("glow", glow)
        shaderBuilder.uniform("glowFalloff", glowFalloff)
        shaderBuilder.uniform("haziness", haziness)
        shaderBuilder.uniform("t", t)
        shaderBuilder.uniform(
            "sunColor",
            ((sunColor shr 16) and 0xFF) / 255f,
            ((sunColor shr 8) and 0xFF) / 255f,
            (sunColor and 0xFF) / 255f
        )
        shaderBuilder.uniform("sunAzimuth", sunAzimuth)
        shaderBuilder.uniform("sunElevation", sunElevation)
        shaderBuilder.uniform("windSpeed", windSpeed)
        shaderBuilder.uniform("cameraAzimuth", cameraAzimuth)
        shaderBuilder.uniform("cameraElevation", cameraElevation)
        shaderBuilder.uniform("fov", fov)
        shaderBuilder.uniform("imageSize", size.first, size.second)
    }
}
