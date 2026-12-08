package com.lambda.web

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.lambda.web.res.Res
import com.lambda.web.res.lambda
import org.jetbrains.compose.resources.imageResource
import kotlin.math.roundToInt

// Follows com.lambda.gui.menu.MenuBar in the client. The menus are labels only: what they
// open in game (configs, dialogs, folders) does not exist on a web page.

internal val MENU_BAR_HEIGHT = 15.dp
private val ICON_SIZE = 9.dp
private val SEARCH_WIDTH = 150.dp
private val RESULTS_WIDTH = 260.dp
private val RESULT_GAP = 10.dp
private val MENUS = listOf("Modules", "Automation", "Minecraft", "Help")

@Composable
internal fun MenuBar(state: GuiState, modifier: Modifier = Modifier) {
	var bar by remember { mutableStateOf(IntSize.Zero) }
	var menus by remember { mutableStateOf(IntSize.Zero) }
	var search by remember { mutableStateOf(IntSize.Zero) }
	Box(
		contentAlignment = Alignment.Center,
		modifier = modifier
			.fillMaxWidth()
			.height(MENU_BAR_HEIGHT)
			.onSizeChanged { bar = it }
			.glass(Palette.surface, RectangleShape)
			.consumeClicks()
	) {
		Row(
			Modifier
				.align(Alignment.CenterStart)
				.fillMaxHeight()
				.onSizeChanged { menus = it },
			verticalAlignment = Alignment.CenterVertically
		) {
			BarMenu("Lambda", icon = true)
			MENUS.forEach { BarMenu(it) }
		}
		SearchField(
			state,
			Modifier
				.onSizeChanged { search = it }
				.offset {
					IntOffset(
						(menus.width - ((bar.width - search.width) / 2)).coerceAtLeast(0),
						0
					)
				}
		)
	}
}

@Composable
private fun BarMenu(label: String, icon: Boolean = false) {
	Box(
		contentAlignment = Alignment.Center,
		modifier = Modifier
			.fillMaxHeight()
			.hoverHighlight(Palette.controlSelected)
			.padding(horizontal = 6.dp)
	) {
		Row(
			verticalAlignment = Alignment.CenterVertically,
			horizontalArrangement = Arrangement.spacedBy(3.dp)
		) {
			if (icon) {
				Image(
					imageResource(Res.drawable.lambda),
					contentDescription = null,
					Modifier.size(ICON_SIZE),
					filterQuality = FilterQuality.High
				)
			}
			Text(label, maxLines = 1)
		}
	}
}

@Composable
private fun SearchField(state: GuiState, modifier: Modifier = Modifier) {
	val focus = LocalFocusManager.current
	val results = state.results
	val open = state.searching
	LaunchedEffect(results) { state.marked = 0 }

	Box(
		modifier
			.onGloballyPositioned { state.searchBounds = Rect(it.positionInRoot(), it.size.toSize()) }
			.onPreviewKeyEvent { event ->
				when {
					event.type != KeyEventType.KeyDown -> false
					event.key == Key.Escape && state.query.isNotEmpty() -> {
						state.query = ""
						true
					}
					event.key == Key.Enter -> {
						if (open) results.getOrNull(state.marked)?.let { state.choose(it, focus) }
						true
					}
					!open || results.isEmpty() -> false
					event.key == Key.DirectionDown ||
							(event.key == Key.Tab && !event.isShiftPressed) -> {
						state.marked = (state.marked + 1).mod(results.size)
						true
					}
					event.key == Key.DirectionUp || event.key == Key.Tab -> {
						state.marked = (state.marked - 1).mod(results.size)
						true
					}
					else -> false
				}
			}
	) {
		BasicTextField(
			value = state.query,
			onValueChange = { typed ->
				state.query = typed.filterNot(Char::isISOControl)
				state.listed = true
			},
			singleLine = true,
			textStyle = Type.body.copy(color = Palette.onControl),
			cursorBrush = SolidColor(Palette.onControl),
			modifier = Modifier
				.width(SEARCH_WIDTH)
				.heightIn(min = Look.rowHeight)
				.clip(RoundedCornerShape(Look.controlRounding))
				.background(Palette.input)
				.padding(horizontal = 3.dp, vertical = 1.dp),
			decorationBox = { innerTextField ->
				Box(contentAlignment = Alignment.CenterStart) {
					if (state.query.isEmpty()) {
						Text("Search modules", color = Palette.onSurfaceVariant, maxLines = 1)
					}
					innerTextField()
				}
			}
		)
	}
}

