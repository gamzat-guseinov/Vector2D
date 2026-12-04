package vector2d

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min

class Rectangle : GameObject() {

    override fun draw(renderer: Renderer, viewport: Viewport, camera: Camera) {
        renderer.drawBox(
            screenCenter(viewport, camera),
            screenSize(camera),
            rotation,
            tint
        )
        drawOutline(renderer, viewport, camera)
    }
}

class Circle : GameObject() {

    var radius: Float
        get() = width / 2f
        set(value) {
            width = value * 2f
            height = value * 2f
        }

    override val isRound: Boolean get() = true
    override val area: Float get() = (PI.toFloat() / 4f) * width * width

    override fun contains(point: Vec2): Boolean =
        point.distanceTo(center) <= radius * scale

    override fun draw(renderer: Renderer, viewport: Viewport, camera: Camera) {
        val r = radius * scale * camera.zoom
        val center = screenCenter(viewport, camera)
        renderer.drawCircle(center, r, tint)
        if (rotates) {
            // Чёрточка от центра к краю, чтобы было видно, как круг крутится.
            val a = rotation * 0.017453292f
            val tip = Vec2(center.x + kotlin.math.cos(a) * r, center.y + kotlin.math.sin(a) * r)
            renderer.drawLine(center, tip, Color(0f, 0f, 0f, 0.45f * alpha), maxOf(1f, r * 0.08f))
        }
        drawOutline(renderer, viewport, camera)
    }
}

/** Запоминает размер текста: измерять его каждый кадр дорого, а меняется он редко. */
internal class TextSizeCache {
    private var text = ""
    private var fontSize = -1f
    private var size = Vec2()

    fun measure(renderer: Renderer, text: String, fontSize: Float): Vec2 {
        if (fontSize != this.fontSize || text != this.text) {
            size = renderer.measureText(text, fontSize)
            this.text = text
            this.fontSize = fontSize
        }
        return size
    }
}

/** Текст. Строки разделяются через \n. Коллайдера нет. */
class Text(var text: String = "", var fontSize: Float = 24f) : GameObject() {

    init {
        width = 0f
        height = 0f
    }

    private val measured = TextSizeCache()

    override val collidable: Boolean get() = false

    override fun draw(renderer: Renderer, viewport: Viewport, camera: Camera) {
        val k = scale * camera.zoom
        val px = measured.measure(renderer, text, fontSize * k)

        // Размер в мире нужен, чтобы по тексту можно было кликать.
        width = px.x / k
        height = px.y / k

        val point = viewport.toScreen(position, camera)
        val topLeft = Vec2(
            point.x - px.x * anchor.offsetX,
            point.y - px.y * anchor.offsetY
        )
        renderer.drawText(text, topLeft, tint, fontSize * k, anchor.offsetX)
        drawOutline(renderer, viewport, camera)
    }
}

/** Кнопка с подписью. Светлеет при наведении мыши. */
class Button(var label: String = "") : GameObject() {

    var textColor = Color.WHITE
    var fontSize = 20f

    /** Цвет при наведении. null — автоматически светлее основного. */
    var hoverColor: Color? = null

    private val measured = TextSizeCache()

    init {
        width = 200f
        height = 56f
        color = Color.hex("3a5bd9")
    }

    override fun draw(renderer: Renderer, viewport: Viewport, camera: Camera) {
        val base = if (isHovered) (hoverColor ?: color.lighter()) else color
        val center = screenCenter(viewport, camera)
        val boxColor = base.copy(a = base.a * alpha)
        renderer.drawBox(center, screenSize(camera), rotation, boxColor)
        drawOutline(renderer, viewport, camera)

        val k = scale * camera.zoom
        val px = measured.measure(renderer, label, fontSize * k)
        val topLeft = Vec2(center.x - px.x / 2f, center.y - px.y / 2f)
        val labelColor = textColor.copy(a = textColor.a * alpha)
        renderer.drawText(label, topLeft, labelColor, fontSize * k, 0.5f)
    }
}

/**
 * Прямая линия с толщиной. Начало линии — position, конец — end.
 * Линию можно двигать, плавно менять и привязать концы к объектам.
 * Коллайдера нет: чтобы узнать, что линия задевает, используй луч.
 */
class Line : GameObject() {

    var thickness = 2f

    /** Длина штриха и пробела для пунктира. Если любое из чисел 0 — линия сплошная. */
    var dash = 0f
    var gap = 0f

    /** true — концы круглые, false — плоские. */
    var rounded = false

    private var offset = Vec2(100f, 0f)
    private var startTarget: GameObject? = null
    private var endTarget: GameObject? = null

    init {
        width = 0f
        height = 0f
    }

    override val collidable: Boolean get() = false

    /** Где линия начинается (следует за объектом, если он привязан). */
    var start: Vec2
        get() = startTarget?.center ?: position
        set(value) {
            val keepEnd = end
            startTarget = null
            position = value
            offset = keepEnd - value
        }

    /** Где линия заканчивается (следует за объектом, если он привязан). */
    var end: Vec2
        get() = endTarget?.center ?: (start + offset)
        set(value) {
            endTarget = null
            offset = value - start
        }

    val length: Float get() = start.distanceTo(end)

    /** Привязывает начало к центру объекта: линия тянется за ним. */
    fun attachStart(obj: GameObject) {
        startTarget = obj
    }

    /** Привязывает конец к центру объекта. */
    fun attachEnd(obj: GameObject) {
        endTarget = obj
    }

    /** Отвязывает оба конца: они остаются там, где стоят сейчас. */
    fun detach() {
        val a = start
        val b = end
        startTarget = null
        endTarget = null
        position = a
        offset = b - a
    }

    /** Задевает ли точка линию (с запасом, чтобы по тонкой линии можно было кликнуть). */
    override fun contains(point: Vec2): Boolean =
        distanceToSegment(point, start, end) <= max(thickness, 6f) / 2f

    override fun draw(renderer: Renderer, viewport: Viewport, camera: Camera) {
        val from = viewport.toScreen(start, camera)
        val to = viewport.toScreen(end, camera)
        val k = scale * camera.zoom
        val width = thickness * k

        if (dash <= 0f || gap <= 0f) {
            renderer.drawLine(from, to, tint, width, rounded)
        } else {
            drawDashed(renderer, from, to, width, dash * k, gap * k)
        }
    }

    private fun drawDashed(
        renderer: Renderer,
        from: Vec2,
        to: Vec2,
        width: Float,
        dash: Float,
        gap: Float
    ) {
        val total = from.distanceTo(to)
        val direction = (to - from).normalized()
        var position = 0f

        while (position < total) {
            val dashEnd = min(position + dash, total)
            renderer.drawLine(from + direction * position, from + direction * dashEnd, tint, width, rounded)
            position += dash + gap
        }
    }
}

/** Расстояние от точки до отрезка a–b. */
internal fun distanceToSegment(point: Vec2, a: Vec2, b: Vec2): Float {
    val ab = b - a
    val lengthSquared = ab.dot(ab)
    if (lengthSquared == 0f) return point.distanceTo(a)
    val t = ((point - a).dot(ab) / lengthSquared).coerceIn(0f, 1f)
    return point.distanceTo(a + ab * t)
}
