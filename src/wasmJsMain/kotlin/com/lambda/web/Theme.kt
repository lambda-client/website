package com.lambda.web

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Follows com.lambda.gui.theme.Theme in the client. Colours and numbers are in the generated
// ClientData.kt.

internal val Palette.raised get() = onSurface.copy(alpha = 0.11f)

internal object Look {
	val windowRounding = Defaults.windowRounding.dp
	val menuRounding = Defaults.menuRounding.dp
	val controlRounding = Defaults.controlRounding.dp
	val outlineWidth = Defaults.outlineWidth.dp
	val backdropBlur = (Defaults.blurRadius / 2f).dp
	val rowHeight = Defaults.rowHeight.dp
	val windowWidth = Defaults.windowWidth.dp
	val windowGap = Defaults.windowGap.dp
	val windowTop = Defaults.windowTop.dp
	val modulePadding = Defaults.modulePadding.dp
}

internal object Motion {
	private const val UNFOLDED_WITHIN = 0.001f

	val windows = spring<Float>(visibilityThreshold = UNFOLDED_WITHIN)
	val panels =
		spring(
			stiffness = Spring.StiffnessMedium,
			visibilityThreshold = IntSize.VisibilityThreshold
		)
}

/** The client's Minecraft font uses one size and weight for titles, body and labels. */
internal class Typography(family: FontFamily) {
	private val size = 12.sp * Defaults.fontSize

	val body =
		TextStyle(
			fontFamily = family,
			fontSize = size,
			lineHeight = size,
			lineHeightStyle = LineHeightStyle(
				LineHeightStyle.Alignment.Center,
				LineHeightStyle.Trim.Both
			),
		)
	val title = body
	val label = body
}

private val LocalTypography = staticCompositionLocalOf<Typography> { error("No LambdaTheme in this composition") }
internal val LocalContentColor = staticCompositionLocalOf { Color.White }

internal object Type {
	val title: TextStyle @Composable @ReadOnlyComposable get() = LocalTypography.current.title
	val body: TextStyle @Composable @ReadOnlyComposable get() = LocalTypography.current.body
	val label: TextStyle @Composable @ReadOnlyComposable get() = LocalTypography.current.label
}

@Composable
internal fun TextStyle.shadowed(color: Color = Palette.textShadow): TextStyle {
	val offset = with(LocalDensity.current) { 1.dp.toPx() }
	return copy(shadow = Shadow(color, Offset(offset, offset)))
}

@Composable
internal fun LambdaTheme(font: Font, content: @Composable () -> Unit) {
	val typography = remember(font) { Typography(FontFamily(font)) }
	CompositionLocalProvider(
		LocalTypography provides typography,
		LocalContentColor provides Palette.onSurface,
		content = content
	)
}
