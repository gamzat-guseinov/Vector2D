package vector2d

import kotlin.math.roundToInt

/**
 * Описание игры. Возвращает готовую игру, а окно показывает платформа:
 *
 *     fun myGame() = game("Моя игра", 800, 600) {
 *         val player = rectangle(0, 0, 40, 40) { physics() }
 *     }
 */
fun game(
    title: String = "Vector2D",
    width: Int = 900,
    height: Int = 600,
    setup: Game.() -> Unit
): Game {
    val game = Game(title, width, height)
    game.setup()
    return game
}

class Game(val title: String, val width: Int, val height: Int) {

    val camera = Camera()
    val world = PhysicsWorld()
    val debug = Debug()

    var background = Color.hex("101522")

    /** Пауза: замирают физика, таймеры и анимации. Ввод продолжает работать. */
    var paused = false

    /** Где на экране точка (0, 0) мира. По умолчанию — центр окна. */
    var origin: Anchor
        get() = viewport.origin
        set(value) {
            viewport.origin = value
        }

    /** Гравитация (пикселей/с²). 0 — невесомость, для видов сверху. */
    var gravity: Float
        get() = world.gravity
        set(value) {
            world.gravity = value
        }

    /**
     * Скорость времени: 1 — обычная, 0.5 — замедление, 2 — ускорение, 0 — всё замерло
     * (в отличие от paused, таймеры с ignoreTimeScale продолжают идти).
     */
    var timeScale = 1f

    /** Сколько секунд идёт игра. */
    var time = 0f
        private set

    var fps = 0
        private set

    /** Размер окна и положение поля в нём (см. scaleMode). */
    val screen = Screen(width.toFloat(), height.toFloat())

    /** Как поле подгоняется под окно: FIT — чёрные поля, EXPAND — окно целиком. */
    var scaleMode: ScaleMode
        get() = screen.mode
        set(value) {
            screen.mode = value
            resize(screen.pixelWidth, screen.pixelHeight)
        }

    /** Видимая ширина и высота в игровых пикселях (при EXPAND зависят от окна). */
    val viewWidth: Float get() = screen.width
    val viewHeight: Float get() = screen.height

    internal val viewport = Viewport(width.toFloat(), height.toFloat())
    private val resizeHandlers = ArrayList<(Float, Float) -> Unit>()
    internal val input = Input()

    private val hudCamera = Camera()
    private val objects = ArrayList<GameObject>()
    private val drawOrder = ArrayList<GameObject>()
    private val snapshot = ArrayList<GameObject>()
    private val timers = ArrayList<Timer>()
    private val updateHandlers = ArrayList<(Float) -> Unit>()
    private val keyDownHandlers = HashMap<Key, MutableList<() -> Unit>>()
    private val keyUpHandlers = HashMap<Key, MutableList<() -> Unit>>()
    private val clickHandlers = ArrayList<(Vec2) -> Unit>()

    private var fpsTime = 0f
    private var fpsFrames = 0

    // ---------- Создание объектов ----------

    fun <T : GameObject> add(obj: T): T {
        obj.game = this
        objects.add(obj)
        obj.name?.let { obj.name = it } // имя, заданное до добавления, регистрируем сейчас
        return obj
    }

    fun remove(obj: GameObject) {
        if (!objects.remove(obj)) return
        val name = obj.name
        if (name != null && named[name] === obj) named.remove(name)
        obj.group?.forget(obj)
        if (obj is Group) for (child in obj.children.toList()) remove(child)
        obj.game = null
    }

    // ---------- Имена объектов ----------

    private val named = HashMap<String, GameObject>()

    /** Вызывается из GameObject.name: возвращает имя, которое удалось назначить. */
    internal fun renameObject(obj: GameObject, old: String?, new: String?): String? {
        if (old == new && new != null && named[new] === obj) return new
        if (old != null && named[old] === obj) named.remove(old)
        if (new == null) return null

        val owner = named[new]
        if (owner != null && owner !== obj) {
            Assets.log("Имя '$new' уже занято другим объектом, оно не назначено")
            if (old != null) named[old] = obj
            return old
        }
        named[new] = obj
        return new
    }

