package com.majia.mjmattress.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

// ✅ 线性插值现在用：Easing.Linear

fun Modifier.blinkEffect(enable: Boolean): Modifier = composed {
    if (!enable) {
        return@composed this.alpha(1f)
    }
    val transition = rememberInfiniteTransition("blink_modifier")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blink_alpha"
    )
    this.alpha(alpha)
}

/** 在父级横向 padding 内把子项画满到两侧，等价于负 margin。Compose 的 padding 不能为负。 */
fun Modifier.horizontalBleed(bleed: Dp): Modifier = this.layout { measurable, constraints ->
    val extra = bleed.roundToPx()
    if (extra <= 0 || constraints.maxWidth == Constraints.Infinity) {
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.placeRelative(0, 0)
        }
    } else {
        val expanded = constraints.maxWidth + extra * 2
        val placeable = measurable.measure(
            constraints.copy(minWidth = expanded, maxWidth = expanded),
        )
        layout(constraints.maxWidth, placeable.height) {
            placeable.placeRelative(-extra, 0)
        }
    }
}