val composeVersion = providers.gradleProperty("composeVersion").get()
val browserVersion = providers.gradleProperty("browserVersion").get()

// Kotlin and Compose versions follow the client's gradle.properties.
plugins {
	kotlin("multiplatform") version "2.3.21"
	kotlin("plugin.compose") version "2.3.21"
	id("org.jetbrains.compose") version "1.12.2"
}

group = "com.lambda"

kotlin {
	@OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
	wasmJs {
		outputModuleName = "clickgui"
		browser {
			commonWebpackConfig {
				outputFileName = "clickgui.js"
			}
		}
		binaries.executable()
	}

	sourceSets {
		commonMain.dependencies {
			implementation("org.jetbrains.compose.runtime:runtime:$composeVersion")
			implementation("org.jetbrains.compose.animation:animation:$composeVersion")
			implementation("org.jetbrains.compose.foundation:foundation:$composeVersion")
			implementation("org.jetbrains.compose.ui:ui:$composeVersion")
			implementation("org.jetbrains.compose.components:components-resources:$composeVersion")
		}
		wasmJsMain.dependencies {
			implementation("org.jetbrains.kotlinx:kotlinx-browser:$browserVersion")
		}
	}
}

compose.resources {
	packageOfResClass = "com.lambda.web.res"
	publicResClass = false
}

// The static site: the page from src/wasmJsMain/resources plus the compiled ClickGUI.
tasks.register<Sync>("site") {
	group = "build"
	description = "Builds the static site into build/site"
	from(tasks.named("wasmJsBrowserDistribution"))
	into(layout.buildDirectory.dir("site"))
}
