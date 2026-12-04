package vector2d

import kotlin.math.cos
import kotlin.math.sin

/**
 * Группа отрисовки: контейнер, который двигает, поворачивает, масштабирует и прячет сразу несколько объектов.
 * Положение детей задаётся внутри группы (0, 0 — это точка группы).
 *
 *     val tank = group(100, 200) {
 *         add(rectangle(0, 0, 80, 40) { color = Color.GREEN })
 *         add(circle(0, -20, 15))
 *     }
 *     tank.moveTo(400, 200)        // двигается всё сразу
 *
 * Группа касается только рисования (положение, поворот, масштаб, прозрачность, видимость, порядок слоёв)
 * и кликов. Физика и столкновения детей от группы не зависят.
 */
class Group : GameObject() {

    private val members = ArrayList<GameObject>()
    private val drawOrder = ArrayList<GameObject>()

    /** Дети группы. */
    val children: List<GameObject> get() = members

    init {
        width = 0f
        height = 0f
    }

    override val collidable: Boolean get() = false

    /** Добавляет объект в группу. Его x и y теперь отсчитываются от точки группы. */
    fun <T : GameObject> add(child: T): T {
        require(child !== this) { "Группу нельзя добавить в саму себя" }
        require(!isInside(child)) { "Группа не может лежать внутри своего потомка" }
        child.group?.remove(child)
        child.group = this
        members.add(child)
        return child
    }

    /** То же, что add: +rectangle(...) */
    operator fun GameObject.unaryPlus() {
        add(this)
    }

    /** Достаёт объект из группы: он остаётся на том же месте на экране. */
    fun remove(child: GameObject) {
        if (!members.remove(child)) return
        child.position = child.worldPosition
        child.rotation = child.worldRotation
        child.scale = child.worldScale
        child.alpha = child.worldAlpha
        child.group = null
    }

    internal fun forget(child: GameObject) {
        members.remove(child)
        child.group = null
    }

    private fun isInside(candidate: GameObject): Boolean {
        var current: GameObject? = this
        while (current != null) {
            if (current === candidate) return true
            current = current.group
        }
        return false
    }

    /** Точка в координатах внутри группы -> точка мира. */
    fun innerToWorld(inner: Vec2): Vec2 {
        val k = scale
        val radians = Math.toRadians(rotation.toDouble())
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()
        val outer = Vec2(x + (inner.x * c - inner.y * s) * k, y + (inner.x * s + inner.y * c) * k)
        return group?.innerToWorld(outer) ?: outer
    }

    /** Точка мира -> точка в координатах внутри группы. */
    fun worldToInner(world: Vec2): Vec2 {
        val outer = group?.worldToInner(world) ?: world
        val radians = Math.toRadians(-rotation.toDouble())
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()
        val dx = outer.x - x
        val dy = outer.y - y
        return Vec2((dx * c - dy * s) / scale, (dx * s + dy * c) / scale)
    }

    override fun draw(renderer: Renderer, viewport: Viewport, camera: Camera) {
        drawOrder.clear()
        drawOrder.addAll(members)
        sortByZIndex(drawOrder)

        val radians = Math.toRadians(rotation.toDouble())
        val c = cos(radians).toFloat()
        val s = sin(radians).toFloat()

        for (child in drawOrder) {
            if (!child.visible) continue
            val x = child.x
            val y = child.y
            val rotation = child.rotation
            val scale = child.scale
            val alpha = child.alpha

            // Ребёнок на время рисования получает «настоящие» значения, потом всё возвращается.
            child.x = this.x + (x * c - y * s) * this.scale
            child.y = this.y + (x * s + y * c) * this.scale
            child.rotation = this.rotation + rotation
            child.scale = this.scale * scale
            child.alpha = this.alpha * alpha
            child.draw(renderer, viewport, camera)

            child.x = x
            child.y = y
            child.rotation = rotation
            child.scale = scale
            child.alpha = alpha
        }
    }
}

internal fun sortByZIndex(list: ArrayList<GameObject>) {
    for (i in 1 until list.size) {
        val item = list[i]
        var j = i - 1
        while (j >= 0 && list[j].zIndex > item.zIndex) {
            list[j + 1] = list[j]
            j--
        }
        list[j + 1] = item
    }
}
