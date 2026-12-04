package vector2d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Что встретил луч: объект, точка встречи, нормаль поверхности и расстояние от начала луча. */
class RayHit(
    val obj: GameObject,
    val point: Vec2,
    val normal: Vec2,
    val distance: Float
)

/**
 * Луч: невидимая линия, которая узнаёт, какие объекты лежат у неё на пути.
 * Видит объекты с физикой (solid, physics) и, если включено, триггеры.
 *
 * Мгновенно:  ray.cast()          — результат сразу в ray.hits
 * В полёте:   ray.fire(speed)     — кончик луча летит, о каждой встрече сообщает onHit
 *
 * Слои работают так же, как у столкновений: ray.ignore("player"), ray.collideOnly("wall").
 */
class Ray : GameObject() {

    /** Как далеко летит луч (игровые пиксели). */
    var maxDistance = 1000f

    /** true — луч останавливается на первом объекте, false — проходит насквозь и собирает все. */
    var stopOnHit = true

    /** Замечать ли триггеры (зоны, монетки). По умолчанию нет. */
    var hitTriggers = false

    /** Направление в градусах: 0 — вправо, 90 — вниз. Совпадает с rotation. */
    var angle: Float
        get() = rotation
        set(value) {
            rotation = value
        }

    /** Единичный вектор направления. */
    val direction: Vec2
        get() {
            val radians = Math.toRadians(angle.toDouble())
            return Vec2(cos(radians).toFloat(), sin(radians).toFloat())
        }

    /** Всё, что встретил луч, от ближнего к дальнему. */
    var hits: List<RayHit> = emptyList()
        private set

    /** Первый встреченный объект. */
    val firstHit: RayHit? get() = hits.firstOrNull()

    /** Встретил ли луч хоть что-нибудь. */
    val hasHit: Boolean get() = hits.isNotEmpty()

    /** Сколько луч уже прошёл (при полёте растёт, после cast() — до конца пути). */
    var reach = 0f
        private set

    /** Идёт ли ещё полёт после fire(). */
    var isFlying = false
        private set

    /** Где сейчас кончик луча. */
    val end: Vec2 get() = position + direction * reach

    private val ignoredObjects = HashSet<GameObject>()
    private val reported = HashSet<GameObject>()
    private val hitHandlers = ArrayList<(RayHit) -> Unit>()
    private val finishHandlers = ArrayList<() -> Unit>()
    private var speed = 0f
    private var lineColor: Color? = null
    private var lineThickness = 1f

    init {
        width = 0f
        height = 0f
        onUpdate { dt -> advance(dt) }
    }

    override val collidable: Boolean get() = false

    /** Направить луч на точку. */
    fun aimAt(target: Vec2) {
        val d = target - position
        angle = Math.toDegrees(kotlin.math.atan2(d.y.toDouble(), d.x.toDouble())).toFloat()
    }

    /** Направить луч на центр объекта. */
    fun aimAt(target: GameObject) = aimAt(target.center)

    /** Не замечать эти объекты (например, того, кто стреляет). */
    fun ignoreObjects(vararg objects: GameObject) {
        ignoredObjects.addAll(objects)
    }

    /** Вызывается для каждого встреченного объекта. */
    fun onHit(action: (RayHit) -> Unit) {
        hitHandlers.add(action)
    }

    /** Вызывается, когда луч закончил путь: дошёл до конца или остановился на объекте. */
    fun onFinish(action: () -> Unit) {
        finishHandlers.add(action)
    }

    /** Рисовать луч линией (удобно для отладки и лазеров). */
    fun show(color: Color = Color.RED, thickness: Number = 2) {
        lineColor = color
        lineThickness = thickness.toFloat()
    }

    fun hide() {
        lineColor = null
    }

    /** Пускает луч мгновенно на всю длину. Возвращает всё, что он встретил. */
    fun cast(): List<RayHit> {
        isFlying = false
        reported.clear()
        hits = findHits()
        reach = hits.lastOrNull()?.takeIf { stopOnHit }?.distance ?: maxDistance
        for (hit in hits) hitHandlers.toList().forEach { it(hit) }
        return hits
    }

    /** Пускает луч в полёт: кончик движется со скоростью speed (пикселей в секунду). */
    fun fire(speed: Number) {
        this.speed = speed.toFloat()
        reach = 0f
        hits = emptyList()
        reported.clear()
        isFlying = true
    }

    private fun advance(dt: Float) {
        if (!isFlying) return
        val nextReach = min(reach + speed * dt, maxDistance)

        for (hit in findHits(all = true)) {
            if (hit.distance > nextReach) break
            if (!reported.add(hit.obj)) continue
            hits = hits + hit
            hitHandlers.toList().forEach { it(hit) }
            if (stopOnHit) {
                reach = hit.distance
                finish()
                return
            }
        }

        reach = nextReach
        if (reach >= maxDistance) finish()
    }

