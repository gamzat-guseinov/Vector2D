package vector2d

/**
 * Картинка из assets. Грузится в фоне: пока не готова, ничего не рисуется.
 *
 * Умеет три вещи сверх обычной картинки:
 * - обрезка: показать только часть файла (`crop`);
 * - лист спрайтов: файл с кадрами в сетке, из него собираются анимации (`sheet`, `animation`, `play`);
 * - GIF: путь с `.gif` проигрывается сам, `crop` обрезает каждый кадр.
 */
class Sprite(private val path: String) : GameObject() {

    var texture: Texture? = null
        private set

    private var failed = false

    /** Брать размер из файла. Выключается, если размер задан вручную. */
    internal var fitToImage = true

    // ---------- Кадры ----------

    private class Rect(val x: Int, val y: Int, val w: Int, val h: Int)
    private class Clip(val frames: List<Int>, val durations: FloatArray, val loop: Boolean)

    private var gif: Assets.GifSheet? = null
    private var sheetW = 0
    private var sheetH = 0
    private var sheetMargin = 0
    private var sheetSpacing = 0
    private val manualFrames = ArrayList<Rect>()
    private var cropRect: Rect? = null

    // Вырезанные кадры целого файла и то, что показано сейчас (после обрезки).
    private var cells: List<Rect> = emptyList()
    private var shown: Rect? = null
    private var frameNumber = 0

    private val clips = HashMap<String, Clip>()
    private var clip: Clip? = null
    private var clipName: String? = null
    private var clipPos = 0
    private var clipTime = 0f
    private var running = false
    private var onFinish: (() -> Unit)? = null
    private var userControl = false

    /** Во сколько раз быстрее (больше 1) или медленнее (меньше 1) идёт анимация. */
    var animationSpeed = 1f

    init {
        val ready = { tex: Texture? ->
            texture = tex
            failed = tex == null
            if (tex != null) rebuild()
            pendingBake?.invoke()
            pendingBake = null
        }
        if (path.endsWith(".gif", ignoreCase = true)) {
            Assets.gif(path) { sheet ->
                gif = sheet
                if (sheet != null) {
                    // GIF сам становится анимацией «default»: она играет, пока ты не управляешь спрайтом.
                    clips["default"] = Clip(List(sheet.count) { it }, sheet.delays, true)
                    if (!userControl && clip == null) {
                        clip = clips["default"]; clipName = "default"; running = true
                    }
                }
                ready(sheet?.texture)
            }
        } else {
            Assets.image(path, ready)
        }
    }

    // ---------- Настройка кадров ----------

    /**
     * Нарезает файл на кадры одинакового размера (сетка слева направо, сверху вниз). Кадры нумеруются с нуля.
     * margin — отступ от краёв файла, spacing — промежуток между кадрами, оба в пикселях.
     * hero.sheet(32, 48)
     */
    fun sheet(frameWidth: Int, frameHeight: Int, margin: Int = 0, spacing: Int = 0) {
        require(frameWidth > 0 && frameHeight > 0) { "[Vector2D] sheet: размер кадра должен быть больше нуля" }
        sheetW = frameWidth; sheetH = frameHeight; sheetMargin = margin; sheetSpacing = spacing
        manualFrames.clear()
        userControl = true
        rebuild()
    }

    /** Добавляет кадр вручную: прямоугольник файла (x, y, ширина, высота). Для листов с кадрами разного размера. */
    fun frame(x: Int, y: Int, width: Int, height: Int) {
        manualFrames.add(Rect(x, y, width, height))
        sheetW = 0; sheetH = 0
        userControl = true
        rebuild()
    }

    /**
     * Обрезает: показывается только прямоугольник (x, y, ширина, высота).
     * У листа и GIF прямоугольник отсчитывается внутри каждого кадра, у обычной картинки внутри файла.
     * Размер спрайта подстраивается под обрезанный кусок.
     * logo.crop(0, 0, 64, 64)
     */
    fun crop(x: Int, y: Int, width: Int, height: Int) {
        cropRect = Rect(x, y, width, height)
        rebuild()
    }

    /** Снимает обрезку. */
    fun resetCrop() {
        cropRect = null
        rebuild()
    }

    /** Сколько кадров в листе или GIF (0, пока файл не загрузился; у обычной картинки 1). */
    val frameCount: Int get() = cells.size