/** The search results, under the field. Drawn at the root so the bar does not clip them. */
@Composable
internal fun Suggestions(state: GuiState, modifier: Modifier = Modifier) {
	val focus = LocalFocusManager.current
	val results = state.results
	val open = state.searching
	// Keeps the last results on screen while the list folds away.
	var shown by remember { mutableStateOf(results) }
	if (open) shown = results
	val list = rememberLazyListState()
	LaunchedEffect(results, state.marked) {
		if (open) list.reveal(state.marked)
	}

	val shape = RoundedCornerShape(Look.menuRounding)
	Box(
		modifier
			.fillMaxSize()
			.layout { measurable, constraints ->
				val popup = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
				val anchor = state.searchBounds
				val centred = (anchor.left + ((anchor.width - popup.width) / 2)).roundToInt()
				layout(constraints.maxWidth, constraints.maxHeight) {
					popup.place(
						centred.coerceIn(0, (constraints.maxWidth - popup.width).coerceAtLeast(0)),
						anchor.bottom.roundToInt()
					)
				}
			}
	) {
		AnimatedVisibility(
			visible = open,
			modifier = Modifier
				.onGloballyPositioned { state.resultsBounds = Rect(it.positionInRoot(), it.size.toSize()) }
				.dropShadow(shape)
				.window(Palette.panel, Palette.border, shape),
			enter = expandVertically(Motion.panels, Alignment.Top),
			exit = shrinkVertically(Motion.panels, Alignment.Top),
		) {
			Box(
				Modifier
					.width(RESULTS_WIDTH)
					.heightIn(max = SCENE_HEIGHT * 0.6f)
					.animateContentSize(Motion.panels)
			) {
				LazyColumn(state = list, modifier = Modifier.fillMaxWidth()) {
					if (shown.isEmpty()) {
						item {
							Text(
								"Nothing found",
								Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
								Palette.onSurfaceVariant,
								maxLines = 1
							)
						}
					}
					itemsIndexed(shown) { index, result ->
						ResultRow(
							result,
							marked = index == state.marked,
							onPoint = { state.marked = index }
						) {
							state.choose(result, focus)
						}
					}
				}
			}
		}
	}
}

private fun GuiState.choose(result: Search.Result, focus: FocusManager) {
	query = ""
	focus.clearFocus()
	reveal(result.module)
}

private suspend fun LazyListState.reveal(index: Int) {
	val rows = layoutInfo.visibleItemsInfo
	val height = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
	val row = rows.firstOrNull { it.index == index }
	val rowHeight = (row ?: rows.firstOrNull())?.size ?: 0
	val first = rows.firstOrNull()?.index ?: 0
	when {
		row == null && index < first -> scrollToItem(index)
		row == null -> scrollToItem(index, rowHeight - height)
		row.offset < 0 -> scrollToItem(index)
		row.offset + row.size > height -> scrollToItem(index, rowHeight - height)
	}
}

@Composable
private fun ResultRow(
	result: Search.Result,
	marked: Boolean,
	onPoint: () -> Unit,
	onClick: () -> Unit
) {
	val point by rememberUpdatedState(onPoint)
	Row(
		verticalAlignment = Alignment.CenterVertically,
		modifier = Modifier
			.fillMaxWidth()
			.background(if (marked) Palette.controlSelected else Color.Transparent)
			.pointerInput(Unit) {
				awaitPointerEventScope {
					while (true) {
						if (awaitPointerEvent().type == PointerEventType.Move) point()
					}
				}
			}
			.mouseClickable(onClick = onClick)
			.padding(horizontal = 5.dp, vertical = 1.dp)
	) {
		Text(result.name, maxLines = 1)
		Spacer(Modifier.width(RESULT_GAP))
		Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
			Text(
				result.origin,
				color = Palette.onSurfaceVariant,
				style = Type.label,
				maxLines = 1
			)
		}
	}
}
