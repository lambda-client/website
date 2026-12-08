package com.lambda.web

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.floor
import kotlin.math.sin

private const val COLUMNS = 104
private const val STARS = 80

private val SKY =
	Brush.verticalGradient(
		0f to Color(0xFF2B1B45),
		0.42f to Color(0xFF6B2F63),
		0.7f to Color(0xFFC24E6E),
		0.88f to Color(0xFFF28A6A),
		1f to Color(0xFFFFC58F),
	)
private val MOON = Color(0xFFFFE9DC)
private val FAR_RIDGE = Color(0xFF6E3460)
private val NEAR_RIDGE = Color(0xFF44203F)
private val GROUND = Color(0xFF2A1328)

private val DIM = Color.Black.copy(alpha = Defaults.dimStrength)

/**
 * Stands in for the game behind the GUI: a gradient, square stars and blocky ridges, all drawn
 * in code from fixed numbers (no image assets). site.js draws the same scene for the stand-in.
 */
@Composable
internal fun Backdrop(modifier: Modifier = Modifier) {
	Canvas(modifier) {
		drawRect(SKY)
		val block = size.width / COLUMNS

		var seed = 20260119
		fun next(): Float {
			seed = (seed * 1103515245 + 12345) and 0x7fffffff
			return seed / 2147483647f
		}
		repeat(STARS) {
			val at = Offset(next() * size.width, next() * next() * size.height * 0.62f)
			val side = block * (0.12f + (next() * 0.14f))
			drawRect(Color.White.copy(alpha = 0.18f + (next() * 0.5f)), at, Size(side, side))
		}

		val moon = block * 5
		val moonAt = Offset(size.width * 0.79f, size.height * 0.42f)
		drawRect(MOON.copy(alpha = 0.08f), moonAt - Offset(block, block), Size(moon + (block * 2), moon + (block * 2)))
		drawRect(MOON, moonAt, Size(moon, moon))

		ridge(block, base = 0.72f, swell = 5.5f, phase = 1.3f, color = FAR_RIDGE)
		ridge(block, base = 0.83f, swell = 4f, phase = 4.1f, color = NEAR_RIDGE)
		ridge(block, base = 0.93f, swell = 1.6f, phase = 2.2f, color = GROUND)
		drawRect(DIM)
	}
}

private fun DrawScope.ridge(block: Float, base: Float, swell: Float, phase: Float, color: Color) {
	val floor = floor(size.height * base / block)
	for (column in 0..COLUMNS) {
		val wave = sin((column * 0.09f) + phase) + (0.6f * sin((column * 0.23f) + (phase * 2)))
		val top = (floor - floor(wave * swell * 0.5f + (swell * 0.5f))) * block
		drawRect(color, Offset(column * block, top), Size(block + 0.5f, size.height - top))
	}
}
