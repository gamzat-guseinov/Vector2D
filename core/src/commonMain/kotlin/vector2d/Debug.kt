package vector2d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.roundToInt

/** Отладка поверх игры. Клавиша F1 включает и выключает всё сразу. */
class Debug {
    var enabled = true
    var grid = false
    var gridSize = 50f
    var axes = false
    var colliders = false
    var mouse = false
    var cameraInfo = false
    var fps = false

    var gridColor = Color(1f, 1f, 1f, 0.12f)
    var textColor = Color.WHITE

    fun showAll() {
        grid = true
        axes = true
        colliders = true
        mouse = true
        cameraInfo = true
        fps = true
    }

    internal fun drawBackground(r: Renderer, v: Viewport, cam: Camera) {
        if (!enabled) return
        if (grid) drawGrid(r, v, cam)
        if (axes) drawAxes(r, v, cam)
    }

    internal fun drawForeground(
        r: Renderer,
        v: Viewport,
        cam: Camera,
        input: Input,
        objects: List<GameObject>,
        currentFps: Int
    ) {
        if (!enabled) return
        if (colliders) drawColliders(r, v, cam, objects)

        var line = 0
        fun info(text: String) {
            r.drawText(text, Vec2(10f, 8f + line * 20f), textColor, 15f)
            line += 1
        }

        if (fps) info("FPS: $currentFps")
        if (mouse) {
            val m = v.toWorld(input.mouse, cam)
            info("Мышь: ${m.x.roundToInt()}, ${m.y.roundToInt()}")
        }
        if (cameraInfo) {
            val zoom = (cam.zoom * 100).roundToInt() / 100f
            info("Камера: ${cam.x.roundToInt()}, ${cam.y.roundToInt()}  Зум: $zoom")
        }
    }

    private fun drawColliders(
        r: Renderer,
        v: Viewport,
        cam: Camera,
        objects: List<GameObject>
    ) {
        for (o in objects) {
            if (!o.visible || o.ui || o.body == Body.NONE) continue

            val color = when {
                o.isTrigger -> Color.YELLOW
                o.body == Body.STATIC -> Color.GREEN
                else -> Color.CYAN
            }
            val c = v.toScreen(o.hitCenter, cam)

            if (o.hasParts) {
                drawPolygons(r, o, color, cam, v)
            } else if (o.hitRound) {
                r.drawCircle(c, o.hitW / 2f * cam.zoom, color, filled = false)
            } else {
                val size = Vec2(o.hitW * cam.zoom, o.hitH * cam.zoom)
                r.drawBox(c, size, o.hitRotation, color, filled = false)
            }
        }
    }

    private fun drawPolygons(r: Renderer, o: GameObject, color: Color, cam: Camera, v: Viewport) {
        val rad = o.hitRotation * (PI.toFloat() / 180f)
        val cs = cos(rad)
        val sn = sin(rad)
        for (c in o.hitCircles) {
            val lx = c[0] - o.hitOffsetX; val ly = c[1] - o.hitOffsetY
            val centre = v.toScreen(Vec2(o.hitCx + lx * cs - ly * sn, o.hitCy + lx * sn + ly * cs), cam)
            r.drawCircle(centre, c[2] * cam.zoom, color, filled = false)
        }
        for (poly in o.hitPolygons) {
            val n = poly.size / 2
            for (k in 0 until n) {
                val j = (k + 1) % n
                // Локальная точка -> поворот вокруг центра объекта -> мир -> экран.
                val ax = poly[k * 2] - o.hitOffsetX; val ay = poly[k * 2 + 1] - o.hitOffsetY
                val bx = poly[j * 2] - o.hitOffsetX; val by = poly[j * 2 + 1] - o.hitOffsetY
                val a = v.toScreen(Vec2(o.hitCx + ax * cs - ay * sn, o.hitCy + ax * sn + ay * cs), cam)
                val b = v.toScreen(Vec2(o.hitCx + bx * cs - by * sn, o.hitCy + bx * sn + by * cs), cam)
                r.drawLine(a, b, color, 1f)
            }
        }
    }

    private fun drawGrid(r: Renderer, v: Viewport, cam: Camera) {
        if (gridSize <= 0f) return
        val topLeft = v.toWorld(Vec2(0f, 0f), cam)
        val bottomRight = v.toWorld(Vec2(v.width, v.height), cam)

        var wx = floor(topLeft.x / gridSize) * gridSize
        while (wx <= bottomRight.x) {
            val sx = v.toScreen(Vec2(wx, 0f), cam).x
            r.drawLine(Vec2(sx, 0f), Vec2(sx, v.height), gridColor)
            wx += gridSize
        }

        var wy = floor(topLeft.y / gridSize) * gridSize
        while (wy <= bottomRight.y) {
            val sy = v.toScreen(Vec2(0f, wy), cam).y
            r.drawLine(Vec2(0f, sy), Vec2(v.width, sy), gridColor)
            wy += gridSize
        }
    }

    private fun drawAxes(r: Renderer, v: Viewport, cam: Camera) {
        val o = v.toScreen(Vec2(0f, 0f), cam)
        r.drawLine(Vec2(0f, o.y), Vec2(v.width, o.y), Color.RED, 2f)    // ось X
        r.drawLine(Vec2(o.x, 0f), Vec2(o.x, v.height), Color.GREEN, 2f) // ось Y
    }
}
