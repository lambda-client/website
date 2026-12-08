package com.lambda.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document
import org.w3c.dom.HTMLElement

/** Draws the ClickGUI into `#clickgui`. The page shows its HTML stand-in until `data-ready` is set. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
	val host = document.getElementById("clickgui") as? HTMLElement ?: return
	ComposeViewport(host) {
		ClickGuiDemo(onReady = { host.setAttribute("data-ready", "true") })
	}
}
