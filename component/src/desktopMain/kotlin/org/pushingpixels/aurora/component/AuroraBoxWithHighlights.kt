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
package org.pushingpixels.aurora.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import org.pushingpixels.aurora.common.AuroraInternalApi
import org.pushingpixels.aurora.component.utils.*
import org.pushingpixels.aurora.theming.*
import org.pushingpixels.aurora.theming.utils.ContainerType
import org.pushingpixels.aurora.theming.utils.MutableContainerColorTokens
import org.pushingpixels.aurora.theming.utils.paintOutline
import org.pushingpixels.aurora.theming.utils.paintSurface

@OptIn(AuroraInternalApi::class)
private class BoxWithHighlightsDrawingCache(
    val colorTokens: MutableContainerColorTokens = MutableContainerColorTokens()
)

/**
 * A composable that wraps its content with top-level highlights. Notes:
 *
 * <ul>
 *     <li>[LabelProjection] content should have [LabelPresentationModel.inheritStateFromParent]
 *     set to true.</li>
 *     <li>By design, this box does not support [ComponentStateFacet.Press] transitions.</li>
 * </ul>
 */
@OptIn(AuroraInternalApi::class)
@Composable
fun AuroraBoxWithHighlights(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    sides: Sides = Sides.ClosedRectangle,
    content: @Composable (colorTokens: ContainerColorTokens) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val drawingCache = remember { BoxWithHighlightsDrawingCache() }
    val rollover by interactionSource.collectIsHoveredAsState()

    val currentState = ComponentState.getState(
        isEnabled = enabled,
        isRollover = rollover,
        isSelected = selected,
        isPressed = false
    )

    val density = LocalDensity.current

    val decorationAreaType = AuroraSkin.decorationAreaType

    val modelStateInfo = remember { ModelStateInfo(currentState) }
    val modelStateSnapshot = trackStateTransition(
        modelStateInfo = modelStateInfo,
        targetState = currentState,
        duration = AuroraSkin.animationConfig.regular
    )

    var boxModifier = modifier
    if (enabled && (onClick != null)) {
        boxModifier = boxModifier.clickable(
            onClick = onClick,
            interactionSource = interactionSource,
            indication = null
        )
    }
    Box(
        modifier = boxModifier,
        contentAlignment = Alignment.CenterStart
    ) {
        // Compute the text color
        val textColor = getTextColor(
            modelStateInfo = modelStateInfo,
            currState = currentState,
            colors = AuroraSkin.colors,
            tokensOverlayProvider = null,
            decorationAreaType = decorationAreaType,
            associationKind = ContainerColorTokensAssociationKind.Highlight,
            backgroundAppearanceStrategy = BackgroundAppearanceStrategy.Always,
            skipFlatCheck = false,
            inactiveContainerType = ContainerType.Muted,
            isTextInFilledArea = true
        )

        // Populate the cached color tokens for filling the highlight box
        // based on the current model state info
        populateColorTokensForHighlights(
            colorTokens = drawingCache.colorTokens,
            colors = AuroraSkin.colors,
            tokensOverlayProvider = null,
            decorationAreaType = decorationAreaType,
            modelStateInfo = modelStateInfo,
            currState = currentState,
            associationKind = ContainerColorTokensAssociationKind.Highlight,
            inactiveContainerType = ContainerType.Neutral)

        val highlightSurfacePainter = AuroraSkin.painters.highlightSurfacePainter
        val highlightOutlinePainter = AuroraSkin.painters.highlightOutlinePainter
        val componentShaper = AuroraSkin.componentShaper
        val outlineSupplier = componentShaper.getBaselineOutlineSupplier(sides)

        val alpha = 1.0f

        Canvas(Modifier.matchParentSize()) {
            val width = this.size.width
            val height = this.size.height

            withTransform({
                clipRect(
                    left = 0.0f,
                    top = 0.0f,
                    right = width,
                    bottom = height,
                    clipOp = ClipOp.Intersect
                )
            }) {
                val surfaceOutlineInset = highlightOutlinePainter.getOutlineInset(InsetKind.Surface)
                val surfaceOutline = outlineSupplier.getOutline(
                    layoutDirection = layoutDirection,
                    density = density,
                    size = this.size,
                    insets = surfaceOutlineInset,
                    radiusAdjustment = 0.0f,
                    outlineKind = OutlineKind.Surface)
                val surfaceOutlineBoundingRect = surfaceOutline.bounds
                if (surfaceOutlineBoundingRect.isEmpty) {
                    return@withTransform
                }

                paintSurface(
                    drawScope = this,
                    componentState = currentState,
                    surfacePainter = highlightSurfacePainter,
                    surfacePainterOverlay = null,
                    size = this.size,
                    alpha = alpha,
                    outline = surfaceOutline,
                    colorTokens = drawingCache.colorTokens)

                paintOutline(
                    drawScope = this,
                    componentState = currentState,
                    outlinePainter = highlightOutlinePainter,
                    outlinePainterOverlay = null,
                    size = this.size,
                    alpha = alpha,
                    outlineSupplier = outlineSupplier,
                    colorTokens = drawingCache.colorTokens)
            }
        }

        // Pass our text color and model state snapshot to the children
        CompositionLocalProvider(
            LocalTextColor provides textColor,
            LocalModelStateInfoSnapshot provides modelStateSnapshot
        ) {
            content(drawingCache.colorTokens)
        }
    }
}
