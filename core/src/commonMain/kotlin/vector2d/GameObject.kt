package vector2d

import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Тип физического тела. */
enum class Body { NONE, STATIC, DYNAMIC }

private var nextId = 1

/**
 * Базовый класс всего, что есть на сцене.
 * Мир: (0, 0) в центре окна, X вправо, Y вниз.
 * position (x, y) — это точка привязки anchor, по умолчанию центр.
 */
abstract class GameObject {

    // ---------- Вид ----------

    var x = 0f
    var y = 0f
    var width = 50f
    var height = 50f

    /**
     * Поворот в градусах. У обычных объектов только для вида.
     * У тела с `rotates = true` поворотом управляет физика, и он влияет на столкновения.
     */
    var rotation = 0f

    /** Масштаб отрисовки. На столкновения не влияет. */
    var scale = 1f

    var color = Color.WHITE
    var alpha = 1f
    var visible = true
    var zIndex = 0
    var anchor = Anchor.CENTER

    /** true — закреплён на экране и не зависит от камеры (счёт, меню). */
    var ui = false

    /** Цвет обводки. Обводка видна, когда outlineWidth больше нуля. */
    var outlineColor: Color = Color.WHITE

    /** Толщина обводки в игровых пикселях. 0 — обводки нет. Рисуется снаружи и размер объекта не меняет. */
    var outlineWidth = 0f

    /** Включает обводку. box.outline(Color.YELLOW, 3) */
    fun outline(color: Color = Color.WHITE, width: Number = 2) {
        outlineColor = color
        outlineWidth = width.toFloat()
    }

    /** Убирает обводку. */
    fun removeOutline() {
        outlineWidth = 0f
    }

    /** Плавно меняет обводку. Хорошо для подсветки при наведении: box.outlineTo(3, Color.YELLOW) */
    fun outlineTo(
        width: Number,
        color: Color = outlineColor,
        seconds: Number = 0.2,
        ease: Ease = Ease.SMOOTH,
        onDone: () -> Unit = {}
    ) {
        val fromWidth = outlineWidth
        val fromColor = outlineColor
        val toWidth = width.toFloat()
        tween("outline", seconds, ease, onDone) { t ->
            outlineWidth = lerp(fromWidth, toWidth, t)
            outlineColor = Color(
                lerp(fromColor.r, color.r, t),
                lerp(fromColor.g, color.g, t),
                lerp(fromColor.b, color.b, t),
                lerp(fromColor.a, color.a, t)
            )
        }
    }

    private var pinAnchor: Anchor? = null
    private var pinMargin = Vec2()

    /**
     * Приклеивает объект к краю или углу экрана. Работает при любом размере окна.
     * Отступ считается внутрь экрана и от безопасной зоны (чёлки).
     * text("Счёт") { pin(Anchor.TOP_LEFT, 20, 20) }
     */
    fun pin(to: Anchor, marginX: Number = 0, marginY: Number = 0) {
        ui = true
        anchor = to
        pinAnchor = to
        pinMargin = vec2(marginX, marginY)
    }

    /** Отклеивает объект: он остаётся там, где сейчас стоит. */
    fun unpin() {
        pinAnchor = null
    }

    internal fun placeOnScreen(screen: Screen, origin: Vec2) {
        val a = pinAnchor ?: return
        val inward = Vec2(1f - 2f * a.offsetX, 1f - 2f * a.offsetY)
        val x = lerp(screen.safeLeft, screen.width - screen.safeRight, a.offsetX)
        val y = lerp(screen.safeTop, screen.height - screen.safeBottom, a.offsetY)
        position = Vec2(x + pinMargin.x * inward.x, y + pinMargin.y * inward.y) - origin
    }

    /** Группа отрисовки, в которой лежит объект (null — объект сам по себе). */
    var group: Group? = null
        internal set

    /** Где объект на самом деле (с учётом групп). Без группы совпадает с position. */
    val worldPosition: Vec2 get() = group?.innerToWorld(position) ?: position

    val worldRotation: Float get() = rotation + (group?.worldRotation ?: 0f)

    val worldScale: Float get() = scale * (group?.worldScale ?: 1f)

    val worldAlpha: Float get() = alpha * (group?.worldAlpha ?: 1f)

