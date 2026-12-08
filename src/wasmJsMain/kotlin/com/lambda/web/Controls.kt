package com.lambda.web

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// Follows the client's com.lambda.gui.component: Text, SlidingText and the pointer helpers.

private const val LONG_PRESS_MILLIS = 420L

private val SLIDE_SPEED = 28.dp
private const val REST_MILLIS = 350
private const val END_REST_MILLIS = 900
private const val BACK_MILLIS = 250

@Composable
internal fun Text(
	text: String,
	modifier: Modifier = Modifier,
	color: Color = LocalContentColor.current,
	style: TextStyle = Type.body,
	maxLines: Int = Int.MAX_VALUE,
	softWrap: Boolean = true,
) {
	if (maxLines == 1) return SlidingText(text, modifier, color, style)
	BasicText(
		text = text,
		modifier = modifier,
		style = style.copy(color = color),
		maxLines = maxLines,
		softWrap = softWrap,
		overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
	)
}

/** A single line that slides under the pointer when it is too long to fit. */
@Composable
internal fun SlidingText(
	text: String,
	modifier: Modifier = Modifier,
	color: Color = LocalContentColor.current,
	style: TextStyle = Type.body,
) {
	var overflow by remember { mutableIntStateOf(0) }
	val interactions = remember { MutableInteractionSource() }
	val hovered by interactions.collectIsHoveredAsState()
	val pixelsPerSecond = with(LocalDensity.current) { SLIDE_SPEED.toPx() }

	val slide = remember { Animatable(0f) }
	LaunchedEffect(hovered, overflow) {
		if (!hovered || overflow == 0) {
			slide.animateTo(0f, tween(BACK_MILLIS))
			return@LaunchedEffect
		}
		val outMillis = (overflow / pixelsPerSecond * 1000).roundToInt().coerceAtLeast(BACK_MILLIS)
		slide.animateTo(
			targetValue = 0f,
			animationSpec = infiniteRepeatable(
				keyframes {
					durationMillis = REST_MILLIS + outMillis + END_REST_MILLIS + BACK_MILLIS
					0f at REST_MILLIS using LinearEasing
					1f at REST_MILLIS + outMillis
					1f at REST_MILLIS + outMillis + END_REST_MILLIS
				}
			)
		)
	}

	BasicText(
		text = text,
		style = style.copy(color = color),
		softWrap = false,
		modifier = modifier
			.hoverable(interactions)
			.clipToBounds()
			.layout { measurable, constraints ->
				val placeable = measurable.measure(constraints.copy(maxWidth = Constraints.Infinity))
				val over = (placeable.width - constraints.maxWidth).coerceAtLeast(0)
				if (constraints.hasBoundedWidth) overflow = over
				layout(placeable.width - over, placeable.height) {
					placeable.place(-(slide.value * over).roundToInt(), 0)
				}
			}
	)
}

internal fun Modifier.hoverHighlight(color: Color): Modifier =
	composed {
		val interactions = remember { MutableInteractionSource() }
		val hovered by interactions.collectIsHoveredAsState()
		hoverable(interactions).background(if (hovered) color else Color.Transparent)
	}

internal fun Modifier.consumeClicks(): Modifier =
	pointerInput(Unit) {
		awaitPointerEventScope {
			while (true) {
				val event = awaitPointerEvent()
				if (event.type == PointerEventType.Press) event.changes.forEach { it.consume() }
			}
		}
	}

/** Left and right clicks. On touch, a long press counts as the right click. */
internal fun Modifier.mouseClickable(onRightClick: () -> Unit = {}, onClick: () -> Unit = {}): Modifier =
	composed {
		val primary by rememberUpdatedState(onClick)
		val secondary by rememberUpdatedState(onRightClick)
		pointerInput(Unit) {
			awaitPointerEventScope {
				while (true) {
					// Matched on the button going down, not the event type: the pointer's first
					// press over the canvas arrives as an Enter event.
					val press = awaitPointerEvent()
					val change = press.changes.first()
					if (!change.changedToDown()) continue
					val rightButton = press.buttons.isSecondaryPressed
					var last: PointerEvent
					do {
						last = awaitPointerEvent()
					} while (last.changes.first().pressed && !last.changes.first().isConsumed)
					if (!last.changes.first().changedToUp() || last.type == PointerEventType.Exit) continue
					val held = last.changes.first().uptimeMillis - change.uptimeMillis
					val longPress = change.type == PointerType.Touch && held >= LONG_PRESS_MILLIS
					if (rightButton || longPress) secondary() else primary()
				}
			}
		}
	}