    /**
     * Объект по имени. Если такого нет, игра остановится с понятным сообщением.
     * game["hero"].x = 100
     */
    operator fun get(name: String): GameObject =
        named[name] ?: throw NoSuchElementException(missingNameMessage(name))

    /** Объект по имени или null, если такого нет. */
    fun named(name: String): GameObject? = named[name]

    private fun missingNameMessage(name: String): String {
        val known = named.keys.sorted().take(10)
        val list = if (known.isEmpty()) "ни у одного объекта нет имени" else "есть: ${known.joinToString()}"
        return "Объект с именем '$name' не найден ($list)"
    }

    /** Удаляет все объекты и таймеры. Обработчики клавиш остаются. */
    fun clearScene() {
        for (obj in objects.toList()) remove(obj)
        named.clear()
        timers.clear()
    }

    // ---------- Соединения ----------
    // Объекты должны иметь физику. У hinge, piston, weld, wheel подвижные объекты начинают вращаться (rotates).

    /** Шарнир в точке (x, y): объекты вращаются друг относительно друга. Второй объект null — шарнир прикреплён к миру. */
    fun hinge(a: GameObject, b: GameObject?, x: Number, y: Number): HingeJoint =
        world.makeHinge(a, b, x.toFloat(), y.toFloat())

    /** Поршень: объект скользит вдоль оси (axisX, axisY) от точки (x, y). Второй объект null — мир. */
    fun piston(
        a: GameObject, b: GameObject?, x: Number, y: Number, axisX: Number = 1, axisY: Number = 0
    ): PistonJoint = world.makePiston(a, b, x.toFloat(), y.toFloat(), axisX.toFloat(), axisY.toFloat())

    /** Пружина между центрами объектов. frequency 0 — жёсткий стержень (см. rod). */
    fun spring(a: GameObject, b: GameObject, frequency: Number = 4, damping: Number = 0.5): SpringJoint =
        world.makeSpring(a, b, frequency.toFloat(), damping.toFloat())

    /** Жёсткий стержень: расстояние между центрами не меняется. */
    fun rod(a: GameObject, b: GameObject): SpringJoint = world.makeSpring(a, b, 0f, 0f)

    /** Верёвка: нельзя разойтись дальше maxLength (по умолчанию текущее расстояние). */
    fun rope(a: GameObject, b: GameObject, maxLength: Number? = null): RopeJoint =
        world.makeRope(a, b, maxLength?.toFloat())

    /** Жёсткое соединение: объекты склеены в точке (x, y) и двигаются как одно целое. */
    fun weld(a: GameObject, b: GameObject, x: Number, y: Number): Joint =
        world.makeWeld(a, b, x.toFloat(), y.toFloat())

    /** Колесо с подвеской: wheel крутится и пружинит по оси (по умолчанию вертикальной) относительно car. */
    fun wheel(
        car: GameObject, wheel: GameObject, axisX: Number = 0, axisY: Number = 1,
        frequency: Number = 4, damping: Number = 0.7
    ): WheelJoint =
        world.makeWheel(car, wheel, axisX.toFloat(), axisY.toFloat(), frequency.toFloat(), damping.toFloat())

    /**
     * Особые трение и упругость для столкновений двух слоёв (порядок слоёв не важен).
     * Работает поверх обычных `friction` и `bounce` объектов: для этой пары берутся эти значения.
     * Что не указано (null), остаётся обычным.
     * surface("ice", "player", friction = 0.02)      // на льду скользко
     * surface("trampoline", "player", bounce = 1.2)  // батут подбрасывает выше
     */
    fun surface(layerA: Any, layerB: Any, friction: Number? = null, bounce: Number? = null) {
        world.setSurface(layerA, layerB, friction?.toFloat(), bounce?.toFloat())
    }

    /** Убирает все особые пары трения и упругости. */
    fun clearSurfaces() = world.clearSurfaces()

    /**
     * Трение с миром (b = null) или с другим телом: тормозит скольжение и вращение.
     * Для игр с видом сверху: чем больше force и torque, тем быстрее всё останавливается.
     */
    fun friction(a: GameObject, b: GameObject? = null, force: Number = 5, torque: Number = 1): FrictionJoint =
        world.makeFriction(a, b, force.toFloat(), torque.toFloat())