    internal val isShown: Boolean get() = visible && (group?.isShown ?: true)

    internal val usesHud: Boolean get() = ui || (group?.usesHud ?: false)

    /**
     * Имя для обращения к объекту: game["hero"]. Необязательное, но уникальное в игре.
     * Если имя занято, оно не назначается и в консоль выводится предупреждение.
     * Для групп однотипных объектов (монетки, враги) удобнее tag.
     */
    var name: String? = null
        set(value) {
            val owner = game
            field = if (owner == null) value else owner.renameObject(this, field, value)
        }

    /** Метка для поиска: строка или свой enum. if (other.tag == Kind.COIN) */
    var tag: Any = ""

    /**
     * Слой: группа для столкновений и лучей. Строка или свой enum.
     * По умолчанию все объекты в одном слое и сталкиваются друг с другом.
     */
    var layer: Any = "default"

    private var onlyLayers: Set<Any>? = null
    private var ignoredLayers: Set<Any> = emptySet()

    /** Не сталкиваться с объектами этих слоёв. bullet.ignore("player") */
    fun ignore(vararg layers: Any) {
        ignoredLayers = layers.toSet()
    }

    /** Сталкиваться только с объектами этих слоёв. enemy.collideOnly("ground", "player") */
    fun collideOnly(vararg layers: Any) {
        onlyLayers = layers.toSet()
    }

    /** Снимает все ограничения: объект снова сталкивается со всеми. */
    fun collideWithAll() {
        onlyLayers = null
        ignoredLayers = emptySet()
    }

    internal fun accepts(other: GameObject): Boolean =
        other.layer !in ignoredLayers && (onlyLayers?.contains(other.layer) ?: true)

    /** Столкнутся ли объекты. Нужно, чтобы согласились оба: фильтр каждого пропускает слой другого. */
    fun canCollideWith(other: GameObject): Boolean =
        if (collisionGroup != 0 && collisionGroup == other.collisionGroup) collisionGroup > 0
        else accepts(other) && other.accepts(this)

    /**
     * Группа столкновений. Объекты с одним и тем же ненулевым номером:
     * отрицательный — никогда не сталкиваются друг с другом (части одного персонажа, звенья цепи),
     * положительный — всегда сталкиваются, даже если слои этого не разрешают.
     * 0 — группы нет, работают слои. Задавай до первого шага физики.
     * arm.collisionGroup = -1; body.collisionGroup = -1    // рука и тело не толкают друг друга
     */
    var collisionGroup = 0

    var position: Vec2
        get() = Vec2(x, y)
        set(value) {
            x = value.x
            y = value.y
        }

    var size: Vec2
        get() = Vec2(width, height)
        set(value) {
            width = value.x
            height = value.y
        }

    /** Центр объекта в мире. */
    val center: Vec2
        get() = Vec2(
            x + width * (0.5f - anchor.offsetX),
            y + height * (0.5f - anchor.offsetY)
        )

    // ---------- Хитбокс ----------
    // Хитбокс — область, по которой считаются столкновения и лучи. По умолчанию он совпадает
    // с размером объекта. Рисунок от него не зависит: можно сделать хитбокс меньше картинки.

    private var hitboxSet = false
    private var hitboxRound = false
    private var hitboxW = 0f
    private var hitboxH = 0f
    private var hitboxOffsetX = 0f
    private var hitboxOffsetY = 0f

    /**
     * Задаёт прямоугольный хитбокс. Смещение считается от центра объекта.
     * player.hitbox(30, 60)            // уже и выше картинки
     * player.hitbox(30, 20, 0, 20)     // только ноги: сдвиг на 20 вниз
     */
    fun hitbox(width: Number, height: Number, offsetX: Number = 0, offsetY: Number = 0) {
        hitPolygons = emptyList()
        hitCircles = emptyList()
        hitboxSet = true
        hitboxRound = false
        hitboxW = width.toFloat()
        hitboxH = height.toFloat()
        hitboxOffsetX = offsetX.toFloat()
        hitboxOffsetY = offsetY.toFloat()
    }

    /** Круглый хитбокс заданного диаметра. */
    fun hitboxCircle(diameter: Number, offsetX: Number = 0, offsetY: Number = 0) {
        hitbox(diameter, diameter, offsetX, offsetY)
        hitboxRound = true
    }

