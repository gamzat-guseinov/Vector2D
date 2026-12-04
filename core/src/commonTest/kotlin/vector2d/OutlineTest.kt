package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Запоминает, какие фигуры были нарисованы. */
private class ShapeLog : Renderer {
    class Box(val size: Vec2, val color: Color, val filled: Boolean, val thickness: Float)
    class Round(val radius: Float, val color: Color, val filled: Boolean, val thickness: Float)

    val boxes = ArrayList<Box>()
    val circles = ArrayList<Round>()

    override fun clear(color: Color) {}
    override fun drawBox(center: Vec2, size: Vec2, rotation: Float, color: Color, filled: Boolean, thickness: Float) {
        boxes.add(Box(size, color, filled, thickness))
    }
    override fun drawCircle(center: Vec2, radius: Float, color: Color, filled: Boolean, thickness: Float) {
        circles.add(Round(radius, color, filled, thickness))
    }
    override fun drawLine(from: Vec2, to: Vec2, color: Color, thickness: Float, rounded: Boolean) {}
    override fun drawTexture(texture: Texture, center: Vec2, size: Vec2, rotation: Float, alpha: Float) {}
    override fun drawText(text: String, topLeft: Vec2, color: Color, fontSize: Float, align: Float) {}
    override fun measureText(text: String, fontSize: Float) = Vec2(10f, 10f)
}

class OutlineTest {

    private fun draw(game: Game): ShapeLog {
        game.resize(800, 600)
        return ShapeLog().also { game.render(it) }
    }

    @Test
    fun noOutlineByDefault() {
        val game = testGame { rectangle(0, 0, 100, 50) }

        val log = draw(game)

        assertEquals(1, log.boxes.size)
        assertTrue(log.boxes[0].filled)
    }

    @Test
    fun boxOutlineIsDrawnOutsideTheShape() {
        val game = testGame { rectangle(0, 0, 100, 50) { outline(Color.YELLOW, 4) } }

        val log = draw(game)

        assertEquals(2, log.boxes.size)
        val line = log.boxes[1]
        assertFalse(line.filled)
        assertEquals(4f, line.thickness)
        assertEquals(104f, line.size.x) // 100 + толщина: обводка снаружи
        assertEquals(54f, line.size.y)
        assertEquals(Color.YELLOW, line.color)
    }

    @Test
    fun circleOutlineIsBiggerThanTheCircle() {
        val game = testGame { circle(0, 0, 30) { outline(Color.RED, 6) } }

        val log = draw(game)

        assertEquals(2, log.circles.size)
        assertEquals(33f, log.circles[1].radius) // 30 + половина толщины
        assertEquals(6f, log.circles[1].thickness)
        assertFalse(log.circles[1].filled)
    }

    @Test
    fun outlineFollowsAlphaAndScale() {
        val game = testGame {
            rectangle(0, 0, 100, 50) {
                outline(Color.WHITE, 4)
                alpha = 0.5f
                scale = 2f
            }
        }

        val line = draw(game).boxes[1]

        assertEquals(0.5f, line.color.a, 0.001f)
        assertEquals(8f, line.thickness, 0.001f)
    }

    @Test
    fun removeOutlineStopsDrawingIt() {
        val game = testGame { rectangle(0, 0, 100, 50) { outline(); removeOutline() } }

        assertEquals(1, draw(game).boxes.size)
    }

    @Test
    fun outlineToChangesWidthAndColorSmoothly() {
        val game = testGame()
        val box = game.rectangle(0, 0, 100, 50) { outline(Color.BLACK, 0) }

        box.outlineTo(6, Color.WHITE, 1.0, Ease.LINEAR)
        game.run(0.5)
        assertEquals(3f, box.outlineWidth, 0.3f)
        assertEquals(0.5f, box.outlineColor.r, 0.05f)

        game.run(1)
        assertEquals(6f, box.outlineWidth, 0.01f)
        assertEquals(Color.WHITE, box.outlineColor)
    }

    @Test
    fun buttonAndSpriteMissingFileAlsoGetOutline() {
        val game = testGame { button("OK", 0, 0, 100, 40) { outline(Color.GREEN, 2) } }

        val log = draw(game)

        assertEquals(2, log.boxes.size)
        assertEquals(Color.GREEN, log.boxes[1].color)
    }
}

class ShapeOutlineTest {

    private class LineLog : Renderer {
        var lines = 0
        var boxes = 0
        var circles = 0
        override fun clear(color: Color) {}
        override fun drawBox(center: Vec2, size: Vec2, rotation: Float, color: Color, filled: Boolean, thickness: Float) { boxes++ }
        override fun drawCircle(center: Vec2, radius: Float, color: Color, filled: Boolean, thickness: Float) { circles++ }
        override fun drawLine(from: Vec2, to: Vec2, color: Color, thickness: Float, rounded: Boolean) { lines++ }
        override fun drawTexture(texture: Texture, center: Vec2, size: Vec2, rotation: Float, alpha: Float) {}
        override fun drawText(text: String, topLeft: Vec2, color: Color, fontSize: Float, align: Float) {}
        override fun measureText(text: String, fontSize: Float) = Vec2(10f, 10f)
    }

    private fun draw(game: Game): LineLog {
        game.resize(800, 600)
        return LineLog().also { game.render(it) }
    }

    @Test
    fun outlineFollowsPolygonHitbox() {
        val game = testGame {
            rectangle(0, 0, 60, 60) {
                hitboxPolygon(0, -30, 30, 30, -30, 30)
                outline(Color.YELLOW, 3)
            }
        }
        val log = draw(game)
        assertEquals(3, log.lines)          // три ребра треугольника
        assertEquals(1, log.boxes)          // только сама фигура, без прямоугольной обводки
    }

    @Test
    fun outlineByShapeCanBeTurnedOff() {
        val game = testGame {
            rectangle(0, 0, 60, 60) {
                hitboxPolygon(0, -30, 30, 30, -30, 30)
                outline(Color.YELLOW, 3)
                outlineByShape = false
            }
        }
        val log = draw(game)
        assertEquals(0, log.lines)
        assertEquals(2, log.boxes)
    }

    @Test
    fun circlePartsGetCircleOutline() {
        val game = testGame {
            rectangle(0, 0, 60, 60) {
                addHitbox(20, 20)
                addHitboxCircle(20, 0, 25)
                outline(Color.YELLOW, 3)
            }
        }
        val log = draw(game)
        assertEquals(4, log.lines)
        assertEquals(1, log.circles)
    }
}
