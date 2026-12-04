package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/** Рисует в никуда и запоминает порядок вызовов. */
private class RecordingRenderer : Renderer {
    val boxes = ArrayList<Float>()
    var measures = 0

    override fun clear(color: Color) {}
    override fun drawBox(
        center: Vec2,
        size: Vec2,
        rotation: Float,
        color: Color,
        filled: Boolean,
        thickness: Float
    ) {
        boxes.add(center.x)
    }
    override fun drawCircle(center: Vec2, radius: Float, color: Color, filled: Boolean, thickness: Float) {}
    override fun drawLine(from: Vec2, to: Vec2, color: Color, thickness: Float, rounded: Boolean) {}
    override fun drawTexture(texture: Texture, center: Vec2, size: Vec2, rotation: Float, alpha: Float) {}
    override fun drawText(text: String, topLeft: Vec2, color: Color, fontSize: Float, align: Float) {}
    override fun measureText(text: String, fontSize: Float): Vec2 {
        measures++
        return Vec2(text.length * 8f, fontSize)
    }
}

class PerformanceTest {

    /** Сцена из многих падающих тел на полу и между стенами. */
    private fun crowd(count: Int): Game = testGame {
        gravity = 900f
        rectangle(0, 290, 900, 20) { solid() }
        rectangle(-440, 0, 20, 600) { solid() }
        rectangle(440, 0, 20, 600) { solid() }
        repeat(count) { i ->
            val x = -400f + (i % 40) * 20f
            val y = -280f + (i / 40) * 20f
            if (i % 2 == 0) circle(x, y, 8) { physics() } else rectangle(x, y, 14, 14) { physics() }
        }
    }

    @Test
    fun thousandBodiesStayFast() {
        val game = crowd(1000)
        val start = TimeSource.Monotonic.markNow()

        game.run(2) // 120 кадров

        val seconds = start.elapsedNow().inWholeMilliseconds / 1000.0
        // Запас большой: проверяем порядок величины, а не точное время.
        // Перебор всех пар работал бы в несколько раз дольше.
        assertTrue(seconds < 3.0, "120 кадров с 1000 телами заняли $seconds с")
    }

    @Test
    fun crowdSettlesAboveTheFloor() {
        val game = crowd(300)

        game.run(6)

        val bodies = game.findAll("").filter { it.body == Body.DYNAMIC }
        assertEquals(300, bodies.size)
        assertTrue(bodies.all { it.y < 300f && it.x in -450f..450f }, "кто-то провалился или вылетел")
    }

    @Test
    fun drawOrderFollowsZIndex() {
        val game = testGame {
            rectangle(3, 0) { zIndex = 3 }
            rectangle(1, 0) { zIndex = 1 }
            rectangle(2, 0) { zIndex = 2 }
            rectangle(0, 0) { visible = false }
        }
        game.resize(800, 600)
        val renderer = RecordingRenderer()

        game.render(renderer)
        game.render(renderer)

        // центр мира в середине окна: x = 400 + позиция
        assertEquals(listOf(401f, 402f, 403f, 401f, 402f, 403f), renderer.boxes)
    }

    @Test
    fun textIsMeasuredOnlyWhenItChanges() {
        val game = testGame { text("Счёт: 0", 0, 0, 20) }
        val label = game.findAll("").filterIsInstance<Text>().first()
        game.resize(800, 600)
        val renderer = RecordingRenderer()

        repeat(30) { game.render(renderer) }
        assertEquals(1, renderer.measures)

        label.text = "Счёт: 1"
        game.render(renderer)
        assertEquals(2, renderer.measures)
    }
}
