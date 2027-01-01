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
package org.pushingpixels.aurora.component.utils

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import org.pushingpixels.aurora.common.AuroraInternalApi
import org.pushingpixels.aurora.theming.ComponentState
import org.pushingpixels.aurora.theming.ComponentStateFacet
import org.pushingpixels.aurora.theming.ModelStateInfoSnapshot

@AuroraInternalApi
class StateContributionInfo(var start: Float, var end: Float) {
    var contribution: Float

    fun updateContribution(timelinePosition: Float) {
        require((timelinePosition >= 0.0f) && (timelinePosition <= 1.0f)) {
            "Timeline position should be in 0.0-1.0 range [is $timelinePosition]"
        }
        contribution = start + timelinePosition * (end - start)
    }

    init {
        contribution = start
    }
}

@AuroraInternalApi
class ModelStateInfo(startModelState: ComponentState) {
    var stateContributionMap: MutableMap<ComponentState, StateContributionInfo>
    var activeStrength: Float

    init {
        activeStrength = 0.0f
        stateContributionMap = HashMap()
        stateContributionMap[startModelState] = StateContributionInfo(1.0f, 1.0f)
        sync()
    }

    fun sync() {
        activeStrength = 0.0f
        for ((activeState, value) in stateContributionMap) {
            if (activeState.isActive) {
                activeStrength += value.contribution
            }
        }
        if (activeStrength > 1.0f) {
            // Can happen due to floating point rounding errors
            activeStrength = 1.0f
        }
    }

    fun strength(facet: ComponentStateFacet): Float {
        var result = 0.0f
        for ((activeState, value) in stateContributionMap) {
            if (activeState.isFacetActive(facet)) {
                result += value.contribution
            }
        }
        return result
    }

    fun clear(currModelState: ComponentState) {
        stateContributionMap.clear()
        stateContributionMap[currModelState] = StateContributionInfo(1.0f, 1.0f)
        sync()
    }

    fun updateActiveStates(position: Float) {
        for (pair in stateContributionMap.values) {
            pair.updateContribution(position)
        }
        sync()
    }

    fun dumpState(currModelState: ComponentState, stateTransitionPosition: Float) {
        println("######")
        println("Curr state ${currModelState}, position $stateTransitionPosition")
        for ((state, currRange) in stateContributionMap) {
            println("\t $state at ${currRange.contribution} [${currRange.start}-${currRange.end}]")
        }
        println("\tActive strength $activeStrength")
        println("######")
    }

    fun dumpState() {
        println("######")
        for ((state, currRange) in stateContributionMap) {
            println("\t $state at ${currRange.contribution} [${currRange.start}-${currRange.end}]")
        }
        println("\tActive strength $activeStrength")
        println("######")
    }

    fun getSnapshot(currModelState: ComponentState): ModelStateInfoSnapshot {
        return ModelStateInfoSnapshot(
            currModelState = currModelState,
            stateContributionMap = stateContributionMap.map { (key, value) -> key to value.contribution }.toMap(),
            activeStrength = activeStrength
        )
    }
}

@AuroraInternalApi
@OptIn(AuroraInternalApi::class)
@Composable
fun trackStateTransition(
    modelStateInfo: ModelStateInfo,
    targetState: ComponentState,
    duration: Int
): ModelStateInfoSnapshot {
    val animationSnapshot = remember(modelStateInfo) {
        mutableStateOf(modelStateInfo.getSnapshot(targetState))
    }
    val previousState = remember(modelStateInfo) { mutableStateOf(targetState) }

    LaunchedEffect(modelStateInfo, targetState) {
        if (previousState.value == targetState) {
            return@LaunchedEffect
        }
        previousState.value = targetState

        val transition = modelStateInfo.transitionTo(targetState, duration)
        val result = Animatable(transition.from).animateTo(
            targetValue = transition.to,
            animationSpec = tween(durationMillis = transition.duration)
        ) {
            modelStateInfo.updateActiveStates(value)
            animationSnapshot.value = modelStateInfo.getSnapshot(targetState)
        }

        if (result.endReason == AnimationEndReason.Finished) {
            modelStateInfo.updateActiveStates(1.0f)
            modelStateInfo.clear(targetState)
            animationSnapshot.value = modelStateInfo.getSnapshot(targetState)
        }
    }

    val currentSnapshot = animationSnapshot.value
    return if (currentSnapshot.currModelState == targetState) {
        currentSnapshot
    } else {
        modelStateInfo.getSnapshot(targetState)
    }
}

@OptIn(AuroraInternalApi::class)
private fun ModelStateInfo.transitionTo(
    targetState: ComponentState,
    duration: Int
): StateTransitionAnimation {
    val targetContribution = stateContributionMap[targetState]?.contribution
    val start = targetContribution ?: 0.0f
    val tweakedDuration = if (targetContribution != null) {
        (duration * (1.0f - start)).toInt()
    } else {
        duration
    }

    val newContributionMap: MutableMap<ComponentState, StateContributionInfo> = HashMap()
    if (targetContribution != null) {
        for ((contributionState, currentRange) in stateContributionMap) {
            val end = if (contributionState == targetState) 1.0f else 0.0f
            newContributionMap[contributionState] = StateContributionInfo(
                currentRange.contribution,
                end
            )
        }
    } else {
        for ((contributionState, currentRange) in stateContributionMap) {
            newContributionMap[contributionState] = StateContributionInfo(
                currentRange.contribution,
                0.0f
            )
        }
        newContributionMap[targetState] = StateContributionInfo(0.0f, 1.0f)
    }

    stateContributionMap = newContributionMap
    sync()
    return StateTransitionAnimation(start, 1.0f, tweakedDuration)
}

private data class StateTransitionAnimation(val from: Float, val to: Float, val duration: Int)


