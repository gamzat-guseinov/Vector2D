package vector2d

/**
 * Всё, что зависит от системы: файлы, картинки, звук, сохранения.
 * Ядро движка знает только этот интерфейс, поэтому оно одинаково работает
 * на Android, iOS, Windows, macOS, Linux и в браузере.
 * Результаты загрузки приходят через onResult: в браузере чтение асинхронно.
 */
interface Platform {
    val name: String

    fun log(message: String)

    /** Читает файл из assets (то, что упаковано вместе с игрой). */
    fun readBytes(path: String, onResult: (ByteArray?) -> Unit)

    fun loadImage(path: String, onResult: (Texture?) -> Unit)

    /** Превращает байты картинки (PNG, JPEG) в текстуру. Нужна, чтобы собрать картинку из кадров GIF. */
    fun decodeImage(bytes: ByteArray, onResult: (Texture?) -> Unit)

    fun loadSound(path: String, onResult: (SoundPlayer?) -> Unit)

    /** Сохраняет файл игрока в личную папку игры. */
    fun saveFile(name: String, data: ByteArray): Boolean

    fun loadFile(name: String): ByteArray?

    fun quit()
}

/** Загруженный звук, готовый к воспроизведению (даёт платформа). */
interface SoundPlayer {
    fun play(volume: Float, loop: Boolean)

    /** Останавливает все запущенные копии этого звука. */
    fun stop()
}
