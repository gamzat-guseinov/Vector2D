package vector2d.compose

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import vector2d.Game

import android.content.Context
import android.media.MediaPlayer
import vector2d.SoundPlayer
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/** Перед показом игры один раз вызови: VectorAndroid.context = applicationContext */
object VectorAndroid {
    lateinit var context: Context
}

private val soundThread = Executors.newSingleThreadExecutor()

private class AndroidSound(private val path: String) : SoundPlayer {
    private val players = CopyOnWriteArrayList<MediaPlayer>()

    // MediaPlayer.prepare() читает файл и может подвесить игру, поэтому всё идёт в отдельном потоке.
    override fun play(volume: Float, loop: Boolean) {
        soundThread.execute { start(volume, loop) }
    }

    private fun start(volume: Float, loop: Boolean) {
        try {
            val player = MediaPlayer()
            player.setDataSource(path)
            player.isLooping = loop
            player.setVolume(volume, volume)
            player.setOnCompletionListener {
                it.release()
                players.remove(it)
            }
            player.prepare()
            player.start()
            players.add(player)
        } catch (e: Exception) {
            println("[Vector2D] Не удалось воспроизвести звук: ${e.message}")
        }
    }

    override fun stop() {
        soundThread.execute {
            for (player in players) {
                player.release()
                players.remove(player)
            }
        }
    }
}

internal actual fun decodeSound(bytes: ByteArray, onResult: (SoundPlayer?) -> Unit) {
    try {
        val file = File(VectorAndroid.context.cacheDir, "sound_${bytes.contentHashCode()}")
        file.writeBytes(bytes)
        onResult(AndroidSound(file.absolutePath))
    } catch (e: Exception) {
        onResult(null)
    }
}

private fun userFile(game: String, name: String): File? {
    if (name.contains("..")) return null
    val folder = game.replace(Regex("[^A-Za-z0-9_-]"), "_")
    return File(VectorAndroid.context.filesDir, "$folder/$name")
}

internal actual fun writeUserFile(game: String, name: String, data: ByteArray): Boolean = try {
    val file = userFile(game, name)
    file?.parentFile?.mkdirs()
    file?.writeBytes(data)
    file != null
} catch (e: Exception) {
    false
}

internal actual fun readUserFile(game: String, name: String): ByteArray? = try {
    userFile(game, name)?.takeIf { it.isFile }?.readBytes()
} catch (e: Exception) {
    null
}

internal actual fun platformName() = "Android"

@Composable
internal actual fun ApplySafeInsets(game: Game) {
    val insets = WindowInsets.safeDrawing
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    SideEffect {
        game.setInsets(
            insets.getLeft(density, direction),
            insets.getTop(density),
            insets.getRight(density, direction),
            insets.getBottom(density)
        )
    }
}

internal actual fun platformAssetFallback(path: String): ByteArray? = null