    // Многоугольники: точки в локальных координатах от центра объекта, поворачиваются вместе с ним.
    internal var hitPolygons: List<FloatArray> = emptyList()
    // Круглые части составного хитбокса: [x, y, радиус] от центра объекта.
    internal var hitCircles: List<FloatArray> = emptyList()
    internal val hasParts: Boolean get() = hitPolygons.isNotEmpty() || hitCircles.isNotEmpty()

    /**
     * Многоугольный хитбокс по точкам вокруг объекта. Координаты (x, y) идут парами от центра объекта:
     * (0, 0) — центр, x вправо, y вниз. Выпуклая форма (до 8 точек) остаётся одним куском,
     * вогнутая сама режется на выпуклые.
     * ship.hitboxPolygon(0, -30,  25, 25,  -25, 25)       // треугольник острым концом вверх
     * Для нескольких частей добавь ещё через addHitboxPolygon.
     */
    fun hitboxPolygon(vararg points: Number) {
        hitPolygons = emptyList()
        hitCircles = emptyList()
        addHitboxPolygon(*points)
    }

    /** То же списком точек: hitboxPolygon(listOf(Vec2(0, -30), Vec2(25, 25), Vec2(-25, 25))). */
    fun hitboxPolygon(points: List<Vec2>) {
        hitboxPolygon(*points.flatMap { listOf(it.x, it.y) }.toTypedArray())
    }

    /** Добавляет ещё один многоугольник к хитбоксу (составная форма: тело и рука, буква Г). */
    fun addHitboxPolygon(vararg points: Number) {
        require(points.size >= 6 && points.size % 2 == 0) {
            "[Vector2D] hitboxPolygon: нужно минимум три точки (пары x, y), получено чисел: ${points.size}"
        }
        setPolygons(hitPolygons + listOf(FloatArray(points.size) { points[it].toFloat() }))
    }

    /**
     * Добавляет прямоугольную часть к составному хитбоксу (ноги отдельно от туловища, коромысло).
     * Первый вызов add... заменяет хитбокс по умолчанию, дальше части накапливаются.
     * Все части принадлежат одному телу: летят и вращаются вместе.
     * player.addHitbox(30, 50)             // туловище
     * player.addHitbox(60, 10, 0, 30)      // платформа-щит под ногами
     */
    fun addHitbox(width: Number, height: Number, offsetX: Number = 0, offsetY: Number = 0) {
        val hw = width.toFloat() / 2f
        val hh = height.toFloat() / 2f
        val ox = offsetX.toFloat()
        val oy = offsetY.toFloat()
        addHitboxPolygon(ox - hw, oy - hh, ox + hw, oy - hh, ox + hw, oy + hh, ox - hw, oy + hh)
    }

    /** Добавляет круглую часть к составному хитбоксу (голова-шар, колесо). */
    fun addHitboxCircle(diameter: Number, offsetX: Number = 0, offsetY: Number = 0) {
        hitCircles = hitCircles + listOf(floatArrayOf(offsetX.toFloat(), offsetY.toFloat(), diameter.toFloat() / 2f))
        setPolygons(hitPolygons)
    }

    private fun setPolygons(list: List<FloatArray>) {
        hitPolygons = list
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        for (p in list) for (k in 0 until p.size / 2) {
            minX = min(minX, p[k * 2]); maxX = max(maxX, p[k * 2])
            minY = min(minY, p[k * 2 + 1]); maxY = max(maxY, p[k * 2 + 1])
        }
        for (c in hitCircles) {
            minX = min(minX, c[0] - c[2]); maxX = max(maxX, c[0] + c[2])
            minY = min(minY, c[1] - c[2]); maxY = max(maxY, c[1] + c[2])
        }
        // Описывающий прямоугольник нужен лучам, отладке и размеру: его центр становится центром хитбокса.
        hitboxSet = true
        hitboxRound = false
        hitboxW = maxX - minX
        hitboxH = maxY - minY
        hitboxOffsetX = (minX + maxX) / 2f
        hitboxOffsetY = (minY + maxY) / 2f
    }

