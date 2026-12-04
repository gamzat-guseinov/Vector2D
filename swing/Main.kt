import examples.clicker.clicker
import examples.platformer.platformer
import examples.sandbox.sandbox
import mygame.myGame
import javax.swing.SwingUtilities
import vector2d.SwingWindow

/** Запуск без Gradle (Windows, macOS, Linux): ./run.sh platformer (или clicker, sandbox, mygame) */
fun main(args: Array<String>) {
    val game = when (args.firstOrNull() ?: "platformer") {
        "clicker" -> clicker()
        "sandbox" -> sandbox()
        "mygame" -> myGame()
        else -> platformer()
    }
    SwingUtilities.invokeLater { SwingWindow(game).open() }
}