    /** Блок: когда один груз опускается, второй поднимается. Верёвки идут к точкам (ax, ay) и (bx, by) на потолке. */
    fun pulley(
        a: GameObject, b: GameObject, ax: Number, ay: Number, bx: Number, by: Number, ratio: Number = 1
    ): Joint = world.makePulley(a, b, ax.toFloat(), ay.toFloat(), bx.toFloat(), by.toFloat(), ratio.toFloat())

    /** Тянет объект к точке target (меняй joint.target). Для перетаскивания мышью. */
    fun mouseJoint(obj: GameObject, target: Vec2 = obj.center, force: Number = 1000, frequency: Number = 5): MouseJoint =
        world.makeMouse(obj, target, force.toFloat(), frequency.toFloat())

    /** Группа отрисовки: двигает, поворачивает и прячет сразу несколько объектов. См. Group. */
    fun group(x: Number = 0, y: Number = 0, setup: Group.() -> Unit = {}): Group {
        val obj = add(Group())
        obj.setPosition(x, y)
        obj.setup()
        return obj
    }

    fun rectangle(
        x: Number = 0,
        y: Number = 0,
        width: Number = 50,
        height: Number = 50,
        setup: Rectangle.() -> Unit = {}
    ): Rectangle {
        val obj = add(Rectangle())
        obj.setPosition(x, y)
        obj.setSize(width, height)
        obj.setup()
        return obj
    }

    /** Линия от точки (x1, y1) до точки (x2, y2). line(0, 0, 200, 100, 4) { color = Color.RED } */
    fun line(
        x1: Number,
        y1: Number,
        x2: Number,
        y2: Number,
        thickness: Number = 2,
        setup: Line.() -> Unit = {}
    ): Line {
        val obj = add(Line())
        obj.start = vec2(x1, y1)
        obj.end = vec2(x2, y2)
        obj.thickness = thickness.toFloat()
        obj.setup()
        return obj
    }

    fun circle(
        x: Number = 0,
        y: Number = 0,
        radius: Number = 25,
        setup: Circle.() -> Unit = {}
    ): Circle {
        val obj = add(Circle())
        obj.setPosition(x, y)
        obj.radius = radius.toFloat()
        obj.setup()
        return obj
    }

    fun text(
        text: String,
        x: Number = 0,
        y: Number = 0,
        size: Number = 24,
        setup: Text.() -> Unit = {}
    ): Text {
        val obj = add(Text(text, size.toFloat()))
        obj.setPosition(x, y)
        obj.setup()
        return obj
    }

    fun sprite(
        path: String,
        x: Number = 0,
        y: Number = 0,
        width: Number? = null,
        height: Number? = null,
        setup: Sprite.() -> Unit = {}
    ): Sprite {
        val obj = add(Sprite(path))
        obj.setPosition(x, y)
        obj.fitToImage = width == null && height == null
        if (width != null) obj.width = width.toFloat()
        if (height != null) obj.height = height.toFloat()
        obj.setup()
        return obj
    }

    fun button(
        label: String,
        x: Number = 0,
        y: Number = 0,
        width: Number = 200,
        height: Number = 56,
        setup: Button.() -> Unit = {}
    ): Button {
        val obj = add(Button(label))
        obj.setPosition(x, y)
        obj.setSize(width, height)
        obj.setup()
        return obj
    }

    /** Снимок сцены для лучей. */
    internal fun sceneObjects(): List<GameObject> = objects

    /**
     * Луч из точки (x, y) под углом angle (градусы: 0 — вправо, 90 — вниз).
     * ray(0, 0, 90, 300) { show(); cast() }
     */
    fun ray(
        x: Number,
        y: Number,
        angle: Number = 0,
        distance: Number = 1000,
        setup: Ray.() -> Unit = {}
    ): Ray {
        val obj = add(Ray())
        obj.setPosition(x, y)
        obj.angle = angle.toFloat()
        obj.maxDistance = distance.toFloat()
        obj.setup()
        return obj
    }

    /**
     * Быстрая проверка «что между двумя точками»: первый встреченный объект или null.
     * Подходит для линии видимости: raycast(enemy.center, player.center, ignore = enemy)
     */
    fun raycast(from: Vec2, to: Vec2, ignore: GameObject? = null): RayHit? {
        val way = to - from
        val distance = way.length
        if (distance == 0f) return null
        return castRay(objects, from, way / distance, distance) { it !== ignore }.firstOrNull()
    }