    /**
     * Загружает многоугольники из JSON (текст, например из game.loadText("hitbox.json")).
     * Форматы: {"polygons": [[[x, y], ...], ...]}, {"points": [[x, y], ...]} или [[x, y], ...].
     */
    fun hitboxFromJson(json: String) {
        val shape = HitboxPolygons.fromJson(json)
        hitCircles = shape.circles
        setPolygons(shape.polygons)
    }

    /** Записывает форму хитбокса в JSON: {"polygons": [[[x, y], ...]]}. Пусто, если многоугольников нет. */
    fun hitboxToJson(): String = HitboxPolygons.toJson(hitPolygons, hitCircles)

    /** Возвращает хитбокс по умолчанию: по размеру и форме самого объекта. */
    fun resetHitbox() {
        hitboxSet = false
        hitPolygons = emptyList()
        hitCircles = emptyList()
    }

    /** Размеры и центр хитбокса сейчас. Для кода, который хочет знать, где реально «твёрдое». */
    val hitboxWidth: Float get() = hitW
    val hitboxHeight: Float get() = hitH
    val hitboxCenter: Vec2 get() = hitCenter

    internal val hitArea: Float
        get() = if (!hasParts) area else
            hitPolygons.sumOf { HitboxPolygons.area(it).toDouble() }.toFloat() +
                hitCircles.sumOf { (3.1415927 * it[2] * it[2]) }.toFloat()
    internal val hitW: Float get() = if (hitboxSet) hitboxW else width
    internal val hitH: Float get() = if (hitboxSet) hitboxH else height
    internal val hitRound: Boolean get() = if (hitboxSet) hitboxRound else isRound
    // Центр хитбокса и смещение без создания объектов: их читает физика на каждом шаге для каждого тела.
    internal val hitOffsetX: Float get() = if (hitboxSet) hitboxOffsetX else 0f
    internal val hitOffsetY: Float get() = if (hitboxSet) hitboxOffsetY else 0f
    internal val centerX: Float get() = x + width * (0.5f - anchor.offsetX)
    internal val centerY: Float get() = y + height * (0.5f - anchor.offsetY)

    // Смещение хитбокса поворачивается вместе с телом.
    internal val hitCx: Float
        get() {
            if (!hitboxSet) return centerX
            val r = hitRotation * (PI.toFloat() / 180f)
            return centerX + hitboxOffsetX * cos(r) - hitboxOffsetY * sin(r)
        }
    internal val hitCy: Float
        get() {
            if (!hitboxSet) return centerY
            val r = hitRotation * (PI.toFloat() / 180f)
            return centerY + hitboxOffsetX * sin(r) + hitboxOffsetY * cos(r)
        }
    internal val hitCenter: Vec2 get() = Vec2(hitCx, hitCy)

    val left: Float get() = center.x - width / 2f
    val right: Float get() = center.x + width / 2f
    val top: Float get() = center.y - height / 2f
    val bottom: Float get() = center.y + height / 2f

    fun distanceTo(other: GameObject): Float = center.distanceTo(other.center)

    // ---------- Физика ----------

    var vx = 0f
    var vy = 0f

    var velocity: Vec2
        get() = Vec2(vx, vy)
        set(value) {
            vx = value.x
            vy = value.y
        }

    var body: Body = Body.NONE
        private set

    var isTrigger = false
        private set

    /**
     * Масса в килограммах. 0 — вычислить из плотности и размера: масса = density * площадь.
     * Площадь считается в квадратных метрах: 50 x 50 пикселей = 1 м².
     */
    var mass = 0f

    /** Плотность (кг на м²). Если масса не задана, она равна плотности, умноженной на площадь. По умолчанию 1. */
    var density = 1f

    /** Упругость: 0 — не отскакивает, 1 — без потерь. */
    var bounce = 0f

    /** Трение: 0 — скользит, 1 — цепляется. */
    var friction = 0.4f

    /** Множитель гравитации (0 — не падает). */
    var gravityScale = 1f

    /**
     * Сопротивление воздуха при движении: 0 — нет, больше — быстрее тормозит.
     * Складывается с world.airDrag. Лёгкая плоская коробка с большим drag падает медленно, как листок.
     */
    var drag = 0f

    /** Сопротивление воздуха при вращении (у тел с rotates = true). */
    var angularDrag = 0f

    /** Ограничение скорости в пикселях в секунду. 0 — без ограничения. */
    var maxSpeed = 0f

