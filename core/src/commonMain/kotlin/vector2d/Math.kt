package vector2d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Двумерный вектор. Неизменяемый: любое действие создаёт новый вектор. */
data class Vec2(val x: Float = 0f, val y: Float = 0f) {
    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2) = Vec2(x - other.x, y - other.y)
    operator fun times(k: Number) = Vec2(x * k.toFloat(), y * k.toFloat())
    operator fun div(k: Number) = Vec2(x / k.toFloat(), y / k.toFloat())
    operator fun unaryMinus() = Vec2(-x, -y)

    val length: Float get() = sqrt(x * x + y * y)

    fun normalized(): Vec2 {
        val l = length
        return if (l > 0f) this / l else Vec2()
    }

    fun dot(other: Vec2) = x * other.x + y * other.y
    fun distanceTo(other: Vec2) = (this - other).length

    companion object {
        val ZERO = Vec2(0f, 0f)
    }
}

/** vec2(10, 20) — удобнее, чем Vec2(10f, 20f). */
fun vec2(x: Number, y: Number) = Vec2(x.toFloat(), y.toFloat())

/** Цвет: компоненты от 0 до 1. */
data class Color(val r: Float, val g: Float, val b: Float, val a: Float = 1f) {

    fun withAlpha(alpha: Float) = copy(a = alpha)

    fun lighter(amount: Float = 0.15f) = Color(
        (r + amount).coerceAtMost(1f),
        (g + amount).coerceAtMost(1f),
        (b + amount).coerceAtMost(1f),
        a
    )

    fun darker(amount: Float = 0.15f) = Color(
        (r - amount).coerceAtLeast(0f),
        (g - amount).coerceAtLeast(0f),
        (b - amount).coerceAtLeast(0f),
        a
    )

    companion object {
        val WHITE = Color(1f, 1f, 1f)
        val BLACK = Color(0f, 0f, 0f)
        val GRAY = Color(0.5f, 0.5f, 0.5f)
        val RED = Color(1f, 0.25f, 0.25f)
        val GREEN = Color(0.3f, 0.9f, 0.4f)
        val BLUE = Color(0.25f, 0.5f, 1f)
        val YELLOW = Color(1f, 0.9f, 0.2f)
        val ORANGE = Color(1f, 0.6f, 0.15f)
        val CYAN = Color(0.2f, 0.9f, 1f)
        val TRANSPARENT = Color(0f, 0f, 0f, 0f)

        /** Color.rgb(255, 128, 0) */
        fun rgb(r: Int, g: Int, b: Int, a: Int = 255) =
            Color(r / 255f, g / 255f, b / 255f, a / 255f)

        /** Color.hex("ff8800") или Color.hex("#ff8800") или с прозрачностью "ff880080" */
        fun hex(code: String): Color {
            val s = code.removePrefix("#")
            require(s.length == 6 || s.length == 8) {
                "Цвет должен быть RRGGBB или RRGGBBAA, а не '$code'"
            }
            val v = s.toLong(16)
            fun part(shift: Int) = ((v shr shift) and 0xFF).toInt()

            return if (s.length == 6) {
                rgb(part(16), part(8), part(0))
            } else {
                rgb(part(24), part(16), part(8), part(0))
            }
        }
    }
}

/** Точка привязки: объекта (куда указывает position) и начала координат окна. */
enum class Anchor(val offsetX: Float, val offsetY: Float) {
    TOP_LEFT(0f, 0f), TOP_CENTER(0.5f, 0f), TOP_RIGHT(1f, 0f),
    CENTER_LEFT(0f, 0.5f), CENTER(0.5f, 0.5f), CENTER_RIGHT(1f, 0.5f),
    BOTTOM_LEFT(0f, 1f), BOTTOM_CENTER(0.5f, 1f), BOTTOM_RIGHT(1f, 1f)
}

/**
 * Кривая анимации: как меняется скорость от начала (0) к концу (1).
 * Готовые кривые: Ease.LINEAR, Ease.OUT, Ease.BACK_OUT, Ease.ELASTIC_OUT ...
 * Своя кривая формулой: Ease { t -> t * t * t }
 *
 * Названия: IN — разгон, OUT — торможение, IN_OUT — и то и другое.
 */
class Ease(val name: String = "custom", val curve: (Float) -> Float) {

    operator fun invoke(t: Float): Float = curve(t)

    override fun toString() = name

