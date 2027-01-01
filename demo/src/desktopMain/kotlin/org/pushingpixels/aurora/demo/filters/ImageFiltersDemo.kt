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
package org.pushingpixels.aurora.demo.filters

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.*
import org.jetbrains.skia.Image
import org.pushingpixels.aurora.filters.*
import org.pushingpixels.aurora.filters.composite.effectChainModifier
import org.pushingpixels.aurora.filters.utility.createImageBitmapFromArgb
import kotlin.math.PI
import kotlin.math.roundToInt

private object ResourceLoader

private val halftoneMaskMonochromatic = run {
    val width = 300
    val height = 200
    val stripePeriod = 20
    val stripeWidth = 10
    val stripeCyclesX = 13f
    val stripeCyclesY = 5f
    val edgeSoftness = 6f
    val lightGray = 232
    val darkGray = 72
    val pixels = IntArray(width * height) { index ->
        val x = index % width
        val y = index / width
        val phase = ((x * stripeCyclesX / width + y * stripeCyclesY / height) % 1f) * stripePeriod
        val distanceFromStripeCenter = minOf(phase, stripePeriod - phase).toFloat()
        val edgeStart = stripeWidth / 2f - edgeSoftness / 2f
        val edgeEnd = stripeWidth / 2f + edgeSoftness / 2f
        val edge = ((distanceFromStripeCenter - edgeStart) / (edgeEnd - edgeStart)).coerceIn(0f, 1f)
        val lightness = edge * edge * (3f - 2f * edge)
        val gray = (darkGray + (lightGray - darkGray) * lightness).roundToInt()
        0xFF000000.toInt() or (gray shl 16) or (gray shl 8) or gray
    }
    createImageBitmapFromArgb(pixels, width, height)
}

private val halftoneMaskFullColor = run {
    val width = 300
    val height = 200
    val stripePeriod = 12
    val stripeWidth = 6
    val stripeCyclesX = 13f
    val stripeCyclesY = 5f
    val edgeSoftness = 8f
    val lightGray = 232
    val darkGray = 22
    val edgeStart = stripeWidth / 2f - edgeSoftness / 2f
    val edgeEnd = stripeWidth / 2f + edgeSoftness / 2f
    fun stripeGray(phase: Float): Int {
        val distanceFromStripeCenter = minOf(phase, stripePeriod - phase)
        val edge = ((distanceFromStripeCenter - edgeStart) / (edgeEnd - edgeStart)).coerceIn(0f, 1f)
        val lightness = edge * edge * (3f - 2f * edge)
        return (darkGray + (lightGray - darkGray) * lightness).roundToInt()
    }
    val pixels = IntArray(width * height) { index ->
        val x = index % width
        val y = index / width
        val red = stripeGray((y % stripePeriod).toFloat())
        val greenPhase = ((x * stripeCyclesX / width + y * stripeCyclesY / height) % 1f) * stripePeriod
        val blueCycles = x * stripeCyclesX / width - y * stripeCyclesY / height
        val bluePhase = ((blueCycles % 1f + 1f) % 1f) * stripePeriod
        val green = stripeGray(greenPhase)
        val blue = stripeGray(bluePhase)
        0xFF000000.toInt() or (red shl 16) or (green shl 8) or blue
    }
    createImageBitmapFromArgb(pixels, width, height)
}