    private fun finish() {
        isFlying = false
        finishHandlers.toList().forEach { it() }
    }

    private fun findHits(all: Boolean = !stopOnHit): List<RayHit> {
        val scene = game?.sceneObjects() ?: return emptyList()
        val found = castRay(scene, position, direction, maxDistance) { obj ->
            obj !== this && obj !in ignoredObjects && accepts(obj) && (hitTriggers || !obj.isTrigger)
        }
        return if (all) found else found.take(1)
    }

    override fun draw(renderer: Renderer, viewport: Viewport, camera: Camera) {
        val color = lineColor ?: return
        val from = viewport.toScreen(position, camera)
        val to = viewport.toScreen(end, camera)
        renderer.drawLine(from, to, color, lineThickness * camera.zoom)
        firstHit?.let {
            renderer.drawCircle(viewport.toScreen(it.point, camera), 4f * camera.zoom, color)
        }
    }
}

// ---------- Геометрия: пересечение луча с объектами ----------

/** Все пересечения, ближние первыми. Видит объекты с физикой (body != NONE). */
internal fun castRay(
    objects: List<GameObject>,
    origin: Vec2,
    direction: Vec2,
    maxDistance: Float,
    accept: (GameObject) -> Boolean
): List<RayHit> {
    val hits = ArrayList<RayHit>()
    for (obj in objects) {
        if (!obj.isAlive || obj.body == Body.NONE || !obj.collidable || !accept(obj)) continue
        val hit = if (obj.hitRound) hitCircle(obj, origin, direction) else hitBox(obj, origin, direction)
        if (hit != null && hit.distance <= maxDistance) hits.add(hit)
    }
    hits.sortBy { it.distance }
    return hits
}

private fun hitBox(obj: GameObject, origin: Vec2, direction: Vec2): RayHit? {
    val angle = obj.hitRotation
    if (angle == 0f) return hitAlignedBox(obj, origin, direction)
    // Повёрнутая коробка: поворачиваем луч в систему коробки, считаем и поворачиваем ответ назад.
    val c = obj.hitCenter
    val r = angle * (PI.toFloat() / 180f)
    val cs = cos(r)
    val sn = sin(r)
    fun toLocal(v: Vec2) = Vec2(v.x * cs + v.y * sn, -v.x * sn + v.y * cs)
    fun toWorld(v: Vec2) = Vec2(v.x * cs - v.y * sn, v.x * sn + v.y * cs)
    val localOrigin = toLocal(origin - c)
    val hit = hitAlignedBox(obj, localOrigin, toLocal(direction), Vec2()) ?: return null
    return RayHit(obj, c + toWorld(hit.point), toWorld(hit.normal), hit.distance)
}

private fun hitAlignedBox(obj: GameObject, origin: Vec2, direction: Vec2, centerOverride: Vec2? = null): RayHit? {
    val c = centerOverride ?: obj.hitCenter
    val half = Vec2(obj.hitW / 2f, obj.hitH / 2f)
    var near = Float.NEGATIVE_INFINITY
    var far = Float.POSITIVE_INFINITY
    var normal = Vec2()

    for (axis in 0..1) {
        val o = if (axis == 0) origin.x else origin.y
        val d = if (axis == 0) direction.x else direction.y
        val center = if (axis == 0) c.x else c.y
        val size = if (axis == 0) half.x else half.y

        if (abs(d) < 1e-8f) {
            if (o < center - size || o > center + size) return null
            continue
        }
        val t1 = (center - size - o) / d
        val t2 = (center + size - o) / d
        val enter = min(t1, t2)
        if (enter > near) {
            near = enter
            val side = if (d > 0f) -1f else 1f
            normal = if (axis == 0) Vec2(side, 0f) else Vec2(0f, side)
        }
        far = min(far, max(t1, t2))
    }

    if (far < max(near, 0f)) return null
    if (near < 0f) return RayHit(obj, origin, -direction, 0f) // начало луча внутри объекта
    return RayHit(obj, origin + direction * near, normal, near)
}

private fun hitCircle(obj: GameObject, origin: Vec2, direction: Vec2): RayHit? {
    val toOrigin = origin - obj.hitCenter
    val radius = obj.hitW / 2f
    val b = toOrigin.dot(direction)
    val c = toOrigin.dot(toOrigin) - radius * radius

    if (c > 0f && b > 0f) return null          // круг позади луча
    val discriminant = b * b - c
    if (discriminant < 0f) return null          // луч проходит мимо

    val t = -b - sqrt(discriminant)
    if (t < 0f) return RayHit(obj, origin, -direction, 0f) // начало внутри круга
    val point = origin + direction * t
    return RayHit(obj, point, (point - obj.hitCenter).normalized(), t)
}
