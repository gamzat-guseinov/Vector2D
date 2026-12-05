package vector2d.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.CanvasBasedWindow
import org.jetbrains.skiko.wasm.onWasmReady

/**
 * Браузер. Запуск: gradle :app:jsBrowserDevelopmentRun
 *
 * Графическая библиотека Skia грузится в браузере асинхронно. Окно нужно создавать
 * только когда она готова, поэтому всё внутри onWasmReady. Без этого игра падает с ошибкой
 * "org_jetbrains_skia_Paint__1nMake is not defined".
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    onWasmReady {
        CanvasBasedWindow(canvasElementId = "game") { App() }
    }
}
