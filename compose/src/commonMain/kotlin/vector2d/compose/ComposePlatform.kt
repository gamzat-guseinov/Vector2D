package vector2d.compose

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import vector2d.Platform
import vector2d.SoundPlayer
import vector2d.Texture

// Эти четыре функции у каждой платформы свои (см. androidMain, iosMain, desktopMain, jsMain).
internal expect fun decodeSound(bytes: ByteArray, onResult: (SoundPlayer?) -> Unit)

internal expect fun writeUserFile(game: String, name: String, data: ByteArray): Boolean

internal expect fun readUserFile(game: String, name: String): ByteArray?

internal expect fun platformName(): String

/** Платформа для всех Compose-целей. Файлы игры читаются через assets (см. App.kt). */
internal class ComposePlatform(
    private val gameTitle: String,
    private val scope: CoroutineScope,
    private val assets: suspend (String) -> ByteArray,
    private val onQuit: () -> Unit
) : Platform {

    override val name: String = platformName()

    override fun log(message: String) {
        println("[Vector2D] $message")
    }

    override fun readBytes(path: String, onResult: (ByteArray?) -> Unit) {
        scope.launch {
            val bytes = try {
                assets(path)
            } catch (e: Throwable) {
                null
            }
            onResult(bytes)
        }
    }

    @OptIn(ExperimentalResourceApi::class)
    private fun textureOf(bytes: ByteArray?): Texture? = try {
        bytes?.decodeToImageBitmap()?.let { bmp ->
            val pixels = IntArray(bmp.width * bmp.height)
            bmp.readPixels(pixels)
            val alpha = ByteArray(pixels.size) { (pixels[it] ushr 24).toByte() }
            Texture(bmp, bmp.width, bmp.height, alpha)
        }
    } catch (e: Throwable) {
        null
    }

    override fun loadImage(path: String, onResult: (Texture?) -> Unit) {
        readBytes(path) { bytes -> onResult(textureOf(bytes)) }
    }

    override fun decodeImage(bytes: ByteArray, onResult: (Texture?) -> Unit) {
        onResult(textureOf(bytes))
    }

    override fun loadSound(path: String, onResult: (SoundPlayer?) -> Unit) {
        readBytes(path) { bytes ->
            if (bytes == null) onResult(null) else decodeSound(bytes, onResult)
        }
    }

    override fun saveFile(name: String, data: ByteArray) = writeUserFile(gameTitle, name, data)

    override fun loadFile(name: String) = readUserFile(gameTitle, name)

    override fun quit() = onQuit()
}

/**
 * Передаёт игре безопасные отступы (чёлка, системные панели). На Android и iOS читает их у системы,
 * на десктопе и в вебе ничего не делает: там отступов нет, а Compose-версия среды запуска может не иметь нужного API.
 */
@androidx.compose.runtime.Composable
internal expect fun ApplySafeInsets(game: vector2d.Game)

/** Файл игры на десктопе, если стандартное чтение ресурсов его не нашло. На других платформах null. */
internal expect fun platformAssetFallback(path: String): ByteArray?

private const val RESOURCES_ROOT = "composeResources/vector2d.app.resources/files/"

/**
 * Читает файл игры из папки composeResources/files. Сначала стандартным способом Compose,
 * а если не получилось (среда запуска не копирует ресурсы), ищет файл рядом с проектом на десктопе.
 */
@OptIn(org.jetbrains.compose.resources.InternalResourceApi::class)
suspend fun readGameAsset(path: String): ByteArray =
    try {
        org.jetbrains.compose.resources.readResourceBytes(RESOURCES_ROOT + path)
    } catch (e: Throwable) {
        platformAssetFallback(path) ?: throw e
    }
