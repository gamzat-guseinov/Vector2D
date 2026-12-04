package vector2d

import kotlin.math.abs

/**
 * Помощники для многоугольных хитбоксов. Точки хранятся плоским массивом [x0, y0, x1, y1, ...].
 * Здесь же JSON: читается и пишется маленьким разборщиком без библиотек.
 */
internal object HitboxPolygons {

    fun area(p: FloatArray): Float {
        var s = 0f
        val n = p.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            s += p[i * 2] * p[j * 2 + 1] - p[j * 2] * p[i * 2 + 1]
        }
        return abs(s) / 2f
    }

    private fun cross(p: FloatArray, a: Int, b: Int, c: Int): Float =
        (p[b * 2] - p[a * 2]) * (p[c * 2 + 1] - p[a * 2 + 1]) - (p[b * 2 + 1] - p[a * 2 + 1]) * (p[c * 2] - p[a * 2])

    private fun signedArea(p: FloatArray): Float {
        var s = 0f
        val n = p.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            s += p[i * 2] * p[j * 2 + 1] - p[j * 2] * p[i * 2 + 1]
        }
        return s
    }

    fun isConvex(p: FloatArray): Boolean {
        val n = p.size / 2
        var sign = 0
        for (i in 0 until n) {
            val c = cross(p, i, (i + 1) % n, (i + 2) % n)
            if (c > 1e-6f) { if (sign < 0) return false; sign = 1 }
            else if (c < -1e-6f) { if (sign > 0) return false; sign = -1 }
        }
        return true
    }

    /** Режет многоугольник на выпуклые куски: один кусок, если он уже выпуклый и не длиннее maxVertices. */
    fun convexParts(p: FloatArray, maxVertices: Int): List<FloatArray> {
        val n = p.size / 2
        if (n < 3) return emptyList()
        if (isConvex(p) && n <= maxVertices) return listOf(p)
        // Ear clipping: ищем «уши» (выпуклые вершины без чужих точек внутри) и отрезаем треугольники.
        val ccw = signedArea(p) > 0f
        val idx = ArrayList<Int>()
        for (i in 0 until n) idx.add(i)
        val result = ArrayList<FloatArray>()
        var guard = n * n + 10
        while (idx.size > 3 && guard-- > 0) {
            var cut = false
            for (k in idx.indices) {
                val a = idx[(k + idx.size - 1) % idx.size]
                val b = idx[k]
                val c = idx[(k + 1) % idx.size]
                val cr = cross(p, a, b, c)
                if ((if (ccw) cr else -cr) <= 1e-6f) continue
                var inside = false
                for (o in idx) {
                    if (o == a || o == b || o == c) continue
                    if (pointInTriangle(p, o, a, b, c)) { inside = true; break }
                }
                if (inside) continue
                result.add(floatArrayOf(p[a * 2], p[a * 2 + 1], p[b * 2], p[b * 2 + 1], p[c * 2], p[c * 2 + 1]))
                idx.removeAt(k)
                cut = true
                break
            }
            if (!cut) break // самопересечение: оставшееся не режем
        }
        if (idx.size == 3) {
            val a = idx[0]; val b = idx[1]; val c = idx[2]
            result.add(floatArrayOf(p[a * 2], p[a * 2 + 1], p[b * 2], p[b * 2 + 1], p[c * 2], p[c * 2 + 1]))
        }
        return result.filter { area(it) > 1e-4f }
    }

    private fun pointInTriangle(p: FloatArray, o: Int, a: Int, b: Int, c: Int): Boolean {
        val d1 = cross(p, a, b, o)
        val d2 = cross(p, b, c, o)
        val d3 = cross(p, c, a, o)
        val neg = d1 < 0f || d2 < 0f || d3 < 0f
        val pos = d1 > 0f || d2 > 0f || d3 > 0f
        return !(neg && pos)
    }

    // ---------- JSON ----------

    class Shape(val polygons: List<FloatArray>, val circles: List<FloatArray>)

    fun toJson(polygons: List<FloatArray>, circles: List<FloatArray> = emptyList()): String {
        val sb = StringBuilder("{\"polygons\": [")
        polygons.forEachIndexed { i, p ->
            if (i > 0) sb.append(", ")
            sb.append('[')
            for (k in 0 until p.size / 2) {
                if (k > 0) sb.append(", ")
                sb.append('[').append(num(p[k * 2])).append(", ").append(num(p[k * 2 + 1])).append(']')
            }
            sb.append(']')
        }
        sb.append(']')
        if (circles.isNotEmpty()) {
            sb.append(", \"circles\": [")
            circles.forEachIndexed { i, c ->
                if (i > 0) sb.append(", ")
                sb.append('[').append(num(c[0])).append(", ").append(num(c[1])).append(", ").append(num(c[2])).append(']')
            }
            sb.append(']')
        }
        return sb.append("}").toString()
    }

    private fun num(v: Float): String = if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString()

    /**
     * Понимает три формы: {"polygons": [[[x, y], ...], ...]}, {"points": [[x, y], ...]}
     * и просто [[x, y], ...] (также плоский [x, y, x, y, ...]).
     */
    fun fromJson(text: String): Shape {
        val root = JsonReader(text).read()
        val circles = ((root as? Map<*, *>)?.get("circles") as? List<*>)?.map { c ->
            val l = c as? List<*>
            if (l == null || l.size != 3 || l.any { it !is Double }) error("[Vector2D] hitboxFromJson: круг должен быть [x, y, радиус]")
            FloatArray(3) { (l[it] as Double).toFloat() }
        } ?: emptyList()
        val body = if (root is Map<*, *>) root["polygons"] ?: root["points"] else root
        if (body == null && circles.isNotEmpty()) return Shape(emptyList(), circles)
        val list = body as? List<*> ?: error("[Vector2D] hitboxFromJson: нужен список точек или {\"polygons\": [...]}")
        if (list.isEmpty() && circles.isNotEmpty()) return Shape(emptyList(), circles)
        if (list.isEmpty()) error("[Vector2D] hitboxFromJson: список пуст")
        val polygons = if (list.first() is List<*> && (list.first() as List<*>).firstOrNull() is List<*>) {
            list.map { toPoints(it) }
        } else listOf(toPoints(list))
        for (p in polygons) if (p.size < 6) error("[Vector2D] hitboxFromJson: в многоугольнике меньше трёх точек")
        return Shape(polygons, circles)
    }

    private fun toPoints(item: Any?): FloatArray {
        val l = item as? List<*> ?: error("[Vector2D] hitboxFromJson: ожидался список точек")
        val out = ArrayList<Float>()
        for (e in l) {
            when (e) {
                is Double -> out.add(e.toFloat())
                is List<*> -> {
                    if (e.size != 2 || e[0] !is Double || e[1] !is Double) error("[Vector2D] hitboxFromJson: точка должна быть [x, y]")
                    out.add((e[0] as Double).toFloat()); out.add((e[1] as Double).toFloat())
                }
                else -> error("[Vector2D] hitboxFromJson: неожиданное значение в списке точек")
            }
        }
        if (out.size % 2 != 0) error("[Vector2D] hitboxFromJson: нечётное число координат")
        return out.toFloatArray()
    }

    /** Минимальный разборщик JSON: объекты, списки, числа, строки, true/false/null. */
    private class JsonReader(val s: String) {
        var i = 0
        fun read(): Any? {
            val v = value()
            ws()
            if (i != s.length) fail()
            return v
        }
        fun fail(): Nothing = error("[Vector2D] hitboxFromJson: ошибка JSON около позиции $i")
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun value(): Any? {
            ws()
            if (i >= s.length) fail()
            return when (val c = s[i]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> str()
                't' -> lit("true", true)
                'f' -> lit("false", false)
                'n' -> lit("null", null)
                else -> if (c == '-' || c.isDigit()) number() else fail()
            }
        }
        fun lit(w: String, v: Any?): Any? { if (!s.startsWith(w, i)) fail(); i += w.length; return v }
        fun number(): Double {
            val st = i
            while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
            return s.substring(st, i).toDoubleOrNull() ?: fail()
        }
        fun str(): String {
            i++
            val sb = StringBuilder()
            while (i < s.length && s[i] != '"') {
                if (s[i] == '\\' && i + 1 < s.length) i++
                sb.append(s[i]); i++
            }
            if (i >= s.length) fail()
            i++
            return sb.toString()
        }
        fun arr(): List<Any?> {
            i++
            val l = ArrayList<Any?>()
            ws()
            if (i < s.length && s[i] == ']') { i++; return l }
            while (true) {
                l.add(value()); ws()
                if (i >= s.length) fail()
                if (s[i] == ',') { i++; continue }
                if (s[i] == ']') { i++; return l }
                fail()
            }
        }
        fun obj(): Map<String, Any?> {
            i++
            val m = HashMap<String, Any?>()
            ws()
            if (i < s.length && s[i] == '}') { i++; return m }
            while (true) {
                ws()
                if (i >= s.length || s[i] != '"') fail()
                val k = str(); ws()
                if (i >= s.length || s[i] != ':') fail()
                i++
                m[k] = value(); ws()
                if (i >= s.length) fail()
                if (s[i] == ',') { i++; continue }
                if (s[i] == '}') { i++; return m }
                fail()
            }
        }
    }
}