    /** Стоит ли объект на опоре. Нужно для прыжка. */
    var onGround = false
        internal set

    open val collidable: Boolean get() = true
    open val isRound: Boolean get() = false
    open val area: Float get() = hitW * hitH

    internal val massValue: Float
        get() = if (mass > 0f) mass else max(density * hitArea / 2500f, 0.01f)

    /** Масса, с которой тело участвует в физике, в килограммах. */
    val massKg: Float get() = if (body == Body.DYNAMIC) massValue else 0f

    internal val invMass: Float
        get() = if (body == Body.DYNAMIC) 1f / massValue else 0f

    /** Неподвижное твёрдое тело: пол, стена, платформа. */
    fun solid() {
        if (canHaveCollider("solid")) body = Body.STATIC
    }

    /**
     * Подчиняется физике: падает, сталкивается, отскакивает.
     * С `rotates = true` ещё и вращается от ударов, кренится, катится: box.physics(rotates = true).
     */
    fun physics(rotates: Boolean = false) {
        if (!canHaveCollider("physics")) return
        body = Body.DYNAMIC
        this.rotates = rotates
    }

    // ---------- Односторонняя твёрдость ----------

    internal var directional = false
    internal var solidAngle = 0f
    internal var solidArc = 360f

    /**
     * Делает объект твёрдым только с одной стороны. С другой стороны через него можно пройти.
     * platform.solidFrom(Side.TOP)   // встать сверху можно, запрыгнуть снизу тоже
     * arc — ширина «твёрдого» сектора в градусах (по умолчанию 120).
     */
    fun solidFrom(side: Side, arc: Number = 120) = solidFromAngle(side.angle, arc)

    /**
     * Твёрдость с любого направления, заданного углом в градусах: 0 вправо, 90 вниз, -90 вверх.
     * arc — ширина твёрдого сектора вокруг этого направления. Угол считается от поворота объекта.
     * ramp.solidFromAngle(-45, arc = 90)   // твёрдая со стороны «вверх-вправо»
     */
    fun solidFromAngle(angle: Number, arc: Number = 120) {
        directional = true
        solidAngle = angle.toFloat()
        solidArc = arc.toFloat().coerceIn(1f, 360f)
    }

    /** Снова твёрдый со всех сторон. */
    fun solidFromAllSides() {
        directional = false
    }

    /** Вращается ли тело под действием физики. Включается через physics(rotates = true). */
    var rotates = false

    /** Скорость вращения в градусах в секунду. Работает у тел с rotates = true. */
    var angularVelocity = 0f

    /** Угол, по которому считаются столкновения: у вращающегося тела и у неподвижного (solid) это rotation, у остальных 0. */
    internal val hitRotation: Float
        get() = if ((rotates && body == Body.DYNAMIC) || body == Body.STATIC) rotation else 0f

    /** Зона: не отталкивает, только сообщает о касании. */
    fun trigger() {
        if (!canHaveCollider("trigger")) return
        isTrigger = true
        if (body == Body.NONE) body = Body.STATIC
    }

    private fun canHaveCollider(call: String): Boolean {
        if (!collidable) {
            val name = this::class.simpleName
            Assets.log(
                "[Vector2D] У $name нет коллайдера, $call() проигнорирован. " +
                    "Используй rectangle или circle."
            )
        }
        return collidable
    }

    // Те же свойства, но с обычными числами: player.setVelocity(300, 0)

    fun setPosition(x: Number, y: Number) {
        this.x = x.toFloat()
        this.y = y.toFloat()
    }

    fun setSize(width: Number, height: Number) {
        this.width = width.toFloat()
        this.height = height.toFloat()
    }

    fun setVelocity(vx: Number, vy: Number) {
        this.vx = vx.toFloat()
        this.vy = vy.toFloat()
    }

    /** Прыжок: скорость вверх. player.jump(700) */
    fun jump(speed: Number) {
        vy = -speed.toFloat()
    }

    // ---------- Силы ----------

    internal var forceX = 0f
    internal var forceY = 0f
    internal var impulseX = 0f
    internal var impulseY = 0f
    internal var torqueValue = 0f
    internal var spinImpulse = 0f
    internal var massCenterSet = false
    internal var massCenterX = 0f
    internal var massCenterY = 0f