fun main() = application {
    val state = rememberWindowState(
        placement = WindowPlacement.Floating,
        position = WindowPosition.Aligned(Alignment.Center),
        size = DpSize(1200.dp, 900.dp)
    )

    Window(
        onCloseRequest = ::exitApplication,
        state = state,
        title = "Aurora Filters Demo"
    ) {
        LazyVerticalGrid(
            modifier = Modifier.fillMaxSize(),
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
        ) {
            item {
                OriginalBox()
            }

            item(
                span = { GridItemSpan(maxLineSpan) },
                contentType = "header"
            ) {
                BasicText(
                    text = "Color Adjustment Filters",
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)
                )
            }

            item {
                FilterBox(
                    effectModifier = ChannelMixFilter.effectModifier(
                        blueGreen = 0.0f,
                        redBlue = 1.0f,
                        greenRed = 0.0f,
                        intoR = 1f,
                        intoG = 0f,
                        intoB = 1f
                    ),
                    renderEffectTitle = "Channel mix"
                )
            }

            item {
                FilterBox(
                    effectModifier = ContrastFilter.effectModifier(
                        brightness = 1.1f,
                        contrast = 1.5f
                    ),
                    renderEffectTitle = "Contrast"
                )
            }

            item {
                FilterBox(
                    effectModifier = CurvesFilter.effectModifier(
                        redCurve = Curve().apply { addKnot(0.5f, 0.7f) },
                        greenCurve = Curve().apply { addKnot(0.5f, 0.5f) },
                        blueCurve = Curve().apply {
                            addKnot(0.2f, 0.7f)
                            addKnot(0.8f, 0.3f)
                        }
                    ),
                    renderEffectTitle = "Curves"
                )
            }

            item {
                FilterBox(
                    effectModifier = DiffusionFilter.effectModifier(levels = 6),
                    renderEffectTitle = "Diffusion"
                )
            }

            item {
                FilterBox(
                    effectModifier = DitherFilter.effectModifier(),
                    renderEffectTitle = "Dither"
                )
            }

            item {
                FilterBox(
                    effectModifier = ExposureFilter.effectModifier(exposure = 1.5f),
                    renderEffectTitle = "Exposure"
                )
            }

            item {
                FilterBox(
                    effectModifier = GainFilter.effectModifier(gain = 0.7f, bias = 0.6f),
                    renderEffectTitle = "Gain"
                )
            }

            item {
                FilterBox(
                    effectModifier = GammaFilter.effectModifier(
                        rGamma = 1.5f,
                        gGamma = 1.0f,
                        bGamma = 0.7f
                    ),
                    renderEffectTitle = "Gamma"
                )
            }

            item {
                FilterBox(
                    effectModifier = GrayFilter.effectModifier(),
                    renderEffectTitle = "Gray"
                )
            }

            item {
                FilterBox(
                    effectModifier = GrayscaleFilter.effectModifier(),
                    renderEffectTitle = "Grayscale"
                )
            }

            item {
                FilterBox(
                    effectModifier = HSBAdjustFilter.effectModifier(
                        hFactor = 0.1f,
                        sFactor = 0.2f,
                        bFactor = 0.1f
                    ),
                    renderEffectTitle = "HSB Adjust"
                )
            }

//            item {
//                FilterBox(
//                    effectModifier = InvertAlphaFilter.effectModifier(),
//                    renderEffectTitle = "Invert alpha"
//                )
//            }

            item {
                FilterBox(
                    effectModifier = InvertFilter.effectModifier(),
                    renderEffectTitle = "Invert"
                )
            }

            item {
                FilterBox(
                    effectModifier = LevelsFilter.effectModifier(
                        lowLevel = 0.1f,
                        highLevel = 0.9f,
                        lowOutputLevel = 0.5f,
                        highOutputLevel = 0.8f
                    ),
                    renderEffectTitle = "Levels"
                )
            }

            item {
                FilterBox(
                    effectModifier = LookupFilter.effectModifier(
                        colors = listOf(
                            Color(0xFFFF0000),
                            Color(0xFF0000FF))),
                    renderEffectTitle = "Lookup"
                )
            }

            item {
                FilterBox(
                    effectModifier = MaskFilter.effectModifier(mask = 0xFF00FFFF.toInt()),
                    renderEffectTitle = "Mask"
                )
            }

            item {
                FilterBox(
                    effectModifier = PosterizeFilter.effectModifier(numLevels = 4),
                    renderEffectTitle = "Posterize"
                )
            }

            item {
                FilterBox(
                    effectModifier = RescaleFilter.effectModifier(scale = 2.0f),
                    renderEffectTitle = "Rescale"
                )
            }

            item {
                FilterBox(
                    effectModifier = RGBAdjustFilter.effectModifier(
                        rFactor = 0.7f,
                        gFactor = 0f,
                        bFactor = -0.7f
                    ),
                    renderEffectTitle = "RGB adjust"
                )
            }

            item {
                FilterBox(
                    effectModifier = SolarizeFilter.effectModifier(),
                    renderEffectTitle = "Solarize")
            }

            item {
                FilterBox(
                    effectModifier = ThresholdFilter.effectModifier(
                        lowerThreshold = 70,
                        upperThreshold = 190
                    ),
                    renderEffectTitle = "Threshold"
                )
            }

            item {
                FilterBox(
                    effectModifier = TritoneFilter.effectModifier(
                        shadowColor = Color(0xFF000020),
                        midColor = Color(0xFF204080),
                        highColor = Color(0xFF80A0FF)
                    ),
                    renderEffectTitle = "Tritone"
                )
            }

            item(
                span = { GridItemSpan(maxLineSpan) },
                contentType = "header"
            ) {
                BasicText(
                    text = "Effects Filters",
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)
                )
            }

            item {
                FilterBox(
                    effectModifier = BlockFilter.effectModifier(blockSize = 10),
                    renderEffectTitle = "Block"
                )
            }

            item {
                FilterBox(
                    effectModifier = ChromeFilter.effectModifier(
                        amount = 0.75f,
                        exposure = 0.8f,
                        bumpShape = BumpShape.NONE
                    ),
                    renderEffectTitle = "Chrome"
                )
            }

            item {
                FilterBox(
                    effectModifier = ColorHalftoneFilter.effectModifier(dotRadius = 3.0f),
                    renderEffectTitle = "Color halftone")
            }

            item {
                FilterBox(
                    effectModifier = CrystallizeFilter.effectModifier(
                        scale = 20.0f, edgeThickness = 0.4f, fadeEdges = false
                    ),
                    renderEffectTitle = "Crystallize hexagons"
                )
            }

            item {
                FilterBox(
                    effectModifier = CrystallizeFilter.effectModifier(
                        scale = 30.0f, edgeThickness = 0.4f, fadeEdges = false,
                        gridType = GridType.Octagonal),
                    renderEffectTitle = "Crystallize octagons"
                )
            }

            item {
                FilterBox(
                    effectModifier = EmbossFilter.effectModifier(),
                    renderEffectTitle = "Emboss"
                )
            }

            item {
                FilterBox(
                    effectModifier = FeedbackFilter.effectModifier(
                        centerX = 0.8f,
                        centerY = 0.2f,
                        distance = 0f,
                        angle = 0.0f,
                        rotation = -15.0f * PI.toFloat() / 180.0f,
                        zoom = -0.2f,
                        startAlpha = 1.0f,
                        endAlpha = 1.0f,
                        iterations = 16
                    ),
                    renderEffectTitle = "Feedback"
                )
            }

            item {
                FilterBox(
                    effectModifier = Modifier.effectChainModifier(
                        outer = { size ->
                            HalftoneFilter.imageFilter(
                                size, monochrome = true, softness = 0.15f, mask = halftoneMaskMonochromatic
                            )
                        },
                        inner = { size ->
                            ContrastFilter.imageFilter(
                                size,
                                brightness = 1.1f,
                                contrast = 1.5f)
                        }
                    ),
                    renderEffectTitle = "Halftone monochrome (+contrast)"
                )
            }

            item {
                FilterBox(
                    effectModifier = HalftoneFilter.effectModifier(monochrome = false, mask = halftoneMaskFullColor, invert = false),
                    renderEffectTitle = "Halftone full color"
                )
            }
//
//            item {
//                Column(horizontalAlignment = Alignment.CenterHorizontally) {
//                    androidx.compose.foundation.Image(
//                        bitmap = halftoneMaskMonochromatic,
//                        contentDescription = null,
//                        modifier = Modifier.fillMaxWidth().height(200.dp),
//                        contentScale = ContentScale.Fit
//                    )
//                    BasicText(text = "Halftone mask", modifier = Modifier.padding(all = 8.dp))
//                }
//            }
//
//            item {
//                Column(horizontalAlignment = Alignment.CenterHorizontally) {
//                    androidx.compose.foundation.Image(
//                        bitmap = halftoneMaskFullColor,
//                        contentDescription = null,
//                        modifier = Modifier.fillMaxWidth().height(200.dp),
//                        contentScale = ContentScale.Fit
//                    )
//                    BasicText(text = "Full-color halftone mask", modifier = Modifier.padding(all = 8.dp))
//                }
//            }

            item {
                FilterBox(
                    effectModifier = LightFilter.effectModifier(
                        lights = listOf(
                            Light(type = LightType.DISTANT),
                            Light(type = LightType.POINT,
                                color = Color.Green,
                                distance = 180.0f),
                        ),
                    ),
                    renderEffectTitle = "Light Point"
                )
            }

            item {
                FilterBox(
                    effectModifier = LightFilter.effectModifier(
                        lights = listOf(
                            Light(type = LightType.DISTANT),
                            Light(
                                type = LightType.SPOT,
                                color = Color.Green,
                                distance = 80.0f)
                        )
                    ),
                    renderEffectTitle = "Light Spot"
                )
            }

            item {
                FilterBox(
                    effectModifier = LightFilter.effectModifier(
                        lights = listOf(
                            Light(type = LightType.DISTANT),
                            Light(
                                type = LightType.AMBIENT,
                                color = Color.Green,
                                distance = 320.0f)
                        )
                    ),
                    renderEffectTitle = "Light Ambient"
                )
            }

            item {
                FilterBox(
                    effectModifier = NoiseFilter().effectModifier(
                        amount = 200,
                        density = .2f,
                        monochrome = true
                    ),
                    renderEffectTitle = "Noise"
                )
            }

            item {
                FilterBox(
                    effectModifier = PointillizeFilter.effectModifier(
                        scale = 10.0f, edgeThickness = 0.4f, fadeEdges = false,
                        fuzziness = 0.1f
                    ),
                    renderEffectTitle = "Pointillize"
                )
            }

            item {
                FilterBox(
                    effectModifier = StampFilter.effectModifier(
                        radius = 3f, softness = 0.35f),
                    renderEffectTitle = "Stamp"
                )
            }

            item {
                FilterBox(
                    effectModifier = WeaveFilter.effectModifier(),
                    renderEffectTitle = "Weave"
                )
            }

            item(
                span = { GridItemSpan(maxLineSpan) },
                contentType = "header"
            ) {
                BasicText(
                    text = "Distortion and Warping Filters",
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)
                )
            }

            item(
                span = { GridItemSpan(maxLineSpan) },
                contentType = "header"
            ) {
                BasicText(
                    text = "Texturing Filters",
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)
                )
            }

            item {
                TexturedBox(
                    effectModifier = BrushedMetalFilter.effectModifier(
                        radius = 8, amount = 1.0f, color = Color(0xFF800000)
                    ),
                    renderEffectTitle = "Brushed Metal"
                )
            }

            item {
                TexturedBox(
                    effectModifier = CausticsFilter.effectModifier(),
                    renderEffectTitle = "Caustics"
                )
            }

            item {
                FilterBox(
                    effectModifier = ChromeFilter.effectModifier(),
                    renderEffectTitle = "Chrome")
            }

            item {
                TexturedBox(
                    effectModifier = FlareFilter.effectModifier(
                        color = Color(0xFFE0FFFF), radius = 100.0f, ringAmount = 0.2f, rayAmount = 0.15f),
                    renderEffectTitle = "Flare"
                )
            }

            item {
                TexturedBox(
                    effectModifier = MarbleTexFilter.effectModifier(
                        colors = listOf(Color(0xFFB76E79), Color(0xFFFFC0CB))
                    ),
                    renderEffectTitle = "Marble"
                )
            }

            item {
                FilterBox(
                    effectModifier = PlasmaFilter.effectModifier(
                        turbulence = 0.3f,
                        scaling = 10.0f,
                        seed = 2089),
                    renderEffectTitle = "Plasma without colormap")
            }

            item {
                FilterBox(
                    effectModifier = PlasmaFilter.effectModifier(
                        turbulence = 0.3f,
                        scaling = 2.0f,
                        seed = 2089,
                        colors = listOf(Color(0xFF0000FF),
                            Color(0xFF00FF00),
                            Color(0xFFFF0000),
                            Color(0xFFFFFF00))),
                    renderEffectTitle = "Plasma with colormap")
            }

            item {
                TexturedBox(
                    effectModifier = SparkleFilter.effectModifier(color = Color(0xFF208070)),
                    renderEffectTitle = "Sparkle"
                )
            }

            item {
                TexturedBox(
                    effectModifier = WoodFilter.effectModifier(
                        scale = 100.0f,
                        rings = 0.4f, fibres = 0.3f, gain = 0.7f
                    ),
                    renderEffectTitle = "Wood"
                )
            }

            item {
                TexturedBox(
                    effectModifier = WoodFilter.effectModifier(
                        scale = 80.0f, stretch = 15.0f, gain = 1.9f,
                        angle = 1.5f * Math.PI.toFloat(),
                        colors = listOf(Color(0xFFCD4A4A), Color(0xFF682523), Color(0xFF482029))
                    ),
                    renderEffectTitle = "Wood with colormap"
                )
            }

            item(
                span = { GridItemSpan(maxLineSpan) },
                contentType = "header"
            ) {
                BasicText(
                    text = "Blurring and Sharpening Filters",
                    style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)
                )
            }

            item {
                FilterBox(
                    effectModifier = BoxBlurFilter.effectModifier(),
                    renderEffectTitle = "Box blur"
                )
            }

            item {
                FilterBox(
                    effectModifier = BumpFilter.effectModifier(),
                    renderEffectTitle = "Bump"
                )
            }

            item {
                FilterBox(
                    effectModifier = DespeckleFilter.effectModifier(),
                    renderEffectTitle = "Despeckle"
                )
            }

            item {
                FilterBox(
                    effectModifier = GaussianFilter.effectModifier(radius = 5.0f),
                    renderEffectTitle = "Gaussian blur"
                )
            }

            item {
                FilterBox(
                    effectModifier = GlowFilter.effectModifier(radius = 5f, amount = 0.2f),
                    renderEffectTitle = "Glow"
                )
            }

            item {
                FilterBox(
                    effectModifier = HighPassFilter.effectModifier(radius = 2f),
                    renderEffectTitle = "High pass"
                )
            }

            item {
                FilterBox(
                    effectModifier = LensBlurFilter.effectModifier(),
                    renderEffectTitle = "Lens blur"
                )
            }

            item {
                FilterBox(
                    effectModifier = MaximumFilter.effectModifier(),
                    renderEffectTitle = "Maximum"
                )
            }

            item {
                FilterBox(
                    effectModifier = MedianFilter.effectModifier(),
                    renderEffectTitle = "Median"
                )
            }

            item {
                FilterBox(
                    effectModifier = MinimumFilter.effectModifier(),
                    renderEffectTitle = "Minimum"
                )
            }

            item {
                FilterBox(
                    effectModifier = MotionBlurFilter.effectModifier(
                        angle = 0.785f,
                        distanceAmount = 40f
                    ),
                    renderEffectTitle = "Motion blur"
                )
            }

            item {
                FilterBox(
                    effectModifier = MotionBlurFilter.effectModifier(
                        angle = 0.785f,
                        distanceAmount = 10f,
                        zoom = 0.2f
                    ),
                    renderEffectTitle = "Motion blur with zoom"
                )
            }

            item {
                FilterBox(
                    effectModifier = OilFilter.effectModifier(range = 4, levels = 64),
                    renderEffectTitle = "Oil"
                )
            }

            item {
                FilterBox(
                    effectModifier = RaysFilter.effectModifier(),
                    renderEffectTitle = "Rays"
                )
            }

            item {
                FilterBox(
                    effectModifier = ReduceNoiseFilter.effectModifier(),
                    renderEffectTitle = "Reduce noise"
                )
            }

            item {
                FilterBox(
                    effectModifier = SharpenFilter.effectModifier(),
                    renderEffectTitle = "Sharpen"
                )
            }

            item {
                FilterBox(
                    effectModifier = SmartBlurFilter.effectModifier(),
                    renderEffectTitle = "Smart blur"
                )
            }

            item {
                FilterBox(
                    effectModifier = SmartBlurFilter.effectModifier(hRadius = 10, vRadius = 10, threshold = 50),
                    renderEffectTitle = "Smart blur 50"
                )
            }

            item {
                FilterBox(
                    effectModifier = UnsharpFilter.effectModifier(radius = 2f, amount = 0.5f),
                    renderEffectTitle = "Unsharp mask"
                )
            }

            item {
                FilterBox(
                    effectModifier = VariableBlurFilter.effectModifier { x, _, width, _ ->
                        (x / width.toFloat() * 10f).coerceAtMost(10f)
                    },
                    renderEffectTitle = "Variable blur"
                )
            }
        }
    }
}

@Composable
fun OriginalBox(modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        ImageBox(modifier = Modifier)
        BasicText(text = "Original", modifier = Modifier.padding(all = 8.dp))
    }
}

@Composable
fun FilterBox(modifier: Modifier = Modifier, effectModifier: Modifier, renderEffectTitle: String) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        ImageBox(modifier = effectModifier)
        BasicText(text = renderEffectTitle, modifier = Modifier.padding(all = 8.dp))
    }
}

@Composable
fun ImageBox(modifier: Modifier) {
    val sourceStream = ResourceLoader.javaClass.classLoader.getResourceAsStream(
        "org/pushingpixels/aurora/demo/filters/radiance-shells.jpg"
    )
    val bitmap = Image.makeFromEncoded(sourceStream.readAllBytes()).toComposeImageBitmap()
    val image = BitmapPainter(bitmap)

    Box(modifier) {
        androidx.compose.foundation.Image(
            painter = image,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
fun TexturedBox(modifier: Modifier = Modifier, effectModifier: Modifier, renderEffectTitle: String) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.fillMaxWidth().height(200.dp).background(Color.DarkGray).then(effectModifier))
        BasicText(text = renderEffectTitle, modifier = Modifier.padding(all = 8.dp))
    }
}