    private fun rebuild() {
        val tex = texture ?: return
        cells = when {
            gif != null -> {
                val g = gif!!
                List(g.count) { Rect((it % g.columns) * g.frameWidth, (it / g.columns) * g.frameHeight, g.frameWidth, g.frameHeight) }
            }
            manualFrames.isNotEmpty() -> manualFrames.toList()
            sheetW > 0 -> {
                val cols = maxOf(0, (tex.width - 2 * sheetMargin + sheetSpacing) / (sheetW + sheetSpacing))
                val rows = maxOf(0, (tex.height - 2 * sheetMargin + sheetSpacing) / (sheetH + sheetSpacing))
                List(cols * rows) {
                    Rect(sheetMargin + (it % cols) * (sheetW + sheetSpacing), sheetMargin + (it / cols) * (sheetH + sheetSpacing), sheetW, sheetH)
                }
            }
            else -> listOf(Rect(0, 0, tex.width, tex.height))
        }
        showFrame(frameNumber)
    }

    private fun showFrame(index: Int) {
        if (cells.isEmpty()) { shown = null; return }
        frameNumber = index.coerceIn(0, cells.size - 1)
        val cell = cells[frameNumber]
        val c = cropRect
        val r = if (c == null) cell else {
            val x = c.x.coerceIn(0, cell.w - 1)
            val y = c.y.coerceIn(0, cell.h - 1)
            Rect(cell.x + x, cell.y + y, minOf(c.w, cell.w - x), minOf(c.h, cell.h - y))
        }
        shown = r
        if (fitToImage) {
            width = r.w.toFloat()
            height = r.h.toFloat()
        }
    }

    // ---------- Анимации ----------

    /**
     * Описывает анимацию: какие кадры (номера в листе) идут подряд и с какой скоростью.
     * hero.animation("run", 4..9, fps = 12)
     * hero.animation("jump", listOf(10, 11, 12), fps = 8, loop = false)
     */
    fun animation(name: String, frames: Iterable<Int>, fps: Number = 10, loop: Boolean = true) {
        val list = frames.toList()
        require(list.isNotEmpty()) { "[Vector2D] animation \"$name\": нет кадров" }
        val frameTime = 1f / fps.toFloat().coerceAtLeast(0.01f)
        clips[name] = Clip(list, FloatArray(list.size) { frameTime }, loop)
        userControl = true
    }

    /** То же, но с длительностью каждого кадра в секундах (как в GIF). */
    fun animation(name: String, frames: Iterable<Int>, durations: List<Number>, loop: Boolean = true) {
        val list = frames.toList()
        require(list.isNotEmpty()) { "[Vector2D] animation \"$name\": нет кадров" }
        require(durations.size == list.size) { "[Vector2D] animation \"$name\": длительностей ${durations.size}, кадров ${list.size}" }
        clips[name] = Clip(list, FloatArray(list.size) { durations[it].toFloat() }, loop)
        userControl = true
    }

    /**
     * Запускает анимацию. Если она уже идёт, не перезапускает (удобно вызывать каждый кадр).
     * loop = null — как задано в `animation`. onFinish вызывается, когда анимация без цикла дошла до конца.
     * onUpdate { hero.play(if (moving) "run" else "idle") }
     */
    fun play(name: String, loop: Boolean? = null, onFinish: (() -> Unit)? = null) {
        val base = clips[name] ?: error("[Vector2D] play: нет анимации \"$name\". Сначала animation(\"$name\", ...)")
        userControl = true
        if (clipName == name && running) return
        clip = if (loop == null || loop == base.loop) base else Clip(base.frames, base.durations, loop)
        clipName = name
        clipPos = 0
        clipTime = 0f
        running = true
        this.onFinish = onFinish
        showFrame(clip!!.frames[0])
    }

    /** Останавливает анимацию на текущем кадре. */
    fun stop() {
        running = false
        userControl = true
    }

    /** Продолжает остановленную анимацию. */
    fun resume() {
        if (clip != null) running = true
    }

    /** Имя играющей анимации (null, если ничего не играет). */
    val currentAnimation: String? get() = if (running) clipName else null

    val isPlaying: Boolean get() = running

