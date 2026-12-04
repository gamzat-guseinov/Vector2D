package vector2d

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Запекание хитбокса: находит контур непрозрачной части картинки и упрощает его до многоугольника.
 * Работает над массивом прозрачности (по байту на пиксель, 0 = прозрачный, 255 = непрозрачный).
 */
object HitboxBaker {

    // Уже запечённые контуры по ключу «файл|допуск|порог»: координаты в пикселях картинки от её центра.
    private val cache = HashMap<String, FloatArray>()

    internal fun cached(key: String): FloatArray? = cache[key]
    internal fun remember(key: String, points: FloatArray) { cache[key] = points }

    /**
     * Возвращает точки [x0, y0, x1, y1, ...] в пикселях картинки, считая от её центра,
     * или null, если непрозрачных пикселей нет.
     * tolerance — на сколько пикселей контур может отходить от настоящего (меньше — точнее и больше точек).
     */
    fun bake(alpha: ByteArray, w: Int, h: Int, tolerance: Float, threshold: Int): FloatArray? {
        val solid = BooleanArray(w * h) { (alpha[it].toInt() and 0xFF) >= threshold }
        val start = largestComponentStart(solid, w, h) ?: return null
        val contour = trace(solid, w, h, start % w, start / w)
        val simple = simplifyClosed(contour, maxOf(tolerance, 0.5f))
        if (simple.size < 6) return null
        val out = FloatArray(simple.size)
        for (i in 0 until simple.size / 2) {
            out[i * 2] = simple[i * 2] - w / 2f
            out[i * 2 + 1] = simple[i * 2 + 1] - h / 2f
        }
        return out
    }

    /** Верхний левый пиксель самой большой связной области (мелкие пятнышки игнорируются). */
    private fun largestComponentStart(solid: BooleanArray, w: Int, h: Int): Int? {
        val seen = BooleanArray(w * h)
        var best = -1
        var bestSize = 0
        val stack = IntArray(w * h)
        for (first in solid.indices) {
            if (!solid[first] || seen[first]) continue
            var size = 0
            var sp = 0
            stack[sp++] = first
            seen[first] = true
            while (sp > 0) {
                val p = stack[--sp]
                size++
                val px = p % w
                val py = p / w
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = px + dx
                    val ny = py + dy
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val n = ny * w + nx
                    if (solid[n] && !seen[n]) {
                        seen[n] = true
                        stack[sp++] = n
                    }
                }
            }
            if (size > bestSize) {
                bestSize = size
                best = first // первый пиксель в порядке строк — самый верхний левый
            }
        }
        return if (best < 0) null else best
    }

    /** Обход внешней границы по рёбрам пикселей: внутренность всегда справа от движения. */
    private fun trace(solid: BooleanArray, w: Int, h: Int, x0: Int, y0: Int): FloatArray {
        fun isSolid(x: Int, y: Int) = x in 0 until w && y in 0 until h && solid[y * w + x]
        val dxs = intArrayOf(1, 0, -1, 0)
        val dys = intArrayOf(0, 1, 0, -1)
        val points = ArrayList<Float>()
        var vx = x0
        var vy = y0
        var dir = 0
        var guard = 4 * w * h + 16
        while (guard-- > 0) {
            val dx = dxs[dir]
            val dy = dys[dir]
            val lx = dy
            val ly = -dx
            val rx = -dy
            val ry = dx
            val frontLeft = isSolid(if (dx + lx > 0) vx else vx - 1, if (dy + ly > 0) vy else vy - 1)
            val frontRight = isSolid(if (dx + rx > 0) vx else vx - 1, if (dy + ry > 0) vy else vy - 1)
            val newDir = when {
                frontLeft -> (dir + 3) % 4
                frontRight -> dir
                else -> (dir + 1) % 4
            }
            if (newDir != dir) {
                points.add(vx.toFloat()); points.add(vy.toFloat())
                dir = newDir
            }
            vx += dxs[dir]
            vy += dys[dir]
            if (vx == x0 && vy == y0) {
                if (dir != 0) { points.add(vx.toFloat()); points.add(vy.toFloat()) }
                break
            }
        }
        return points.toFloatArray()
    }

    /** Упрощение замкнутого контура методом Дугласа-Пекера: делим по двум дальним точкам. */
    private fun simplifyClosed(p: FloatArray, eps: Float): FloatArray {
        val n = p.size / 2
        if (n <= 3) return p
        var far = 0
        var farD = -1f
        for (i in 1 until n) {
            val d = sq(p[i * 2] - p[0]) + sq(p[i * 2 + 1] - p[1])
            if (d > farD) { farD = d; far = i }
        }
        val keep = BooleanArray(n)
        keep[0] = true
        keep[far] = true
        dp(p, 0, far, eps, keep)
        dp(p, far, n, eps, keep) // последний участок замыкается на точку 0
        val out = ArrayList<Float>()
        for (i in 0 until n) if (keep[i]) { out.add(p[i * 2]); out.add(p[i * 2 + 1]) }
        return out.toFloatArray()
    }

    private fun sq(v: Float) = v * v

    private fun dp(p: FloatArray, from: Int, to: Int, eps: Float, keep: BooleanArray) {
        val n = p.size / 2
        val endIndex = to % n
        val ax = p[from * 2]; val ay = p[from * 2 + 1]
        val bx = p[endIndex * 2]; val by = p[endIndex * 2 + 1]
        val len = sqrt(sq(bx - ax) + sq(by - ay))
        var worst = -1
        var worstD = eps
        for (i in from + 1 until to) {
            val px = p[i * 2]; val py = p[i * 2 + 1]
            val d = if (len < 1e-6f) sqrt(sq(px - ax) + sq(py - ay))
            else abs((bx - ax) * (ay - py) - (ax - px) * (by - ay)) / len
            if (d > worstD) { worstD = d; worst = i }
        }
        if (worst >= 0) {
            keep[worst] = true
            dp(p, from, worst, eps, keep)
            dp(p, worst, to, eps, keep)
        }
    }
}
