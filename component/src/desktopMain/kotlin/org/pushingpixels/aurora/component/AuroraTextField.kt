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

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.OnGloballyPositionedModifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.pushingpixels.aurora.common.AuroraInternalApi
import org.pushingpixels.aurora.common.AuroraOffset
import org.pushingpixels.aurora.common.asOffset
import org.pushingpixels.aurora.common.byAlpha
import org.pushingpixels.aurora.common.withAlpha
import org.pushingpixels.aurora.component.model.TextFieldPresentationModel
import org.pushingpixels.aurora.component.model.TextFieldStringContentModel
import org.pushingpixels.aurora.component.model.TextFieldValueContentModel
import org.pushingpixels.aurora.component.utils.*
import org.pushingpixels.aurora.theming.*
import org.pushingpixels.aurora.theming.utils.ContainerType
import org.pushingpixels.aurora.theming.utils.MutableContainerColorTokens
import kotlin.math.max

@Immutable
@OptIn(AuroraInternalApi::class)
private class TextFieldDrawingCache(
    val colorTokens: MutableContainerColorTokens = MutableContainerColorTokens()
)

@OptIn(AuroraInternalApi::class)
private class TextFieldLocator(val topLeftOffset: AuroraOffset, val size: MutableState<IntSize>) :
    OnGloballyPositionedModifier {
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        // Convert the top left corner of the component to the root coordinates
        val converted = coordinates.localToRoot(Offset.Zero)
        topLeftOffset.x = converted.x
        topLeftOffset.y = converted.y

        // And store the component size
        size.value = coordinates.size
    }
}

@OptIn(AuroraInternalApi::class)
@Composable
private fun Modifier.textFieldLocator(topLeftOffset: AuroraOffset, size: MutableState<IntSize>) = this.then(
    TextFieldLocator(topLeftOffset, size)
)

@Composable
internal fun AuroraTextField(
    modifier: Modifier,
    interactionSource: MutableInteractionSource,
    contentModel: TextFieldStringContentModel,
    presentationModel: TextFieldPresentationModel
) {

    var textFieldValueState by remember { mutableStateOf(TextFieldValue(text = contentModel.value)) }
    val textFieldValue = textFieldValueState.copy(text = contentModel.value)

    AuroraTextField(
        modifier = modifier,
        interactionSource = interactionSource,
        contentModel = TextFieldValueContentModel(
            value = textFieldValue,
            placeholder = contentModel.placeholder,
            onValueChange = {
                textFieldValueState = it
                if (contentModel.value != it.text) {
                    contentModel.onValueChange(it.text)
                }
            },
            enabled = contentModel.enabled,
            readOnly = contentModel.readOnly
        ),
        presentationModel = presentationModel
    )
}

