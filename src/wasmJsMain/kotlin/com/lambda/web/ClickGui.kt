package com.lambda.web

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.areAnyPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.lambda.web.res.Res
import com.lambda.web.res.minecraft
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.preloadFont
import kotlin.math.roundToInt

// Follows com.lambda.gui.clickgui (ClickGui, CategoryWindow) in the client, without settings
// panels, window snapping or a saved layout.

/** The client lays its GUI out on a screen 540 units high: this is that screen at 16:9. */
internal val SCENE_WIDTH = 960.dp
internal val SCENE_HEIGHT = 540.dp

private val REACH = 40.dp
private const val REVEAL_MILLIS = 1800L

@OptIn(ExperimentalResourceApi::class)
@Composable
internal fun ClickGuiDemo(onReady: () -> Unit) {
	val font by preloadFont(Res.font.minecraft)
	val loaded = font ?: return

	val pixels = LocalWindowInfo.current.containerSize
	if (pixels.width == 0) return
	val scene = Density(pixels.width / SCENE_WIDTH.value, fontScale = 1f)

	CompositionLocalProvider(LocalDensity provides scene) {
		LambdaTheme(loaded) {
			ClickGui()
		}
	}
	LaunchedEffect(Unit) {
		repeat(2) { withFrameNanos { } }
		onReady()
	}
}

@Composable
private fun ClickGui() {
	val state = remember { GuiState() }
	val focus = LocalFocusManager.current
	var shown by remember { mutableStateOf(false) }
	LaunchedEffect(Unit) { shown = true }

	val revealed = state.revealed
	LaunchedEffect(revealed) {
		if (revealed == null) return@LaunchedEffect
		delay(REVEAL_MILLIS)
		state.reveal(null)
	}

	Box(
		Modifier
			.fillMaxSize()
			.clipToBounds()
			.pointerInput(Unit) {
				// A press outside the search closes it and releases the keyboard.
				awaitPointerEventScope {
					while (true) {
						val event = awaitPointerEvent(PointerEventPass.Initial)
						if (event.type != PointerEventType.Press) continue
						val at = event.changes.first().position
						if (at in state.searchBounds || (state.searching && at in state.resultsBounds)) continue
						state.listed = false
						focus.clearFocus()
					}
				}
			}
	) {
		Backdrop(Modifier.fillMaxSize().zIndex(-2f))

		val inRow = CATEGORIES.size
		val pitch =
			(Look.windowWidth + Look.windowGap)
				.coerceAtMost((SCENE_WIDTH - Look.windowWidth) / (inRow - 1).coerceAtLeast(1))
				.coerceAtLeast(0.dp)
		val rowWidth = Look.windowWidth + (pitch * (inRow - 1))
		val rowStart = ((SCENE_WIDTH - rowWidth) / 2).coerceAtLeast(0.dp)

		CATEGORIES.forEachIndexed { index, category ->
			key(category.name) {
				CategoryWindow(
					category = category,
					defaultPosition = DpOffset(rowStart + (pitch * index), Look.windowTop),
					state = state,
					shown = shown,
					modifier = Modifier.zIndex(state.depth(category.name))
				)
			}
		}

		MenuBar(state, Modifier.align(Alignment.TopStart).zIndex(state.stacked + 1f))
		Button(
			label = "HUD Editor",
			modifier = Modifier
				.align(Alignment.BottomEnd)
				.padding(4.dp)
				.zIndex(state.stacked + 1f),
		)

		Suggestions(state, Modifier.zIndex(state.stacked + 2f))
		TooltipLayer(state, Modifier.zIndex(state.stacked + 3f))
	}
}

@Composable
private fun Button(label: String, modifier: Modifier = Modifier) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.heightIn(min = Look.rowHeight + 2.dp)
			.clip(RoundedCornerShape(Look.controlRounding))
			.background(Palette.header)
			.hoverHighlight(Palette.onHeader.copy(alpha = 0.12f))
			.consumeClicks()
			.padding(horizontal = 5.dp, vertical = 1.dp)
	) {
		Text(label, color = Palette.onHeader, maxLines = 1)
	}
}