    /** Первый объект с такой меткой (или null). */
    fun find(tag: Any): GameObject? = objects.firstOrNull { it.tag == tag }

    fun findAll(tag: Any): List<GameObject> = objects.filter { it.tag == tag }

    // ---------- Ввод ----------

    /** Удерживается ли клавиша. Работает внутри блока game { }. */
    val Key.isDown: Boolean get() = input.isDown(this)

    /** -1 (A или ←), 0 или 1 (D или →). */
    val axisX: Float
        get() = axis(Key.D, Key.RIGHT, Key.A, Key.LEFT)

    /** -1 (W или ↑), 0 или 1 (S или ↓). Ось Y смотрит вниз. */
    val axisY: Float
        get() = axis(Key.S, Key.DOWN, Key.W, Key.UP)

    private fun axis(plus1: Key, plus2: Key, minus1: Key, minus2: Key): Float {
        val forward = if (plus1.isDown || plus2.isDown) 1f else 0f
        val backward = if (minus1.isDown || minus2.isDown) 1f else 0f
        return forward - backward
    }

    /** Положение мыши в мире. */
    val mouse: Vec2 get() = viewport.toWorld(input.mouse, camera)

    /** Положение мыши в пикселях окна. */
    val mouseScreen: Vec2 get() = input.mouse

    val mouseDown: Boolean get() = input.mouseDown

    fun isMouseOver(obj: GameObject): Boolean {
        if (!obj.isShown) return false
        val point = mouseInWorldOf(obj)
        return obj.contains(obj.group?.worldToInner(point) ?: point)
    }

    private fun mouseInWorldOf(obj: GameObject): Vec2 =
        viewport.toWorld(input.mouse, if (obj.usesHud) hudCamera else camera)

    /** Окно изменило размер. Вызывается при каждом изменении, а не только при повороте. */
    fun onResize(action: (width: Float, height: Float) -> Unit) {
        resizeHandlers.add(action)
    }

    /** Нажатие клавиши (один раз, без повторов). */
    fun onKey(vararg keys: Key, action: () -> Unit) {
        for (key in keys) {
            keyDownHandlers.getOrPut(key) { ArrayList() }.add(action)
        }
    }

    fun onKeyUp(vararg keys: Key, action: () -> Unit) {
        for (key in keys) {
            keyUpHandlers.getOrPut(key) { ArrayList() }.add(action)
        }
    }

    /** Клик левой кнопкой в любое место. position — точка в мире. */
    fun onMouseClick(action: (position: Vec2) -> Unit) {
        clickHandlers.add(action)
    }

    // ---------- Время ----------

    /** Каждый кадр. deltaTime — секунды с прошлого кадра. */
    fun onUpdate(action: (deltaTime: Float) -> Unit) {
        updateHandlers.add(action)
    }

    /** Один раз через N секунд. */
    fun after(seconds: Number, action: () -> Unit): Timer {
        val timer = Timer(seconds.toFloat(), false, 1, action)
        timer.game = this
        timers.add(timer)
        return timer
    }

    /** Каждые N секунд. times — сколько раз (-1 — бесконечно). */
    fun every(seconds: Number, times: Int = -1, action: () -> Unit): Timer {
        val timer = Timer(seconds.toFloat(), true, times, action)
        timer.game = this
        timers.add(timer)
        return timer
    }

    // ---------- Звук, картинки, файлы ----------

    /** Звук. Грузится в фоне, play() можно вызывать сразу. */
    fun sound(path: String): Sound = Assets.sound(path)

    /** Заранее грузит картинки, звуки и файлы. onDone — когда всё готово. */
    fun preload(vararg paths: String, onDone: () -> Unit = {}) {
        Assets.preload(paths.toList(), onDone)
    }

    /** Читает текстовый файл из assets. Ответ приходит в onResult. */
    fun readText(path: String, onResult: (String?) -> Unit) {
        Assets.readBytes(path) { onResult(it?.decodeToString()) }
    }