    /**
     * Сила на один кадр (вызывай каждый кадр, пока она нужна). Единицы: кг * пиксель / с².
     * Ускорение = сила / масса: тяжёлое тело разгоняется медленнее.
     * onUpdate { rocket.applyForce(0, -3000) }   // тяга вверх
     */
    fun applyForce(fx: Number, fy: Number) {
        forceX += fx.toFloat()
        forceY += fy.toFloat()
    }

    /** Мгновенный удар (кг * пиксель / с). Скорость меняется на импульс / масса. */
    fun applyImpulse(ix: Number, iy: Number) {
        impulseX += ix.toFloat()
        impulseY += iy.toFloat()
    }

    /** Вращающая сила на один кадр (у тел с rotates = true). */
    fun applyTorque(torque: Number) {
        torqueValue += torque.toFloat()
    }

    /** Мгновенный вращающий удар (у тел с rotates = true). */
    fun applySpin(impulse: Number) {
        spinImpulse += impulse.toFloat()
    }

    /**
     * Сдвигает центр масс от центра хитбокса (в пикселях). Тело с центром масс внизу устойчиво,
     * с центром сверху опрокидывается. Работает у тел с rotates = true.
     * boat.centerOfMass(0, 20)    // низкий центр масс: лодка не переворачивается
     */
    fun centerOfMass(offsetX: Number, offsetY: Number) {
        massCenterSet = true
        massCenterX = offsetX.toFloat()
        massCenterY = offsetY.toFloat()
    }

    /** Возвращает центр масс в центр хитбокса. */
    fun resetCenterOfMass() {
        massCenterSet = false
    }

    /** Толчок: прибавить к скорости. ball.push(200, -300) */
    fun push(dvx: Number, dvy: Number) {
        vx += dvx.toFloat()
        vy += dvy.toFloat()
    }

    // ---------- События ----------

    internal var clickHandler: (() -> Unit)? = null
    private val collideHandlers = ArrayList<(GameObject) -> Unit>()
    private val updateHandlers = ArrayList<(Float) -> Unit>()

    fun onClick(action: () -> Unit) {
        clickHandler = action
    }

    /** Вызывается в момент начала касания с другим объектом. */
    fun onCollide(action: (other: GameObject) -> Unit) {
        collideHandlers.add(action)
    }

    /** Вызывается каждый кадр, пока объект жив. */
    fun onUpdate(action: (deltaTime: Float) -> Unit) {
        updateHandlers.add(action)
    }

    internal fun fireCollide(other: GameObject) {
        for (handler in collideHandlers.toList()) handler(other)
    }

    // ---------- Жизнь объекта ----------

    internal val id: Int = nextId++
    internal var game: Game? = null

    val isAlive: Boolean get() = game != null

    val isHovered: Boolean get() = game?.isMouseOver(this) ?: false

    /** Удалить объект со сцены. */
    fun destroy() {
        game?.remove(this)
    }

    internal open fun update(dt: Float) {
        animator.update(dt)
        for (handler in updateHandlers.toList()) handler(dt)
    }

    abstract fun draw(renderer: Renderer, viewport: Viewport, camera: Camera)

    /** Лежит ли точка мира внутри объекта. */
    open fun contains(point: Vec2): Boolean {
        val c = center
        return abs(point.x - c.x) <= width * scale / 2f &&
            abs(point.y - c.y) <= height * scale / 2f
    }

    // ---------- Анимации ----------

    private val animator = Animator()

    private fun tween(
        tag: String,
        seconds: Number,
        ease: Ease,
        onDone: () -> Unit,
        onProgress: (Float) -> Unit
    ) {
        animator.play(Animation(tag, seconds.toFloat(), ease, onDone, onProgress))
    }

    /** Останавливает анимации: все или только с указанным именем ("move", "fade", "rotate", "scale", "color"). */
    fun stopAnimations(tag: String? = null) = animator.stop(tag)

    /**
     * Плавно меняет число от from до to и отдаёт его в onValue. Для всего, чего нет среди готовых анимаций.
     * box.tween(box.width, 300, 0.5, Ease.BACK_OUT) { box.width = it }
     * Анимации с одинаковым tag заменяют друг друга, поэтому для одновременных задай разные имена.
     */
    fun tween(
        from: Number,
        to: Number,
        seconds: Number = 0.5,
        ease: Ease = Ease.SMOOTH,
        tag: String = "tween",
        onDone: () -> Unit = {},
        onValue: (Float) -> Unit
    ) {
        val start = from.toFloat()
        val end = to.toFloat()
        tween(tag, seconds, ease, onDone) { t -> onValue(lerp(start, end, t)) }
    }