@OptIn(AuroraInternalApi::class)
@Composable
internal fun AuroraTextField(
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource,
    contentModel: TextFieldValueContentModel,
    presentationModel: TextFieldPresentationModel
) {
    val textFieldState = rememberTextFieldState(
        initialText = contentModel.value.text,
        initialSelection = contentModel.value.selection
    )
    val currentContentModel by rememberUpdatedState(contentModel)

    LaunchedEffect(textFieldState, contentModel.value) {
        val value = contentModel.value
        val textChanged = textFieldState.text.toString() != value.text
        if (textChanged || (textFieldState.selection != value.selection)) {
            textFieldState.edit {
                if (textChanged) {
                    replace(0, length, value.text)
                }
                selection = value.selection
            }
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow {
            TextFieldValue(
                text = textFieldState.text.toString(),
                selection = textFieldState.selection
            )
        }.collect { value ->
            if (value != currentContentModel.value) {
                currentContentModel.onValueChange(value)
            }
        }
    }

    val drawingCache = remember { TextFieldDrawingCache() }
    val rollover by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    // Treat focused as selected
    val isFocused by interactionSource.collectIsFocusedAsState()

    val currentState = remember {
        mutableStateOf(
            ComponentState.getState(
                isEnabled = contentModel.enabled,
                isRollover = rollover,
                isSelected = isFocused,
                isPressed = isPressed
            )
        )
    }

    // Transition for the selection state
    val selectionTransition = updateTransition(isFocused)
    val selectedFraction by selectionTransition.animateFloat(
        transitionSpec = {
            tween(durationMillis = AuroraSkin.animationConfig.regular)
        }
    ) {
        when (it) {
            false -> 0.0f
            true -> 1.0f
        }
    }

    // Transition for the rollover state
    val rolloverTransition = updateTransition(rollover)
    val rolloverFraction by rolloverTransition.animateFloat(
        transitionSpec = {
            tween(durationMillis = AuroraSkin.animationConfig.regular)
        }
    ) {
        when (it) {
            false -> 0.0f
            true -> 1.0f
        }
    }

    // Transition for the pressed state
    val pressedTransition = updateTransition(isPressed)
    val pressedFraction by pressedTransition.animateFloat(
        transitionSpec = {
            tween(durationMillis = AuroraSkin.animationConfig.regular)
        }
    ) {
        when (it) {
            false -> 0.0f
            true -> 1.0f
        }
    }

    // Transition for the enabled state
    val enabledTransition = updateTransition(contentModel.enabled)
    val enabledFraction by enabledTransition.animateFloat(
        transitionSpec = {
            tween(durationMillis = AuroraSkin.animationConfig.regular)
        }
    ) {
        when (it) {
            false -> 0.0f
            true -> 1.0f
        }
    }

    // TODO - figure out why the animations are not running without looking
    //  at the result (and how it looks like in the new animation APIs)
    @Suppress("UNUSED_VARIABLE")
    val totalFraction = selectedFraction + rolloverFraction +
            pressedFraction + enabledFraction

    val modelStateInfo = remember { ModelStateInfo(currentState.value) }
    val transitionInfo = remember { mutableStateOf<TransitionInfo?>(null) }

    StateTransitionTracker(
        modelStateInfo = modelStateInfo,
        currentState = currentState,
        transitionInfo = transitionInfo,
        enabled = contentModel.enabled,
        selected = isFocused,
        rollover = rollover,
        pressed = isPressed,
        duration = AuroraSkin.animationConfig.regular
    )

    if (transitionInfo.value != null) {
        //val tweakedDuration = AuroraSkin.animationConfig.regular
        LaunchedEffect(currentState.value) {
            //println("In launch effect!")
            val transitionFloat = Animatable(transitionInfo.value!!.from)
//            stateTransitionFloat.value = Animatable(transitionInfo.from)
//            println("******** Animating at ${currentState.value} from ${transitionInfo.value!!.from} to 1.0f over ${transitionInfo.value!!.duration} ********")
//            println("******** Is running ${transitionFloat.isRunning} ********")
            val result = transitionFloat.animateTo(
                targetValue = transitionInfo.value!!.to,
                animationSpec = tween(durationMillis = transitionInfo.value!!.duration)
            ) {
//                println("During animation $value towards $targetValue")
                modelStateInfo.updateActiveStates(value)
            }

            //println("&&&&&&& Ended with reason ${result.endReason} at ${transitionFloat.value}")
            if (result.endReason == AnimationEndReason.Finished) {
                modelStateInfo.updateActiveStates(1.0f)
                modelStateInfo.clear(currentState.value)
//                println("******** After clear (target reached) ********")
//                modelStateInfo.dumpState(stateTransitionFloat.value)
            }
        }
    }

    val skinColors = AuroraSkin.colors
    val decorationAreaType = AuroraSkin.decorationAreaType
    val componentShaper = AuroraSkin.componentShaper
    val decorationPainter = AuroraSkin.painters.decorationPainter

    val windowSize = LocalTopWindowSize.current
    val density = LocalDensity.current

    // Populate the cached color tokens for drawing the text field border
    // based on the current model state info
    populateColorTokens(
        colorTokens = drawingCache.colorTokens,
        colors = AuroraSkin.colors,
        tokensOverlayProvider = presentationModel.colorTokensOverlayProvider,
        decorationAreaType = decorationAreaType,
        modelStateInfo = modelStateInfo,
        currState = currentState.value,
        associationKind = ContainerColorTokensAssociationKind.Default,
        backgroundAppearanceStrategy = BackgroundAppearanceStrategy.Always,
        treatEnabledAsActive = false,
        skipFlatCheck = false,
        inactiveContainerType = ContainerType.Neutral)

    val textColor = getTextColor(
        modelStateInfo = modelStateInfo,
        currState = if (contentModel.readOnly) {
            if (contentModel.enabled) ComponentState.Enabled else ComponentState.DisabledUnselected
        } else {
            currentState.value
        },
        colors = skinColors,
        tokensOverlayProvider = presentationModel.colorTokensOverlayProvider,
        decorationAreaType = decorationAreaType,
        associationKind = ContainerColorTokensAssociationKind.Default,
        backgroundAppearanceStrategy = BackgroundAppearanceStrategy.Always,
        skipFlatCheck = false,
        inactiveContainerType = ContainerType.Neutral,
        isTextInFilledArea = true
    )
    val textStyle = LocalTextStyle.current.merge(presentationModel.textStyle).merge(TextStyle(color = textColor))

    val placeholderAlpha = 0.7f * (1.0f - modelStateInfo.activeStrength) *
            (if (contentModel.value.text.isEmpty()) 1.0f else 0.0f)
    val placeholderColor = textColor.byAlpha(placeholderAlpha)

    val placeholderStyle =
        LocalTextStyle.current.merge(presentationModel.textStyle).merge(TextStyle(color = placeholderColor))

    val cursorColor = textColor

    val textFieldTopLeftOffset = AuroraOffset(0.0f, 0.0f)
    val textFieldSize = remember { mutableStateOf(IntSize(0, 0)) }

    Box (modifier = modifier.textFieldLocator(textFieldTopLeftOffset, textFieldSize)) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val borderStrokeWidth = 1.0f
            if ((size.width <= borderStrokeWidth) || (size.height <= borderStrokeWidth)) {
                // Size too small to do any meaningful painting
                return@Canvas
            }

            // Read-only text fields use the regular background fill. Editable text fields
            // use text background fill (with rollover and focused transitions)
            val backgroundFillColor = if (contentModel.readOnly) {
                skinColors.getNeutralContainerTokens(decorationAreaType).containerSurface
            } else {
                getTextFillBackground(
                    modelStateInfo = modelStateInfo,
                    currState = currentState.value,
                    colors = skinColors,
                    tokensOverlayProvider = presentationModel.colorTokensOverlayProvider,
                    decorationAreaType = decorationAreaType
                )
            }

            drawRect(
                color = backgroundFillColor,
                topLeft = Offset(borderStrokeWidth / 2.0f, borderStrokeWidth / 2.0f),
                size = Size(size.width - borderStrokeWidth, size.height - borderStrokeWidth)
            )

            withTransform({
                translate(left = borderStrokeWidth / 2.0f, top = borderStrokeWidth / 2.0f)
            }) {
                decorationPainter.inlayPainter?.paintInlay(
                    drawScope = this,
                    decorationAreaType = decorationAreaType,
                    rootSize = Size(
                        width = windowSize.width.value * density.density,
                        height = windowSize.height.value * density.density
                    ),
                    offsetFromRoot = Offset(textFieldTopLeftOffset.x, textFieldTopLeftOffset.y),
                    width = size.width - borderStrokeWidth,
                    height = size.height - borderStrokeWidth,
                    colorTokens = skinColors.getNeutralContainerTokens(decorationAreaType)
                )
            }

            if (presentationModel.showBorder) {
                // Get the base border color
                val borderColor = drawingCache.colorTokens.containerOutline
                drawOutline(
                    outline = componentShaper.getTextFieldOutlineSupplier().getOutline(
                        layoutDirection = this.layoutDirection,
                        density = this,
                        size = size,
                        insets = 0.5f,
                        radiusAdjustment = 0.0f,
                        outlineKind = OutlineKind.Outline
                    ),
                    style = Stroke(width = 1.0f),
                    color = borderColor,
                    alpha = if (currentState.value.isDisabled) drawingCache.colorTokens.onContainerDisabledAlpha else
                        drawingCache.colorTokens.onContainerEnabledAlpha
                )

                if (!contentModel.readOnly) {
                    // Paint a translucent drop shadow along the top edge of this text field
                    val shadowHeight = 6.dp
                    val topAlpha = 24 * (if (currentState.value.isDisabled)
                        drawingCache.colorTokens.containerOutlineDisabledAlphaAttr
                        else drawingCache.colorTokens.containerOutlineEnabledAlphaAttr)
                    val shadowColor = drawingCache.colorTokens.containerShadow
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                shadowColor.withAlpha(topAlpha / 256.0f),
                                shadowColor.withAlpha(0.0f)
                            ),
                            startY = 0.0f,
                            endY = shadowHeight.toPx(),
                            tileMode = TileMode.Clamp
                        ),
                        topLeft = Offset(borderStrokeWidth, borderStrokeWidth),
                        size = Size(size.width - 2 * borderStrokeWidth, shadowHeight.toPx()),
                        style = Fill
                    )
                }
            }
        }

        // TODO - Compose does not support specifying foreground color for selected text
        val textSelectionBackgroundColor = getTextSelectionBackground(
            modelStateInfo = modelStateInfo,
            currState = currentState.value,
            colors = skinColors,
            tokensOverlayProvider = presentationModel.colorTokensOverlayProvider,
            decorationAreaType = decorationAreaType
        )
        CompositionLocalProvider(
            LocalTextSelectionColors provides TextSelectionColors(
                handleColor = textSelectionBackgroundColor,
                backgroundColor = textSelectionBackgroundColor
            )
        ) {
            BasicTextField(
                state = textFieldState,
                modifier = modifier
                    .defaultMinSize(
                        minWidth = presentationModel.defaultMinSize.width,
                        minHeight = presentationModel.defaultMinSize.height,
                    ),
                enabled = contentModel.enabled,
                readOnly = contentModel.readOnly,
                textStyle = textStyle,
                cursorBrush = SolidColor(cursorColor),
                outputTransformation = presentationModel.outputTransformation,
                keyboardOptions = presentationModel.keyboardOptions,
                onKeyboardAction = { performDefaultAction ->
                    val actionHandler = when (presentationModel.keyboardOptions.imeAction) {
                        ImeAction.Done -> presentationModel.keyboardActions.onDone
                        ImeAction.Go -> presentationModel.keyboardActions.onGo
                        ImeAction.Next -> presentationModel.keyboardActions.onNext
                        ImeAction.Previous -> presentationModel.keyboardActions.onPrevious
                        ImeAction.Search -> presentationModel.keyboardActions.onSearch
                        ImeAction.Send -> presentationModel.keyboardActions.onSend
                        else -> null
                    }
                    if (actionHandler == null) {
                        performDefaultAction()
                    } else {
                        val scope = object : KeyboardActionScope {
                            override fun defaultKeyboardAction(imeAction: ImeAction) {
                                performDefaultAction()
                            }
                        }
                        actionHandler(scope)
                    }
                },
                interactionSource = interactionSource,
                lineLimits = if (presentationModel.singleLine) {
                    TextFieldLineLimits.SingleLine
                } else {
                    TextFieldLineLimits.MultiLine(maxHeightInLines = presentationModel.maxLines)
                },
                decorator = { coreTextField ->
                    TextFieldContentLayout(
                        presentationModel = presentationModel,
                        textField = coreTextField,
                        placeholder = {
                            AuroraText(
                                text = contentModel.placeholder,
                                color = placeholderColor,
                                style = placeholderStyle,
                                overflow = TextOverflow.Clip,
                                softWrap = true,
                                maxLines = Int.MAX_VALUE
                            )
                        }
                    )
                }
            )
        }
    }
}

@Composable
private fun TextFieldContentLayout(
    presentationModel: TextFieldPresentationModel,
    textField: @Composable () -> Unit,
    placeholder: @Composable () -> Unit
) {
    Layout(
        content = {
            Box(
                modifier = Modifier.padding(presentationModel.contentPadding),
                propagateMinConstraints = true
            ) {
                textField()
                placeholder()
            }
        }
    ) { measurables, incomingConstraints ->
        val textFieldPlaceable = measurables[0].measure(incomingConstraints)

        val width = max(incomingConstraints.minWidth, textFieldPlaceable.width)
        val height = max(incomingConstraints.minHeight, textFieldPlaceable.height)

        layout(width, height) {
            textFieldPlaceable.placeRelative(0, 0)
        }
    }
}