    /** Читает любой файл из assets. Ответ приходит в onResult. */
    fun readBytes(path: String, onResult: (ByteArray?) -> Unit) {
        Assets.readBytes(path, onResult)
    }

    /** Сохраняет данные игрока (прогресс, настройки). true — получилось. */
    fun saveText(name: String, text: String): Boolean =
        saveBytes(name, text.encodeToByteArray())

    fun saveBytes(name: String, data: ByteArray): Boolean = Assets.save(name, data)

    /** Загружает сохранённое. null — такого файла нет. */
    fun loadText(name: String): String? = loadBytes(name)?.decodeToString()

    fun loadBytes(name: String): ByteArray? = Assets.load(name)

    /** Закрывает игру (где платформа это позволяет). */
    fun quit() {
        Assets.quit()
    }

    // ---------- Для бэкендов: окно вызывает эти функции ----------

    /** Окно получило новый размер (в настоящих пикселях). */
    fun resize(pixelWidth: Number, pixelHeight: Number) {
        screen.resize(pixelWidth.toFloat(), pixelHeight.toFloat())
        viewport.width = screen.width
        viewport.height = screen.height
        placePinned()
        for (handler in resizeHandlers.toList()) handler(screen.width, screen.height)
    }

    /** Закрытые края окна (чёлка, системные панели) в настоящих пикселях. */
    fun setInsets(left: Number, top: Number, right: Number, bottom: Number) {
        screen.setInsets(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
        placePinned()
    }

    private fun placePinned() {
        for (obj in objects) obj.placeOnScreen(screen, viewport.originPoint)
    }

    fun update(rawDelta: Float) {
        countFps(rawDelta)
        if (paused) return

        val realDelta = rawDelta.coerceIn(0f, 0.05f)
        val dt = realDelta * timeScale.coerceAtLeast(0f)
        time += dt

        for (timer in timers.toList()) timer.update(if (timer.ignoreTimeScale) realDelta else dt)
        timers.removeAll { it.finished }

        placePinned()
        // Копия нужна, потому что обработчики могут добавлять и удалять объекты.
        snapshot.clear()
        snapshot.addAll(objects)
        for (obj in snapshot) if (obj.isAlive) obj.update(dt)
        for (handler in updateHandlers.toList()) handler(dt)

        world.step(snapshot, dt)
        camera.update(dt)
    }

    internal fun reschedule(timer: Timer) {
        if (timer !in timers) timers.add(timer)
    }

    private fun countFps(rawDelta: Float) {
        fpsTime += rawDelta
        fpsFrames += 1
        if (fpsTime >= 0.5f) {
            fps = (fpsFrames / fpsTime).roundToInt()
            fpsTime = 0f
            fpsFrames = 0
        }
    }

    fun render(renderer: Renderer) {
        placePinned()
        renderer.clear(background)
        debug.drawBackground(renderer, viewport, camera)

        drawOrder.clear()
        drawOrder.addAll(objects)
        sortByZIndex(drawOrder)
        for (obj in drawOrder) {
            if (obj.visible && obj.group == null) {
                obj.draw(renderer, viewport, if (obj.ui) hudCamera else camera)
            }
        }

        debug.drawForeground(renderer, viewport, camera, input, objects, fps)
    }

    fun keyDown(key: Key) {
        if (!input.press(key)) return // повтор при удержании игнорируем
        if (key == Key.F1) debug.enabled = !debug.enabled
        keyDownHandlers[key]?.toList()?.forEach { it() }
    }

    fun keyUp(key: Key) {
        if (!input.release(key)) return
        keyUpHandlers[key]?.toList()?.forEach { it() }
    }

    fun releaseAll() = input.clear()

    fun mouseMoved(position: Vec2) {
        input.mouse = position
    }

    fun mouseReleased() {
        input.mouseDown = false
    }

    fun mousePressed(position: Vec2) {
        input.mouse = position
        input.mouseDown = true

        // Клик получает самый верхний объект с обработчиком.
        val clicked = objects
            .filter { it.clickHandler != null && isMouseOver(it) }
            .sortedBy { it.zIndex }
            .lastOrNull()
        clicked?.clickHandler?.invoke()

        val clickPoint = viewport.toWorld(position, camera)
        for (handler in clickHandlers.toList()) handler(clickPoint)
    }
}