    /** Плавно двигает по кривой Безье: начало в текущей точке, конец в последней, остальные точки тянут путь. */
    fun moveAlongCurve(
        points: List<Vec2>,
        seconds: Number = 1.0,
        ease: Ease = Ease.SMOOTH,
        onDone: () -> Unit = {}
    ) {
        val path = listOf(position) + points
        tween("move", seconds, ease, onDone) { t -> position = bezier(path, t) }
    }

    fun rotateBy(
        degrees: Number,
        seconds: Number = 0.5,
        ease: Ease = Ease.SMOOTH,
        onDone: () -> Unit = {}
    ) {
        rotateTo(rotation + degrees.toFloat(), seconds, ease, onDone)
    }

    /** Плавно меняет размер. */
    fun resizeTo(
        width: Number,
        height: Number,
        seconds: Number = 0.3,
        ease: Ease = Ease.SMOOTH,
        onDone: () -> Unit = {}
    ) {
        val fromWidth = this.width
        val fromHeight = this.height
        val toWidth = width.toFloat()
        val toHeight = height.toFloat()
        tween("resize", seconds, ease, onDone) { t ->
            this.width = lerp(fromWidth, toWidth, t)
            this.height = lerp(fromHeight, toHeight, t)
        }
    }

    fun moveTo(
        x: Number,
        y: Number,
        seconds: Number = 0.5,
        ease: Ease = Ease.SMOOTH,
        onDone: () -> Unit = {}
    ) {
        val fromX = this.x
        val fromY = this.y
        val toX = x.toFloat()
        val toY = y.toFloat()
        tween("move", seconds, ease, onDone) { t ->
            this.x = lerp(fromX, toX, t)
            this.y = lerp(fromY, toY, t)
        }
    }

    fun moveBy(
        dx: Number,
        dy: Number,
        seconds: Number = 0.5,
        ease: Ease = Ease.SMOOTH,
        onDone: () -> Unit = {}
    ) {
        moveTo(x + dx.toFloat(), y + dy.toFloat(), seconds, ease, onDone)
    }

    fun fadeTo(
        target: Number,
        seconds: Number = 0.5,
        ease: Ease = Ease.LINEAR,
        onDone: () -> Unit = {}
    ) {
        val from = alpha
        val to = target.toFloat()
        tween("fade", seconds, ease, onDone) { t -> alpha = lerp(from, to, t) }
    }

    fun fadeIn(seconds: Number = 0.5, onDone: () -> Unit = {}) {
        fadeTo(1f, seconds, Ease.LINEAR, onDone)
    }

    fun fadeOut(seconds: Number = 0.5, onDone: () -> Unit = {}) {
        fadeTo(0f, seconds, Ease.LINEAR, onDone)
    }

    fun rotateTo(
        degrees: Number,
        seconds: Number = 0.5,
        ease: Ease = Ease.SMOOTH,
        onDone: () -> Unit = {}
    ) {
        val from = rotation
        val to = degrees.toFloat()
        tween("rotate", seconds, ease, onDone) { t -> rotation = lerp(from, to, t) }
    }

    fun scaleTo(
        target: Number,
        seconds: Number = 0.3,
        ease: Ease = Ease.SMOOTH,
        onDone: () -> Unit = {}
    ) {
        val from = scale
        val to = target.toFloat()
        tween("scale", seconds, ease, onDone) { t -> scale = lerp(from, to, t) }
    }

    fun colorTo(
        target: Color,
        seconds: Number = 0.3,
        ease: Ease = Ease.LINEAR,
        onDone: () -> Unit = {}
    ) {
        val from = color
        tween("color", seconds, ease, onDone) { t ->
            color = Color(
                lerp(from.r, target.r, t),
                lerp(from.g, target.g, t),
                lerp(from.b, target.b, t),
                lerp(from.a, target.a, t)
            )
        }
    }

