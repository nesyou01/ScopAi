package dev.nesyou.scopai.ui.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

fun Modifier.pressable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = Role.Button,
    animationSpec: AnimationSpec<Dp> = DefaultAnimationSpec,
    interactionSource: MutableInteractionSource? = null,
    onClick: () -> Unit,
): Modifier = clickable(
    interactionSource = interactionSource,
    indication = PressIndication(enabled, animationSpec),
    enabled = enabled,
    onClickLabel = onClickLabel,
    role = role,
    onClick = onClick,
)

private data class PressIndication(
    val enabled: Boolean,
    val animationSpec: AnimationSpec<Dp>,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PressIndicationNode(interactionSource, enabled, animationSpec)
}

private class PressIndicationNode(
    private val interactionSource: InteractionSource,
    private val enabled: Boolean,
    private val animationSpec: AnimationSpec<Dp>,
) : Modifier.Node(), DrawModifierNode {
    private val pressOffset = Animatable(0.dp, Dp.VectorConverter)

    override fun onAttach() {
        coroutineScope.launch {
            pressOffset.snapTo(0.dp)
            if (!enabled) return@launch

            interactionSource.interactions
                .filterIsInstance<PressInteraction>()
                .collectLatest { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> pressOffset.animateTo(1.dp, animationSpec)
                        is PressInteraction.Release -> {
                            // Finish the press even when a quick tap releases between frames.
                            if (pressOffset.value != 1.dp) {
                                pressOffset.animateTo(1.dp, animationSpec)
                            }
                            pressOffset.animateTo(0.dp, animationSpec)
                        }
                        is PressInteraction.Cancel -> pressOffset.animateTo(0.dp, animationSpec)
                    }
                }
        }
    }

    override fun ContentDrawScope.draw() {
        translate(top = pressOffset.value.toPx()) {
            this@draw.drawContent()
        }
    }
}

private val DefaultAnimationSpec = tween<Dp>(
    durationMillis = 150,
    easing = FastOutSlowInEasing,
)
