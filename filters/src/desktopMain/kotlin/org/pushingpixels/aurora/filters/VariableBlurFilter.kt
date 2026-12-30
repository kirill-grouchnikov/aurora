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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.pushingpixels.aurora.filters.composite.FloatPair
import org.pushingpixels.aurora.filters.utility.createImageBitmapFromArgb

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/** A separable box blur whose radius can vary at each pixel. */
fun interface BlurMask {
    fun blurRadiusAt(x: Int, y: Int, width: Int, height: Int): Float
}

object VariableBlurFilter : SizeAwareFilter {
    private const val MaxRadius = 100

    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform shader blurRadius;
            uniform vec2 contentSize;
            uniform vec2 direction;

            half4 main(vec2 fragcoord) {
                int radius = int(floor(blurRadius.eval(fragcoord).r * 255.0 + 0.5));
                float4 sum = float4(0.0);
                float count = 0.0;
                vec2 maxCoord = max(contentSize - vec2(0.5), vec2(0.5));

                for (int offset = -100; offset <= 100; offset++) {
                    if (offset >= -radius && offset <= radius) {
                        vec2 sampleCoord = clamp(
                            fragcoord + direction * float(offset), vec2(0.5), maxCoord);
                        sum += float4(content.eval(sampleCoord)) * 255.0;
                        count += 1.0;
                    }
                }

                return half4(floor(sum / count) / 255.0);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(
        size: FloatPair,
        blurMask: BlurMask
    ): ImageFilter {
        val horizontalShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(horizontalShaderBuilder, size, blurMask)
        val horizontalImageFilter = ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = horizontalShaderBuilder,
            shaderName = "content",
            input = null
        )

        val verticalShaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(verticalShaderBuilder, size, blurMask)
        verticalShaderBuilder.uniform("direction", 0f, 1f)
        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = verticalShaderBuilder,
            shaderName = "content",
            input = horizontalImageFilter
        )
    }

    @Composable
    fun effectModifier(blurMask: BlurMask): Modifier =
        sizeAwareEffectModifier { size -> imageFilter(size, blurMask) }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair,
        blurMask: BlurMask
    ) {
        val width = size.first.toInt().coerceAtLeast(1)
        val height = size.second.toInt().coerceAtLeast(1)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val radius = blurMask.blurRadiusAt(x, y, width, height).toInt().coerceIn(0, MaxRadius)
                val gray = 0xff000000.toInt() or (radius shl 16) or (radius shl 8) or radius
                pixels[y * width + x] = gray
            }
        }

        val radiusBitmap: ImageBitmap = createImageBitmapFromArgb(pixels, width, height)
        shaderBuilder.child("blurRadius", radiusBitmap.toSkiaShader())
        shaderBuilder.uniform("contentSize", width.toFloat(), height.toFloat())
        shaderBuilder.uniform("direction", 1f, 0f)
    }

    private fun ImageBitmap.toSkiaShader(): Shader {
        val skiaImage = Image.makeFromBitmap(asSkiaBitmap())
        return skiaImage.makeShader(
            tmx = FilterTileMode.CLAMP,
            tmy = FilterTileMode.CLAMP,
            sampling = SamplingMode.DEFAULT
        )
    }
}