    /** Номер показанного кадра. Присвоение останавливает анимацию и показывает кадр. */
    var frame: Int
        get() = frameNumber
        set(value) {
            running = false
            userControl = true
            showFrame(value)
        }

    override fun update(dt: Float) {
        super.update(dt)
        val c = clip ?: return
        if (!running || cells.isEmpty()) return
        clipTime += dt * animationSpeed
        var moved = false
        while (true) {
            val d = c.durations[clipPos].coerceAtLeast(0.001f)
            if (clipTime < d) break
            clipTime -= d
            clipPos++
            moved = true
            if (clipPos >= c.frames.size) {
                if (c.loop) {
                    clipPos = 0
                } else {
                    clipPos = c.frames.size - 1
                    running = false
                    showFrame(c.frames[clipPos])
                    val done = onFinish
                    onFinish = null
                    done?.invoke()
                    return
                }
            }
        }
        if (moved) showFrame(c.frames[clipPos])
    }

    override fun draw(renderer: Renderer, viewport: Viewport, camera: Camera) {
        val center = screenCenter(viewport, camera)
        val size = screenSize(camera)
        val tex = texture
        val part = shown

        if (tex != null && part != null) {
            if (part.x == 0 && part.y == 0 && part.w == tex.width && part.h == tex.height) {
                renderer.drawTexture(tex, center, size, rotation, alpha)
            } else {
                renderer.drawTexturePart(tex, part.x, part.y, part.w, part.h, center, size, rotation, alpha)
            }
        } else if (failed) {
            // Файл не найден: розовая заглушка, чтобы ошибку было видно.
            renderer.drawBox(center, size, rotation, Color(1f, 0f, 1f, alpha))
        }
        drawOutline(renderer, viewport, camera)
    }

    // ---------- Хитбокс по картинке ----------

    private var pendingBake: (() -> Unit)? = null

    /**
     * Запекает хитбокс по форме картинки: находит контур непрозрачной части и упрощает до многоугольника.
     * Задай размер спрайта, `sheet` и `crop` до этого вызова. У листа и GIF берётся показанный сейчас кадр. Картинка грузится в фоне, пока её нет, хитбокс остаётся
     * обычным, а запекание произойдёт сразу после загрузки. Результат запоминается для того же файла.
     * tree.hitbox from picture: sprite("tree.png") { bakeHitbox() }
     *
     * tolerance — допуск в пикселях картинки: меньше — точнее, но больше вершин (по умолчанию 2).
     * alphaThreshold — с какой прозрачности (0..255) пиксель считается твёрдым.
     * Дырки внутри и мелкие отдельные пятна игнорируются. Контур можно посмотреть по F1 или записать
     * через hitboxToJson().
     */
    fun bakeHitbox(tolerance: Number = 2, alphaThreshold: Int = 128) {
        val tol = tolerance.toFloat()
        val run = {
            val tex = texture
            if (tex != null) applyBake(tex, tol, alphaThreshold)
        }
        if (texture != null) run() else pendingBake = run
    }

    private fun applyBake(tex: Texture, tolerance: Float, threshold: Int) {
        val alpha = tex.alpha
        val part = shown
        if (alpha == null || part == null) {
            Assets.log("bakeHitbox: платформа не дала прозрачность картинки $path, хитбокс остался прямоугольным")
            return
        }
        // Берём прозрачность только показанного куска (кадра листа, GIF или обрезки).
        val key = "$path|$tolerance|$threshold|${part.x},${part.y},${part.w},${part.h}"
        val points = HitboxBaker.cached(key) ?: run {
            val region = ByteArray(part.w * part.h)
            for (y in 0 until part.h) alpha.copyInto(region, y * part.w, (part.y + y) * tex.width + part.x, (part.y + y) * tex.width + part.x + part.w)
            HitboxBaker.bake(region, part.w, part.h, tolerance, threshold)?.also { HitboxBaker.remember(key, it) }
        }
        if (points == null) {
            Assets.log("bakeHitbox: в картинке $path нет непрозрачных пикселей")
            return
        }
        // Из пикселей картинки в размер спрайта.
        val kx = width / part.w
        val ky = height / part.h
        hitboxPolygon(*Array<Number>(points.size) { if (it % 2 == 0) points[it] * kx else points[it] * ky })
    }
}
