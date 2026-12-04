package vector2d.app

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

/** Windows, macOS, Linux. Запуск: gradle :app:run */
fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Vector2D",
        state = rememberWindowState(size = DpSize(900.dp, 640.dp))
    ) {
        App(onQuit = ::exitApplication)
    }
}
