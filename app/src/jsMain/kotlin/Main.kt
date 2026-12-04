package vector2d.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.CanvasBasedWindow

/** Браузер. Запуск: gradle :app:jsBrowserDevelopmentRun */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    CanvasBasedWindow(canvasElementId = "game") { App() }
}