    companion object {
        private val registry = ArrayList<Ease>()

        private fun define(name: String, curve: (Float) -> Float): Ease =
            Ease(name, curve).also { registry.add(it) }

        // Из кривой «разгон» получаем «торможение» и «разгон и торможение».
        private fun outOf(inCurve: (Float) -> Float): (Float) -> Float =
            { t -> 1f - inCurve(1f - t) }

        private fun inOutOf(inCurve: (Float) -> Float): (Float) -> Float =
            { t -> if (t < 0.5f) inCurve(t * 2f) / 2f else 1f - inCurve((1f - t) * 2f) / 2f }

        private fun family(name: String, inCurve: (Float) -> Float) = Triple(
            define("${name}_IN", inCurve),
            define("${name}_OUT", outOf(inCurve)),
            define("${name}_IN_OUT", inOutOf(inCurve))
        )

        private fun power(n: Int): (Float) -> Float = { t -> t.pow(n) }

        private const val OVERSHOOT = 1.70158f
        private const val ELASTIC = (2.0 * PI / 3.0).toFloat()

        /** Все готовые кривые. */
        val all: List<Ease> get() = registry

        val LINEAR = define("LINEAR") { it }
        val SMOOTH = define("SMOOTH") { t -> t * t * (3f - 2f * t) }

        val QUAD_IN = family("QUAD", power(2)).first
        val QUAD_OUT = byName("QUAD_OUT")
        val QUAD_IN_OUT = byName("QUAD_IN_OUT")

        val CUBIC_IN = family("CUBIC", power(3)).first
        val CUBIC_OUT = byName("CUBIC_OUT")
        val CUBIC_IN_OUT = byName("CUBIC_IN_OUT")

        val QUART_IN = family("QUART", power(4)).first
        val QUART_OUT = byName("QUART_OUT")
        val QUART_IN_OUT = byName("QUART_IN_OUT")

        val SINE_IN = family("SINE") { t -> 1f - cos(t * PI.toFloat() / 2f) }.first
        val SINE_OUT = byName("SINE_OUT")
        val SINE_IN_OUT = byName("SINE_IN_OUT")

        val EXPO_IN = family("EXPO") { t -> if (t <= 0f) 0f else 2f.pow(10f * t - 10f) }.first
        val EXPO_OUT = byName("EXPO_OUT")
        val EXPO_IN_OUT = byName("EXPO_IN_OUT")

        val CIRC_IN = family("CIRC") { t -> 1f - sqrt(1f - t * t) }.first
        val CIRC_OUT = byName("CIRC_OUT")
        val CIRC_IN_OUT = byName("CIRC_IN_OUT")

        /** Отъезд назад перед стартом / проскок за финиш. */
        val BACK_IN = family("BACK") { t -> (OVERSHOOT + 1f) * t * t * t - OVERSHOOT * t * t }.first
        val BACK_OUT = byName("BACK_OUT")
        val BACK_IN_OUT = byName("BACK_IN_OUT")

        /** Резиновая пружина. */
        val ELASTIC_IN = family("ELASTIC") { t ->
            when {
                t <= 0f -> 0f
                t >= 1f -> 1f
                else -> -(2f.pow(10f * t - 10f)) * sin((t * 10f - 10.75f) * ELASTIC)
            }
        }.first
        val ELASTIC_OUT = byName("ELASTIC_OUT")
        val ELASTIC_IN_OUT = byName("ELASTIC_IN_OUT")

        /** Отскоки, как у мячика. */
        val BOUNCE_OUT = define("BOUNCE_OUT") { t -> bounceOut(t) }
        val BOUNCE_IN = define("BOUNCE_IN") { t -> 1f - bounceOut(1f - t) }
        val BOUNCE_IN_OUT = define("BOUNCE_IN_OUT", inOutOf { t -> 1f - bounceOut(1f - t) })

        // Короткие имена, которые используются чаще всего.
        val IN = QUAD_IN
        val OUT = QUAD_OUT
        val IN_OUT = QUAD_IN_OUT
        val BOUNCE = BOUNCE_OUT

        private fun byName(name: String) = registry.first { it.name == name }

        /**
         * Кривая Безье, как в CSS: Ease.bezier(0.25, 0.1, 0.25, 1.0).
         * Точки (x1, y1) и (x2, y2) тянут кривую; x должен быть от 0 до 1.
         */
        fun bezier(x1: Number, y1: Number, x2: Number, y2: Number): Ease {
            val ax = x1.toFloat()
            val ay = y1.toFloat()
            val bx = x2.toFloat()
            val by = y2.toFloat()

            fun coordinate(t: Float, p1: Float, p2: Float): Float {
                val u = 1f - t
                return 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t
            }

            return Ease("bezier") { x ->
                if (x <= 0f) return@Ease 0f
                if (x >= 1f) return@Ease 1f
                // Ищем t, при котором кривая проходит через нужный x (делением пополам).
                var low = 0f
                var high = 1f
                repeat(24) {
                    val mid = (low + high) / 2f
                    if (coordinate(mid, ax, bx) < x) low = mid else high = mid
                }
                coordinate((low + high) / 2f, ay, by)
            }
        }

        /** Ступеньки: значение меняется скачками. Ease.steps(4) — четыре ступени. */
        fun steps(count: Int): Ease = Ease("steps") { t ->
            if (t >= 1f) 1f else floor(t * count) / count
        }
    }
}

private fun bounceOut(t: Float): Float {
    val n = 7.5625f
    val d = 2.75f
    return when {
        t < 1f / d -> n * t * t
        t < 2f / d -> { val u = t - 1.5f / d; n * u * u + 0.75f }
        t < 2.5f / d -> { val u = t - 2.25f / d; n * u * u + 0.9375f }
        else -> { val u = t - 2.625f / d; n * u * u + 0.984375f }
    }
}

fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Точка между двумя точками: lerp(start, end, 0.5f) — середина. */
fun lerp(a: Vec2, b: Vec2, t: Float) = Vec2(lerp(a.x, b.x, t), lerp(a.y, b.y, t))

/**
 * Точка на кривой Безье. points — опорные точки: первая и последняя лежат на кривой,
 * остальные её тянут. t от 0 (начало) до 1 (конец). Работает с любым числом точек.
 */
fun bezier(points: List<Vec2>, t: Float): Vec2 {
    require(points.isNotEmpty()) { "Для кривой нужна хотя бы одна точка" }
    val work = points.toTypedArray()
    for (level in work.size - 1 downTo 1) {
        for (i in 0 until level) work[i] = lerp(work[i], work[i + 1], t)
    }
    return work[0]
}

/** Случайное число от from до to: random(10, 50) */
fun random(from: Number, to: Number): Float =
    from.toFloat() + kotlin.random.Random.nextFloat() * (to.toFloat() - from.toFloat())

/** Сработал ли шанс в процентах: if (chance(25)) ... */
fun chance(percent: Number): Boolean =
    kotlin.random.Random.nextFloat() * 100f < percent.toFloat()
