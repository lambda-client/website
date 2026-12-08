package com.lambda.web

// Follows com.lambda.gui.menu.Search in the client, limited to modules.

internal object Search {
	class Result(val module: ModuleDef, category: Category) {
		val name get() = module.name
		val origin = "${category.name} module"
	}

	private class Ranked(val result: Result, val score: Int)

	fun find(query: String): List<Result> {
		if (query.isEmpty()) return emptyList()
		val needle = query.lowercase()
		return rank(needle, lenient = false).ifEmpty { rank(needle, lenient = true) }
			.sortedByDescending { it.score }
			.map { it.result }
	}

	private fun rank(query: String, lenient: Boolean): List<Ranked> =
		buildList {
			CATEGORIES.forEach { category ->
				category.modules.forEach { module ->
					val score =
						maxOf(
							score(query, module.name.lowercase(), lenient),
							score(query, category.name.lowercase(), lenient)
						)
					if (score > 0) add(Ranked(Result(module, category), score))
				}
			}
		}

	private fun score(query: String, target: String, lenient: Boolean): Int {
		if (target.isEmpty()) return 0
		if (target == query) return 200
		if (target.startsWith(query)) return 100 + (query.length * 50 / target.length)
		if (target.contains(query)) return 50 + (query.length * 40 / target.length)

		val distance = levenshteinDistance(query, target)
		val allowed =
			if (lenient) (query.length / 2).coerceIn(2, 6)
			else (query.length / 3).coerceIn(1, 4)
		return if (distance <= allowed) (50 - (distance * 10)).coerceAtLeast(1)
		else 0
	}

	private fun levenshteinDistance(from: String, to: String): Int {
		if (from == to) return 0
		if (from.isEmpty()) return to.length
		if (to.isEmpty()) return from.length

		var cost = IntArray(from.length + 1) { it }
		var newCost = IntArray(from.length + 1)
		for (i in 1..to.length) {
			newCost[0] = i
			for (j in 1..from.length) {
				val match = if (from[j - 1] == to[i - 1]) 0 else 1
				newCost[j] = minOf(cost[j - 1] + match, cost[j] + 1, newCost[j - 1] + 1)
			}
			val swap = cost
			cost = newCost
			newCost = swap
		}
		return cost[from.length]
	}
}
