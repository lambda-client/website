package com.lambda.web

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset

internal class ModuleDef(val name: String, val description: String, val enabled: Boolean)

internal class Category(val name: String, val modules: List<ModuleDef>)

internal class Tip(val text: String, val at: IntOffset)

/** Everything a visitor can change. Nothing is saved. */
@Stable
internal class GuiState {
	private val enabled = mutableStateMapOf<String, Boolean>()
	private val order = mutableStateListOf<String>()
	val positions = mutableStateMapOf<String, DpOffset>()
	val collapsed = mutableStateMapOf<String, Boolean>()

	var query by mutableStateOf("")
	val results by derivedStateOf { Search.find(query.trim()) }
	val searching get() = listed && query.isNotBlank()
	var listed by mutableStateOf(false)
	var marked by mutableStateOf(0)
	var searchBounds by mutableStateOf(Rect.Zero)
	var resultsBounds by mutableStateOf(Rect.Zero)

	/** The module a search just led to, lit up for a moment. */
	var revealed by mutableStateOf<ModuleDef?>(null)
		private set
	var tip by mutableStateOf<Tip?>(null)

	val stacked get() = order.size

	fun isEnabled(module: ModuleDef) = enabled[module.name] ?: module.enabled

	fun toggle(module: ModuleDef) {
		enabled[module.name] = !isEnabled(module)
	}

	fun depth(window: String) = order.indexOf(window).toFloat()

	fun raise(window: String) {
		if (order.lastOrNull() == window) return
		order -= window
		order += window
	}

	fun reveal(module: ModuleDef?) {
		revealed = module
		if (module == null) return
		CATEGORIES.firstOrNull { module in it.modules }?.let { collapsed -= it.name }
	}
}
