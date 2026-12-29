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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.resolveDefaults
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import org.pushingpixels.aurora.common.AuroraInternalApi
import org.pushingpixels.aurora.component.model.Command
import org.pushingpixels.aurora.component.model.CommandButtonPresentationModel
import org.pushingpixels.aurora.component.utils.*
import org.pushingpixels.aurora.theming.*
import org.pushingpixels.aurora.theming.utils.ContainerType
import org.pushingpixels.aurora.theming.utils.MutableContainerColorTokens
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(AuroraInternalApi::class)
private class TabButtonDrawingCache(
    val colorTokens: MutableContainerColorTokens = MutableContainerColorTokens()
)

@OptIn(AuroraInternalApi::class)
@Composable
internal fun AuroraTabButton(
    modifier: Modifier,
    command: Command,
    presentationModel: CommandButtonPresentationModel
) {
    val actionInteractionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    val drawingCache = remember { TabButtonDrawingCache() }

    val isActionPressed by actionInteractionSource.collectIsPressedAsState()
    val actionRollover by actionInteractionSource.collectIsHoveredAsState()

    val currentActionState = ComponentState.getState(
        isEnabled = command.isActionEnabled,
        isRollover = actionRollover,
        isSelected = command.isActionToggle and command.isActionToggleSelected,
        isPressed = isActionPressed
    )

    val decorationAreaType = AuroraSkin.decorationAreaType
    val tabDecorator = AuroraSkin.decorators.tabDecorator

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val mergedTextStyle = LocalTextStyle.current.merge(presentationModel.textStyle)
    val fontFamilyResolver = LocalFontFamilyResolver.current
    val componentShaper = LocalComponentShaper.current

    val resolvedTextStyle = remember(mergedTextStyle, layoutDirection) {
        resolveDefaults(mergedTextStyle, layoutDirection)
    }

    val actionModelStateInfo = remember { ModelStateInfo(currentActionState) }
    val actionModelStateSnapshot = trackStateTransition(
        modelStateInfo = actionModelStateInfo,
        targetState = currentActionState,
        duration = AuroraSkin.animationConfig.regular
    )

    val layoutManager =
        presentationModel.presentationState.createLayoutManager(
            layoutDirection = layoutDirection,
            density = density,
            textStyle = resolvedTextStyle,
            fontFamilyResolver = fontFamilyResolver
        )

    val isActionEnabled = command.isActionEnabled

    // TODO - do we need more keys? Maybe from the presentation model
    val preLayoutInfo = remember(
        command.text, command.extraText,
        command.action == null, command.secondaryContentModel == null,
        presentationModel.presentationState
    ) {
        layoutManager.getPreLayoutInfo(command, presentationModel)
    }

    val hasIcon = preLayoutInfo.showIcon

    Layout(
        modifier = modifier,
        content = {
            val modifierAction: Modifier = Modifier.toggleable(
                value = command.isActionToggleSelected,
                enabled = isActionEnabled,
                role = Role.Tab,
                interactionSource = actionInteractionSource,
                indication = null,
                onValueChange = {
                    command.onTriggerActionToggleSelectedChange?.invoke(it)
                }
            )
            Box(
                modifier = modifierAction.auroraRichTooltip(
                    richTooltip = command.actionRichTooltip,
                    presentationModel = presentationModel.actionRichTooltipPresentationModel
                )
            ) {
                if (presentationModel.backgroundAppearanceStrategy != BackgroundAppearanceStrategy.Never) {
                    // Populate the cached color tokens for filling the action area
                    // based on the current model state info
                    populateColorTokens(
                        colorTokens = drawingCache.colorTokens,
                        colors = AuroraSkin.colors,
                        tokensOverlayProvider = presentationModel.colorTokensOverlayProvider,
                        decorationAreaType = decorationAreaType,
                        modelStateInfo = actionModelStateInfo,
                        currState = currentActionState,
                        associationKind = ContainerColorTokensAssociationKind.Tab,
                        backgroundAppearanceStrategy = BackgroundAppearanceStrategy.Always,
                        treatEnabledAsActive = true,
                        skipFlatCheck = false,
                        inactiveContainerType = ContainerType.Muted)

                    val outlineColor = tabDecorator.getTabOutlineColor(
                        currState = currentActionState,
                        tokensOverlayProvider = presentationModel.colorTokensOverlayProvider)

                    val rolloverAlpha = actionModelStateSnapshot.stateContributionMap.entries.fold(0.0f) { alpha, entry ->
                        if (entry.key.isFacetActive(ComponentStateFacet.Rollover)) {
                            alpha + entry.value
                        } else {
                            alpha
                        }
                    }
                    val actionAlpha = max(rolloverAlpha,
                        if (presentationModel.backgroundAppearanceStrategy == BackgroundAppearanceStrategy.Flat) {
                                // For flat buttons, compute the combined contribution of all
                                // non-disabled states - ignoring ComponentState.ENABLED
                                actionModelStateSnapshot.stateContributionMap.entries.fold(0.0f) { alpha, entry ->
                                    if (!entry.key.isDisabled && (entry.key != ComponentState.Enabled)) {
                                        alpha + entry.value
                                    } else {
                                        alpha
                                    }
                                }
                        } else 1.0f
                    )

                    val outlineSupplier = AuroraSkin.componentShaper.getTabOutlineSupplier(presentationModel.sides)

                    Canvas(modifier = Modifier.matchParentSize()) {
                        tabDecorator.paintTabSurfaceHighlight(
                            drawScope = this,
                            outlineSupplier = outlineSupplier,
                            density = density,
                            size = size,
                            surfaceHighlightColorTokens = drawingCache.colorTokens,
                            alpha = actionAlpha
                        )
                    }

                    Canvas(modifier = Modifier.matchParentSize()) {
                        tabDecorator.paintTabOutline(
                            drawScope = this,
                            outlineSupplier = outlineSupplier,
                            density = density,
                            size = size,
                            outlineColor = outlineColor,
                            alpha = actionAlpha
                        )
                    }
                }
            }

            if (hasIcon) {
                TabButtonIconContent(
                    command,
                    presentationModel,
                    layoutManager.getPreferredIconSize(command, presentationModel),
                    actionModelStateInfo,
                    currentActionState
                )
            }

            val currentStateForText = if (command.isActionEnabled) ComponentState.Enabled
            else ComponentState.DisabledUnselected
            for (text in preLayoutInfo.texts) {
                TabButtonTextContent(
                    text, presentationModel, actionModelStateInfo, currentStateForText, resolvedTextStyle
                )
            }
        }) { measurables, constraints ->

        // Pass the constraints from the parent (which may or may not use fixed width
        // or height) so that the layout manager can decide what to do with available
        // space
        val layoutInfo = layoutManager.getLayoutInfo(
            constraints = constraints,
            command = command,
            presentationModel = presentationModel,
            preLayoutInfo = preLayoutInfo,
            componentShaper = componentShaper
        )

        // Measure the action box
        var childIndex = 0
        val actionMeasurable = measurables[childIndex++]
        val actionPlaceable = actionMeasurable.measure(
            Constraints.fixed(
                width = layoutInfo.actionClickArea.width.roundToInt(),
                height = layoutInfo.actionClickArea.height.roundToInt()
            )
        )
        var iconPlaceable: Placeable? = null
        if (hasIcon) {
            val iconMeasurable = measurables[childIndex++]
            iconPlaceable = iconMeasurable.measure(
                Constraints.fixed(
                    width = layoutInfo.iconRect.width.roundToInt(),
                    height = layoutInfo.iconRect.height.roundToInt()
                )
            )
        }

        val textPlaceables = arrayListOf<Placeable>()
        for (index in preLayoutInfo.texts.indices) {
            // Measure each text part
            textPlaceables.add(
                measurables[childIndex++].measure(
                    Constraints.fixed(
                        width = layoutInfo.textLayoutInfoList[index].textRect.width.roundToInt(),
                        height = layoutInfo.textLayoutInfoList[index].textRect.height.roundToInt()
                    )
                )
            )
        }

        layout(
            width = layoutInfo.fullSize.width.toInt(),
            height = layoutInfo.fullSize.height.toInt()
        ) {
            actionPlaceable.place(
                x = layoutInfo.actionClickArea.left.roundToInt(),
                y = layoutInfo.actionClickArea.top.roundToInt()
            )
            iconPlaceable?.place(
                x = layoutInfo.iconRect.left.roundToInt(),
                y = layoutInfo.iconRect.top.roundToInt()
            )
            for ((index, textPlaceable) in textPlaceables.withIndex()) {
                textPlaceable.place(
                    x = layoutInfo.textLayoutInfoList[index].textRect.left.roundToInt(),
                    y = layoutInfo.textLayoutInfoList[index].textRect.top.roundToInt()
                )
            }
        }
    }
}