    /** Короткое "подпрыгивание" размера. Хорошо для реакции на клик. */
    fun pulse(amount: Number = 0.15, seconds: Number = 0.15) {
        val half = seconds.toFloat() / 2f
        scaleTo(1f + amount.toFloat(), half, Ease.OUT) {
            scaleTo(1f, half, Ease.IN)
        }
    }

    // ---------- Помощники для отрисовки ----------

    /** Рисует обводку вокруг объекта (прямоугольника или круга). Вызывается в конце draw. */
    protected fun drawOutline(renderer: Renderer, viewport: Viewport, camera: Camera) {
        if (outlineWidth <= 0f) return
        val line = outlineWidth * scale * camera.zoom
        val color = outlineColor.copy(a = outlineColor.a * alpha)
        val center = screenCenter(viewport, camera)

        if (outlineByShape && hasParts) {
            drawShapeOutline(renderer, center, line, color, scale * camera.zoom)
            return
        }

        if (isRound) {
            val radius = width * scale * camera.zoom / 2f + line / 2f
            renderer.drawCircle(center, radius, color, filled = false, thickness = line)
        } else {
            val size = screenSize(camera) + Vec2(line, line)
            renderer.drawBox(center, size, rotation, color, filled = false, thickness = line)
        }
    }

    /**
     * Если у объекта многоугольный или составной хитбокс (в том числе запечённый из картинки),
     * обводка идёт по его контуру, а не по прямоугольнику. false — всегда обводить прямоугольник.
     */
    var outlineByShape = true

    private fun drawShapeOutline(renderer: Renderer, center: Vec2, line: Float, color: Color, k: Float) {
        val rad = rotation * (PI.toFloat() / 180f)
        val cs = cos(rad)
        val sn = sin(rad)
        // Точка из локальных координат объекта на экран: масштаб, поворот, сдвиг к центру.
        fun toScreen(x: Float, y: Float) = Vec2(center.x + (x * cs - y * sn) * k, center.y + (x * sn + y * cs) * k)
        for (c in hitCircles) {
            renderer.drawCircle(toScreen(c[0], c[1]), c[2] * k + line / 2f, color, filled = false, thickness = line)
        }
        for (p in hitPolygons) {
            val n = p.size / 2
            // Знак площади говорит, в какую сторону «наружу»: сдвигаем вершины на полтолщины наружу.
            var sa = 0f
            for (i in 0 until n) {
                val j = (i + 1) % n
                sa += p[i * 2] * p[j * 2 + 1] - p[j * 2] * p[i * 2 + 1]
            }
            val dir = if (sa > 0f) 1f else -1f
            val outX = FloatArray(n)
            val outY = FloatArray(n)
            for (i in 0 until n) {
                val prev = (i + n - 1) % n
                val next = (i + 1) % n
                var nx = 0f
                var ny = 0f
                // Нормаль каждого из двух соседних рёбер (наружу) складываем и нормируем.
                for ((a, b) in listOf(prev to i, i to next)) {
                    val ex = p[b * 2] - p[a * 2]
                    val ey = p[b * 2 + 1] - p[a * 2 + 1]
                    val len = kotlin.math.sqrt(ex * ex + ey * ey)
                    if (len > 1e-6f) { nx += -ey / len * dir; ny += ex / len * dir }
                }
                val nl = kotlin.math.sqrt(nx * nx + ny * ny)
                // Сумма нормалей в углах не единичная: делим на её длину, чтобы сдвиг был ровно полтолщины.
                outX[i] = p[i * 2] + nx / (if (nl > 1e-6f) nl else 1f) * (line / 2f / k)
                outY[i] = p[i * 2 + 1] + ny / (if (nl > 1e-6f) nl else 1f) * (line / 2f / k)
            }
            for (i in 0 until n) {
                val j = (i + 1) % n
                renderer.drawLine(toScreen(outX[i], outY[i]), toScreen(outX[j], outY[j]), color, line, rounded = true)
            }
        }
    }

    protected val tint: Color get() = color.copy(a = color.a * alpha)

    protected fun screenCenter(viewport: Viewport, camera: Camera): Vec2 =
        viewport.toScreen(center, camera)

    protected fun screenSize(camera: Camera): Vec2 =
        Vec2(width * scale * camera.zoom, height * scale * camera.zoom)
}
