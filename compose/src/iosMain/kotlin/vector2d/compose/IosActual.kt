@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package vector2d.compose

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import vector2d.Game

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.posix.memcpy
import vector2d.SoundPlayer

private fun ByteArray.toNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

private fun NSData.toByteArray(): ByteArray {
    val result = ByteArray(length.toInt())
    if (result.isNotEmpty()) result.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return result
}

private class IosSound(private val data: NSData) : SoundPlayer {
    private val players = ArrayList<AVAudioPlayer>()

    override fun play(volume: Float, loop: Boolean) {
        // Закончивший играть плеер используем снова: создавать новый дорого.
        val player = players.firstOrNull { !it.playing } ?: AVAudioPlayer(data = data, error = null).also {
            it.prepareToPlay()
            players.add(it)
        }
        player.currentTime = 0.0
        player.volume = volume
        player.numberOfLoops = if (loop) -1 else 0
        player.play()
    }

    override fun stop() {
        for (player in players) player.stop()
        players.clear()
    }
}

internal actual fun decodeSound(bytes: ByteArray, onResult: (SoundPlayer?) -> Unit) {
    onResult(IosSound(bytes.toNSData()))
}

private fun userPath(game: String, name: String): String? {
    if (name.contains("..")) return null
    val root = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
        .firstOrNull() as? String ?: return null
    val folder = game.replace(Regex("[^A-Za-z0-9_-]"), "_")
    NSFileManager.defaultManager.createDirectoryAtPath("$root/$folder", true, null, null)
    return "$root/$folder/$name"
}

internal actual fun writeUserFile(game: String, name: String, data: ByteArray): Boolean {
    val path = userPath(game, name) ?: return false
    return data.toNSData().writeToFile(path, true)
}

internal actual fun readUserFile(game: String, name: String): ByteArray? {
    val path = userPath(game, name) ?: return null
    return NSData.dataWithContentsOfFile(path)?.toByteArray()
}

internal actual fun platformName() = "iOS"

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