@OptIn(AuroraInternalApi::class)
@Composable
private fun TabButtonTextContent(
    text: String, presentationModel: CommandButtonPresentationModel,
    modelStateInfo: ModelStateInfo, currState: ComponentState,
    style: TextStyle
) {
    // Compute the text color based on the passed model state
    val textColor = AuroraSkin.decorators.tabDecorator.getTabContentColor(
        currState = currState,
        tokensOverlayProvider = presentationModel.colorTokensOverlayProvider,
        backgroundAppearanceStrategy = presentationModel.backgroundAppearanceStrategy)

    // Pass our text color to the children
    CompositionLocalProvider(
        LocalTextColor provides textColor
    ) {
        // Since we're passing the resolved style that has the default color,
        // also explicitly pass our text color to override the one set in the style
        AuroraText(
            text = text,
            color = textColor,
            style = style,
            maxLines = 1,
            overflow = presentationModel.textOverflow
        )
    }
}

@OptIn(AuroraInternalApi::class)
@Composable
private fun TabButtonIconContent(
    command: Command, presentationModel: CommandButtonPresentationModel,
    iconSize: DpSize, modelStateInfo: ModelStateInfo, currState: ComponentState
) {
    Box {
        if (command.icon != null) {
            val icon = if (command.icon is TransitionAwarePainterDelegate)
                command.icon.createNewIcon(modelStateInfo.getSnapshot(currState))
            else
                command.icon

            // Compute the text color based on the passed model state
            val textColor = AuroraSkin.decorators.tabDecorator.getTabContentColor(
                currState = currState,
                tokensOverlayProvider = presentationModel.colorTokensOverlayProvider,
                backgroundAppearanceStrategy = presentationModel.backgroundAppearanceStrategy)

            // Pass our text color and model state snapshot to the children
            CompositionLocalProvider(
                LocalTextColor provides textColor,
                LocalModelStateInfoSnapshot provides modelStateInfo.getSnapshot(currState),
                LocalColorTokensOverlayProvider provides presentationModel.colorTokensOverlayProvider
            ) {
                AuroraThemedIcon(
                    icon = icon,
                    size = iconSize,
                    disabledFilterStrategy = presentationModel.iconDisabledFilterStrategy,
                    enabledFilterStrategy = presentationModel.iconEnabledFilterStrategy,
                    activeFilterStrategy = presentationModel.iconActiveFilterStrategy
                )
            }
        }
    }
}
