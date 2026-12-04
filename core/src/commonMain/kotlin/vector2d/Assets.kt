package vector2d

/**
 * Загрузка картинок, звуков и файлов. Обычно им пользуются через Game:
 * sound(), preload(), readText(), saveText().
 * Запросы, пришедшие до готовности платформы, ждут и выполняются позже.
 */
object Assets {
    private var platform: Platform? = null
    private val waitingForPlatform = ArrayList<(Platform) -> Unit>()
    private val images = HashMap<String, Texture?>()
    private val imageWaiters = HashMap<String, MutableList<(Texture?) -> Unit>>()
    private val sounds = HashMap<String, Sound>()

    private val imageTypes = setOf("png", "jpg", "jpeg", "gif", "bmp", "webp")
    private val soundTypes = setOf("wav", "ogg", "mp3", "aiff", "aif", "m4a")

    /** Подключает платформу. Вызывает бэкенд (окно). */
    fun attach(newPlatform: Platform) {
        platform = newPlatform
        val queued = waitingForPlatform.toList()
        waitingForPlatform.clear()
        for (action in queued) action(newPlatform)
    }

    /** Название платформы: Android, iOS, Desktop, Web. */
    val platformName: String get() = platform?.name ?: "не подключена"

    fun log(message: String) {
        val p = platform
        if (p != null) p.log(message) else println("[Vector2D] $message")
    }

    private fun whenReady(action: (Platform) -> Unit) {
        val p = platform
        if (p != null) action(p) else waitingForPlatform.add(action)
    }

    fun image(path: String, onResult: (Texture?) -> Unit) {
        if (images.containsKey(path)) {
            onResult(images[path])
            return
        }
        val waiters = imageWaiters[path]
        if (waiters != null) {
            waiters.add(onResult)
            return
        }
        imageWaiters[path] = arrayListOf(onResult)
        whenReady { p ->
            p.loadImage(path) { texture ->
                if (texture == null) log("Не удалось загрузить картинку: $path")
                images[path] = texture
                imageWaiters.remove(path)?.forEach { it(texture) }
            }
        }
    }

    /** GIF, собранный в одну картинку: кадры лежат сеткой, delays — длительность каждого кадра в секундах. */
    class GifSheet(
        val texture: Texture,
        val frameWidth: Int,
        val frameHeight: Int,
        val columns: Int,
        val count: Int,
        val delays: FloatArray
    )

    private val gifs = HashMap<String, GifSheet?>()
    private val gifWaiters = HashMap<String, MutableList<(GifSheet?) -> Unit>>()

    /** Загружает GIF и раскладывает кадры в одну картинку (не шире 2048 пикселей). Результат запоминается. */
    fun gif(path: String, onResult: (GifSheet?) -> Unit) {
        if (gifs.containsKey(path)) {
            onResult(gifs[path])
            return
        }
        val waiters = gifWaiters[path]
        if (waiters != null) {
            waiters.add(onResult)
            return
        }
        gifWaiters[path] = arrayListOf(onResult)
        val finish = { sheet: GifSheet? ->
            if (sheet == null) log("Не удалось загрузить GIF: $path")
            gifs[path] = sheet
            gifWaiters.remove(path)?.forEach { it(sheet) }
        }
        whenReady { p ->
            p.readBytes(path) { bytes ->
                val decoded = if (bytes == null) null else GifDecoder.decode(bytes)
                if (decoded == null) {
                    finish(null)
                } else {
                    val n = decoded.frames.size
                    val cols = maxOf(1, minOf(n, 2048 / decoded.width))
                    val rows = (n + cols - 1) / cols
                    val sw = cols * decoded.width
                    val sh = rows * decoded.height
                    val sheet = IntArray(sw * sh)
                    for (i in 0 until n) {
                        val ox = (i % cols) * decoded.width
                        val oy = (i / cols) * decoded.height
                        val frame = decoded.frames[i]
                        for (y in 0 until decoded.height) {
                            frame.copyInto(sheet, (oy + y) * sw + ox, y * decoded.width, (y + 1) * decoded.width)
                        }
                    }
                    p.decodeImage(PngWriter.encode(sheet, sw, sh)) { tex ->
                        finish(
                            if (tex == null) null
                            else GifSheet(tex, decoded.width, decoded.height, cols, n,
                                FloatArray(n) { decoded.delaysMs[it] / 1000f })
                        )
                    }
                }
            }
        }
    }

    fun sound(path: String): Sound = sounds.getOrPut(path) {
        val sound = Sound(path)
        whenReady { p ->
            p.loadSound(path) { player ->
                if (player == null) log("Не удалось загрузить звук: $path")
                sound.loaded(player)
            }
        }
        sound
    }

    fun readBytes(path: String, onResult: (ByteArray?) -> Unit) {
        whenReady { p ->
            p.readBytes(path) { bytes ->
                if (bytes == null) log("Не удалось прочитать файл: $path")
                onResult(bytes)
            }
        }
    }

    /** Грузит всё по списку (тип определяется по расширению). */
    fun preload(paths: List<String>, onDone: () -> Unit) {
        if (paths.isEmpty()) {
            onDone()
            return
        }
        var left = paths.size
        val oneDone = {
            left -= 1
            if (left == 0) onDone()
        }
        for (path in paths) {
            when (path.substringAfterLast('.').lowercase()) {
                "gif" -> gif(path) { oneDone() }
                in imageTypes -> image(path) { oneDone() }
                in soundTypes -> sound(path).whenFinished { oneDone() }
                else -> readBytes(path) { oneDone() }
            }
        }
    }

    fun save(name: String, data: ByteArray): Boolean {
        val p = platform
        if (p == null) {
            log("Сохранение невозможно: платформа ещё не готова")
            return false
        }
        return p.saveFile(name, data)
    }

    fun load(name: String): ByteArray? = platform?.loadFile(name)

    fun quit() {
        platform?.quit()
    }
}
