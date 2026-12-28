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
import org.intellij.lang.annotations.Language
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.pushingpixels.aurora.filters.composite.FloatPair

// This is a modified version of the original source code by Jerry Huxtable
// available under the MIT license. See the full license under resources/Filters.license.

/** A simple embossing filter that replicates the JH-Labs BumpFilter. */
object BumpFilter : SizeAwareFilter {
    override val effect: RuntimeEffect by lazy {
        @Language("GLSL")
        val shaderDesc = """
            uniform shader content;
            uniform vec2 imageSize;
            half4 main(vec2 fragcoord) {
                vec2 minCoord = vec2(0.5);
                vec2 maxCoord = max(imageSize - minCoord, minCoord);

                half4 topLeft = content.eval(clamp(fragcoord + vec2(-1.0, -1.0), minCoord, maxCoord));
                half4 top = content.eval(clamp(fragcoord + vec2(0.0, -1.0), minCoord, maxCoord));
                half4 left = content.eval(clamp(fragcoord + vec2(-1.0, 0.0), minCoord, maxCoord));
                half4 center = content.eval(clamp(fragcoord, minCoord, maxCoord));
                half4 right = content.eval(clamp(fragcoord + vec2(1.0, 0.0), minCoord, maxCoord));
                half4 bottom = content.eval(clamp(fragcoord + vec2(0.0, 1.0), minCoord, maxCoord));
                half4 bottomRight = content.eval(clamp(fragcoord + vec2(1.0, 1.0), minCoord, maxCoord));

                half4 result = clamp(-topLeft - top - left + center + right + bottom + bottomRight,
                    half4(0.0), half4(1.0));
                return half4(min(result.rgb, half3(result.a)), result.a);
            }
        """
        RuntimeEffect.makeForShader(shaderDesc)
    }

    fun imageFilter(size: FloatPair): ImageFilter {
        val shaderBuilder = RuntimeShaderBuilder(this.effect)
        configureUniforms(shaderBuilder, size)

        return ImageFilter.makeRuntimeShader(
            runtimeShaderBuilder = shaderBuilder,
            shaderName = "content",
            input = null
        )
    }

    @Composable
    fun effectModifier(): Modifier {
        return sizeAwareEffectModifier { size -> imageFilter(size) }
    }

    fun configureUniforms(
        shaderBuilder: RuntimeShaderBuilder,
        size: FloatPair
    ) {
        shaderBuilder.uniform("imageSize", size.first, size.second)
    }
}
