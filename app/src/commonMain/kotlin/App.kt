package vector2d.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import mygame.myGame
import vector2d.compose.readGameAsset
import vector2d.compose.GameView

/**
 * Общий вход для всех платформ. Здесь выбирается, какая игра запускается.
 * Свою игру пиши в mygame/MyGame.kt. Примеры: platformer(), sandbox(), clicker()
 * (из пакета examples, их надо импортировать).
 *
 * Файлы игры лежат в composeResources/files. readGameAsset читает их из библиотеки ресурсов
 * БЕЗ сгенерированного класса Res (код компилируется и в IDE без Gradle-генерации), а на десктопе,
 * если среда запуска не копирует ресурсы, ищет файл рядом с проектом.
 */
@Composable
fun App(onQuit: () -> Unit = {}) {
    val game = remember { myGame() }
    GameView(
        game = game,
        assets = { path -> readGameAsset(path) },
        onQuit = onQuit
    )
}
