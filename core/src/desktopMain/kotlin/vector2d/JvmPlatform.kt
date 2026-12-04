package vector2d

import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import javax.imageio.ImageIO
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.FloatControl
import javax.sound.sampled.LineEvent
import kotlin.math.log10
import kotlin.math.max
import kotlin.system.exitProcess

// ---------- Общие помощники для JVM (десктоп) ----------

/** Звук запускается в отдельном потоке: открытие аудиоустройства занимает десятки миллисекунд. */
private val soundThread = Executors.newSingleThreadExecutor { task ->
    Thread(task, "vector2d-sound").apply { isDaemon = true }
}

/** Загрузка файлов идёт здесь, а не в потоке игры. */
private val loaderThread = Executors.newSingleThreadExecutor { task ->
    Thread(task, "vector2d-loader").apply { isDaemon = true }
}

private class JvmSound(private val format: AudioFormat, private val data: ByteArray) : SoundPlayer {
    private val playing = CopyOnWriteArrayList<Clip>()
    private val idle = ConcurrentLinkedQueue<Clip>()

    override fun play(volume: Float, loop: Boolean) {
        soundThread.execute { start(volume, loop) }
    }

    override fun stop() {
        soundThread.execute { for (clip in playing) clip.stop() }
    }

    /** Заранее открывает один клип, чтобы первый звук не запаздывал. */
    fun warmUp() {
        soundThread.execute {
            try {
                idle.add(newClip())
            } catch (e: Exception) {
                // Нет звукового устройства: ошибку покажет первый play.
            }
        }
    }

    private fun start(volume: Float, loop: Boolean) {
        try {
            val clip = idle.poll() ?: newClip()
            setVolume(clip, volume)
            clip.framePosition = 0
            playing.add(clip)
            clip.loop(if (loop) Clip.LOOP_CONTINUOUSLY else 0)
        } catch (e: Exception) {
            Assets.log("Не удалось воспроизвести звук: ${e.message}")
        }
    }

    private fun newClip(): Clip {
        val clip = AudioSystem.getClip()
        clip.open(format, data, 0, data.size)
        clip.addLineListener { event ->
            if (event.type == LineEvent.Type.STOP) {
                playing.remove(clip)
                // Готовый клип оставляем для повторного запуска, лишние закрываем.
                if (idle.size < MAX_IDLE) idle.add(clip) else clip.close()
            }
        }
        return clip
    }

    private fun setVolume(clip: Clip, volume: Float) {
        if (!clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) return
        val gain = clip.getControl(FloatControl.Type.MASTER_GAIN) as FloatControl
        val decibels = 20f * log10(max(volume, 0.0001f))
        gain.value = decibels.coerceIn(gain.minimum, gain.maximum)
    }

    private companion object {
        const val MAX_IDLE = 6
    }
}

/** Звук из байтов. На десктопе из коробки: wav, aiff, au. null — формат не поддержан. */
fun jvmDecodeSound(bytes: ByteArray): SoundPlayer? = try {
    var stream = AudioSystem.getAudioInputStream(ByteArrayInputStream(bytes))
    if (stream.format.encoding != AudioFormat.Encoding.PCM_SIGNED) {
        stream = AudioSystem.getAudioInputStream(AudioFormat.Encoding.PCM_SIGNED, stream)
    }
    val sound = JvmSound(stream.format, stream.readBytes())
    sound.warmUp()
    sound
} catch (e: Exception) {
    Assets.log("Формат звука не поддерживается на десктопе (нужен wav/aiff/au)")
    null
}

private fun userFile(game: String, name: String): File? {
    if (name.contains("..") || name.startsWith("/")) return null
    val folder = game.replace(Regex("[^A-Za-z0-9А-Яа-я_-]"), "_")
    return File(System.getProperty("user.home"), ".vector2d/$folder/$name")
}

fun jvmWriteUserFile(game: String, name: String, data: ByteArray): Boolean = try {
    val file = userFile(game, name)
    file?.parentFile?.mkdirs()
    file?.writeBytes(data)
    file != null
} catch (e: Exception) {
    false
}

fun jvmReadUserFile(game: String, name: String): ByteArray? = try {
    userFile(game, name)?.takeIf { it.isFile }?.readBytes()
} catch (e: Exception) {
    null
}

/**
 * Платформа для запуска без Gradle (Swing).
 * Файлы игры берутся из app/src/commonMain/composeResources/files,
 * сохранения лежат в ~/.vector2d/<название игры>/.
 */
class JvmPlatform(
    private val gameTitle: String,
    private val assetsDir: File = File("app/src/commonMain/composeResources/files"),
    private val gameThread: ((() -> Unit) -> Unit)? = null
) : Platform {

    override val name: String = "Desktop (${System.getProperty("os.name")})"

    override fun log(message: String) {
        System.err.println("[Vector2D] $message")
    }

    private fun find(path: String): File? =
        listOf(File(assetsDir, path), File(path)).firstOrNull { it.isFile }

    /**
     * Читает и разбирает файл в отдельном потоке, чтобы большая картинка не подвешивала игру.
     * Результат возвращается в поток игры (gameThread). Без gameThread всё идёт сразу (для тестов).
     */
    private fun <T> load(work: () -> T?, onResult: (T?) -> Unit) {
        val deliver = gameThread
        if (deliver == null) {
            onResult(work())
            return
        }
        loaderThread.execute {
            val result = try {
                work()
            } catch (e: Exception) {
                null
            }
            deliver { onResult(result) }
        }
    }

    override fun readBytes(path: String, onResult: (ByteArray?) -> Unit) {
        load({ find(path)?.readBytes() }, onResult)
    }

    private fun textureOf(img: java.awt.image.BufferedImage): Texture {
        val alpha = ByteArray(img.width * img.height)
        for (y in 0 until img.height) for (x in 0 until img.width) {
            alpha[y * img.width + x] = (img.getRGB(x, y) ushr 24).toByte()
        }
        return Texture(img, img.width, img.height, alpha)
    }

    override fun loadImage(path: String, onResult: (Texture?) -> Unit) {
        load({ find(path)?.let { ImageIO.read(it) }?.let { textureOf(it) } }, onResult)
    }

    override fun decodeImage(bytes: ByteArray, onResult: (Texture?) -> Unit) {
        load({ ImageIO.read(java.io.ByteArrayInputStream(bytes))?.let { textureOf(it) } }, onResult)
    }

    override fun loadSound(path: String, onResult: (SoundPlayer?) -> Unit) {
        load({ find(path)?.let { jvmDecodeSound(it.readBytes()) } }, onResult)
    }

    override fun saveFile(name: String, data: ByteArray) =
        jvmWriteUserFile(gameTitle, name, data)

    override fun loadFile(name: String) = jvmReadUserFile(gameTitle, name)

    override fun quit() {
        exitProcess(0)
    }
}