@Composable
private fun CategoryWindow(
	category: Category,
	defaultPosition: DpOffset,
	state: GuiState,
	shown: Boolean,
	modifier: Modifier = Modifier,
) {
	val name = category.name
	val modules = category.modules
	val collapsed = state.collapsed[name] == true
	val position = state.positions[name] ?: defaultPosition

	Column(
		modifier = modifier
			.offset(position.x, position.y)
			.width(Look.windowWidth)
			.pointerInput(Unit) {
				awaitPointerEventScope {
					while (true) {
						val event = awaitPointerEvent(PointerEventPass.Initial)
						if (event.type == PointerEventType.Press) state.raise(name)
					}
				}
			}
			.window(Palette.surface, Palette.border, RoundedCornerShape(Look.windowRounding))
	) {
		Text(
			text = name,
			color = Palette.onHeader,
			style = Type.title.shadowed(),
			maxLines = 1,
			modifier = Modifier
				.fillMaxWidth()
				.background(Palette.header)
				.pointerInput(Unit) {
					detectDragGestures { change, drag ->
						change.consume()
						val from = state.positions[name] ?: defaultPosition
						state.positions[name] =
							DpOffset(
								(from.x + drag.x.toDp()).coerceIn(0.dp, SCENE_WIDTH - Look.windowWidth),
								(from.y + drag.y.toDp()).coerceIn(MENU_BAR_HEIGHT, SCENE_HEIGHT - REACH),
							)
					}
				}
				.mouseClickable(onRightClick = { state.collapsed[name] = !collapsed })
				.padding(horizontal = Look.modulePadding, vertical = 2.dp)
		)

		val unfolded = remember { MutableTransitionState(false) }
		unfolded.targetState = shown && !collapsed
		val unfold by
			rememberTransition(unfolded).animateFloat({ Motion.windows }) {
				if (it) 1f
				else 0f
			}
		Box(
			Modifier
				.clipToBounds()
				.layout { measurable, constraints ->
					val placeable = measurable.measure(constraints)
					val height = (placeable.height * unfold).roundToInt()
					layout(placeable.width, height) { placeable.place(0, height - placeable.height) }
				}
				.heightIn(max = (SCENE_HEIGHT - position.y - 24.dp).coerceAtLeast(48.dp))
		) {
			Column(Modifier.verticalScroll(rememberScrollState())) {
				modules.forEach { module ->
					key(module.name) {
						ModuleRow(module, isLast = module === modules.last(), state)
					}
				}
			}
		}
	}
}

@Composable
private fun ModuleRow(module: ModuleDef, isLast: Boolean, state: GuiState) {
	val end =
		if (isLast) Look.outlineWidth
		else 0.dp
	val enabled = state.isEnabled(module)
	val fill =
		if (enabled) Palette.moduleEnabled
		else Color.Transparent

	val revealed = state.revealed === module
	val lit by
		animateColorAsState(
			if (revealed) Palette.onSurface.copy(alpha = 0.4f) else Color.Transparent,
			tween(250)
		)
	val intoView = remember { BringIntoViewRequester() }
	LaunchedEffect(revealed) {
		if (revealed) intoView.bringIntoView()
	}

	Tooltip(module.description, state, Modifier.fillMaxWidth()) {
		Box(
			contentAlignment = Alignment.CenterStart,
			modifier = Modifier
				.fillMaxWidth()
				.bringIntoViewRequester(intoView)
				.mouseClickable { state.toggle(module) }
				.background(fill)
				.background(lit)
				.hoverHighlight(Palette.raised)
				.heightIn(min = Look.rowHeight + end)
				.padding(start = Look.modulePadding, end = Look.modulePadding, bottom = end)
		) {
			SlidingText(
				text = module.name,
				color = if (enabled) Palette.onModuleEnabled else Palette.onSurfaceVariant,
				style = Type.body.shadowed(),
			)
		}
	}
}

/** Shows [text] below the pointer once it has rested on [content]. */
@Composable
private fun Tooltip(
	text: String,
	state: GuiState,
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit
) {
	if (text.isBlank()) {
		Box(modifier) { content() }
		return
	}
	var hovered by remember { mutableStateOf(false) }
	var visible by remember { mutableStateOf(false) }
	var pointer by remember { mutableStateOf(Offset.Zero) }
	var bounds by remember { mutableStateOf(Rect.Zero) }
	LaunchedEffect(hovered) {
		if (!hovered) return@LaunchedEffect
		delay(Defaults.tooltipDelay.toLong())
		visible = true
	}

	Box(
		modifier
			.onGloballyPositioned { bounds = Rect(it.positionInRoot(), it.size.toSize()) }
			.pointerInput(Unit) {
				awaitPointerEventScope {
					while (true) {
						val event = awaitPointerEvent(PointerEventPass.Initial)
						when (event.type) {
							PointerEventType.Enter -> hovered = !event.buttons.areAnyPressed
							PointerEventType.Exit, PointerEventType.Press -> {
								hovered = false
								visible = false
							}
						}
						if (!visible) pointer = event.changes.first().position
					}
				}
			}
	) {
		content()
	}
	if (visible && hovered) {
		val below = with(LocalDensity.current) { 16.dp.toPx() }
		val tip = remember(text, pointer, bounds) { Tip(text, (bounds.topLeft + pointer + Offset(0f, below)).round()) }
		DisposableEffect(tip) {
			state.tip = tip
			onDispose {
				if (state.tip === tip) state.tip = null
			}
		}
	}
}

@Composable
private fun TooltipLayer(state: GuiState, modifier: Modifier = Modifier) {
	val tip = state.tip ?: return
	Box(
		modifier
			.fillMaxSize()
			.layout { measurable, constraints ->
				val popup = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
				layout(constraints.maxWidth, constraints.maxHeight) {
					popup.place(
						tip.at.x.coerceIn(0, (constraints.maxWidth - popup.width).coerceAtLeast(0)),
						tip.at.y.coerceIn(0, (constraints.maxHeight - popup.height).coerceAtLeast(0))
					)
				}
			}
	) {
		Text(
			text = tip.text,
			color = Palette.onSurface,
			style = Type.label,
			modifier = Modifier
				.widthIn(max = 220.dp)
				.window(Palette.panel, Palette.border, RoundedCornerShape(Look.menuRounding))
				.padding(horizontal = 4.dp, vertical = 2.dp)
		)
	}
}
