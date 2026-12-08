package com.lambda.web

import androidx.compose.foundation.border
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asSkiaPath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect

// Follows com.lambda.gui.component.Surface in the client. In game the world is blurred behind
// the glass by the game's renderer; here the backdrop is in the same canvas, so glass() blurs it.

private val SHADOW_COLOR = Color.Black.copy(alpha = 0.55f)
private val SHADOW_BLUR = 5.dp
private val SHADOW_DROP = 2.dp

private val DRAWN =
	ImageFilter.makeColorFilter(
		ColorFilter.makeMatrix(
			ColorMatrix(
				0f, 0f, 0f, 0f, 0f,
				0f, 0f, 0f, 0f, 0f,
				0f, 0f, 0f, 0f, 0f,
				0f, 0f, 0f, 64f, 0f,
			)
		),
		null,
		null
	)

private val REPLACE = Paint().apply { blendMode = org.jetbrains.skia.BlendMode.SRC }
private val WITHIN = Paint().apply { blendMode = org.jetbrains.skia.BlendMode.SRC_IN }

internal fun Modifier.glass(color: Color, shape: Shape): Modifier =
	clip(shape).composed {
		val sigma = with(LocalDensity.current) { Look.backdropBlur.toPx() }
		val backdrop = remember(sigma) { ImageFilter.makeBlur(sigma, sigma, FilterTileMode.CLAMP) }
		drawBehind {
			drawIntoCanvas { canvas ->
				canvas.skiaCanvas.saveLayer(Canvas.SaveLayerRec(Rect.makeWH(size.width, size.height), REPLACE, backdrop))
				canvas.skiaCanvas.restore()
			}
			drawRect(color)
		}
	}

internal fun Modifier.window(color: Color, border: Color, shape: Shape): Modifier =
	border(Look.outlineWidth, border, shape)
		.glass(color, shape)
		.clip(Inset(shape, Look.outlineWidth / 2))
		.consumeClicks()

private data class Inset(private val shape: Shape, private val inset: Dp) : Shape {
	override fun createOutline(
		size: Size,
		layoutDirection: LayoutDirection,
		density: Density
	): Outline {
		val edge = with(density) { inset.toPx() }
		val inner =
			Size(
				(size.width - (edge * 2)).coerceAtLeast(0f),
				(size.height - (edge * 2)).coerceAtLeast(0f)
			)
		val path = Path().apply { addOutline(shape.createOutline(inner, layoutDirection, density)) }
		path.translate(Offset(edge, edge))
		return Outline.Generic(path)
	}
}

internal fun Modifier.dropShadow(shape: Shape): Modifier =
	drawWithCache {
		val body = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
		val drop = SHADOW_DROP.toPx()
		val blur = SHADOW_BLUR.toPx()
		val reach = blur * 3
		val shadow =
			Paint().apply {
				color = SHADOW_COLOR.toArgb()
				maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, blur)
			}
		onDrawBehind {
			clipPath(body, ClipOp.Difference) {
				clipRect(
					-reach,
					drop - reach,
					size.width + reach,
					size.height + drop + reach
				) {
					drawIntoCanvas { canvas ->
						val skia = canvas.skiaCanvas
						skia.saveLayer(Canvas.SaveLayerRec(null, null, DRAWN))
						skia.saveLayer(null, WITHIN)
						skia.translate(0f, drop)
						skia.drawPath(body.asSkiaPath(), shadow)
						skia.restore()
						skia.restore()
					}
				}
			}
		}
	}
