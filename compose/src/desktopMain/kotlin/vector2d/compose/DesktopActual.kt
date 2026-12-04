package vector2d.compose

import androidx.compose.runtime.Composable
import vector2d.Game

import vector2d.SoundPlayer
import vector2d.jvmDecodeSound
import vector2d.jvmReadUserFile
import vector2d.jvmWriteUserFile

internal actual fun decodeSound(bytes: ByteArray, onResult: (SoundPlayer?) -> Unit) {
    onResult(jvmDecodeSound(bytes))
}

internal actual fun writeUserFile(game: String, name: String, data: ByteArray) =
    jvmWriteUserFile(game, name, data)

internal actual fun readUserFile(game: String, name: String) = jvmReadUserFile(game, name)

internal actual fun platformName() = "Desktop (${System.getProperty("os.name")})"

@Composable
internal actual fun ApplySafeInsets(game: Game) {
    // Безопасных отступов на этой платформе нет.
}

internal actual fun platformAssetFallback(path: String): ByteArray? = vector2d.jvmFindAsset(path)
