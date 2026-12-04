package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class HitboxPolygonTest {

    @Test
    fun triangleHitboxSetsBoundsAndArea() {
        val game = testGame()
        val ship = game.rectangle(0, 0, 60, 60) { physics(); hitboxPolygon(0, -30, 30, 30, -30, 30) }
        assertEquals(60f, ship.hitboxWidth, 0.01f)
        assertEquals(60f, ship.hitboxHeight, 0.01f)
        assertEquals(0.72f, ship.massKg, 0.01f) // площадь 1800 пикселей² / 2500
    }

    @Test
    fun triangleRestsOnFloorOnItsBase() {
        val game = testGame { gravity = 1000f }
        game.rectangle(-500, 200, 1000, 40) { solid() }
        val tri = game.rectangle(0, 0, 60, 60) { physics(); hitboxPolygon(0, -30, 30, 30, -30, 30) }
        game.run(2)
        // дно хитбокса (центр + 30) лежит на полу (верх пола 200 - 20 = 180: объекты по центру)
        assertEquals(180f, tri.hitboxCenter.y + 30f, 3f)
    }

    @Test
    fun concaveLShapeIsSplitAndFalls() {
        val game = testGame { gravity = 1000f }
        game.rectangle(-500, 300, 1000, 40) { solid() }
        val l = game.rectangle(0, 0, 80, 80) {
            physics()
            hitboxPolygon(-40, -40, 0, -40, 0, 0, 40, 0, 40, 40, -40, 40)
        }
        game.run(2)
        assertTrue(l.center.y > 100f, "L-образное тело должно упасть: y=${l.center.y}")
    }

    @Test
    fun jsonRoundTrip() {
        val game = testGame()
        val a = game.rectangle(0, 0, 60, 60) { hitboxPolygon(0, -30, 30, 30, -30, 30) }
        val json = a.hitboxToJson()
        val b = game.rectangle(0, 0, 10, 10) { hitboxFromJson(json) }
        assertEquals(json, b.hitboxToJson())
        assertEquals(60f, b.hitboxWidth, 0.01f)
    }

    private fun polygonCount(json: String): Int {
        val o = testGame().rectangle(0, 0, 10, 10)
        o.hitboxFromJson(json)
        return o.hitboxToJson().split("]], [[").size
    }

    @Test
    fun jsonAcceptsSeveralForms() {
        assertEquals(1, polygonCount("[[0,0],[10,0],[0,10]]"))
        assertEquals(1, polygonCount("{\"points\": [[0,0],[10,0],[0,10]]}"))
        assertEquals(1, polygonCount("[0,0, 10,0, 0,10]"))
        assertEquals(2, polygonCount("{\"polygons\": [[[0,0],[10,0],[0,10]], [[0,0],[5,0],[0,5]]]}"))
    }

    @Test
    fun badInputGivesClearErrors() {
        val game = testGame()
        val o = game.rectangle(0, 0, 10, 10)
        assertFailsWith<IllegalArgumentException> { o.hitboxPolygon(0, 0, 1, 1) }
        assertFailsWith<IllegalStateException> { o.hitboxFromJson("[[0,0],[1,1]]") }
        assertFailsWith<IllegalStateException> { o.hitboxFromJson("{oops") }
    }

    @Test
    fun resetHitboxDropsPolygons() {
        val game = testGame()
        val o = game.rectangle(0, 0, 40, 40) { hitboxPolygon(0, -10, 10, 10, -10, 10) }
        o.resetHitbox()
        assertEquals(40f, o.hitboxWidth, 0.01f)
        assertEquals("{\"polygons\": []}", o.hitboxToJson())
    }
}
