package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CompoundTest {

    @Test
    fun compoundBoundsCoverAllParts() {
        val game = testGame()
        val o = game.rectangle(0, 0, 10, 10) {
            addHitbox(20, 20)
            addHitboxCircle(20, 0, 30)
        }
        assertEquals(20f, o.hitboxWidth, 0.01f)
        assertEquals(50f, o.hitboxHeight, 0.01f)
    }

    @Test
    fun legsPartLandsOnFloor() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 300, 1000, 40) { solid() }       // верх пола: 280
        val o = game.rectangle(0, 0, 20, 20) {
            physics()
            addHitbox(20, 20)
            addHitboxCircle(20, 0, 30)                     // голень-шар ниже туловища на 30
        }
        game.run(2)
        // нижняя точка круга: центр объекта + 30 + 10 = 280
        assertEquals(280f, o.y + 40f, 4f)
    }

    @Test
    fun negativeGroupNeverCollides() {
        fun fall(group: Int): Float {
            val game = testGame { gravity = 1000f }
            game.rectangle(0, 300, 1000, 40) { solid() }
            val a = game.rectangle(0, 200, 40, 40) { physics(); collisionGroup = group }
            val b = game.rectangle(0, 100, 40, 40) { physics(); collisionGroup = group }
            game.run(2)
            return a.y - b.y
        }
        assertTrue(fall(0) >= 35f, "обычно коробки лежат стопкой")
        assertTrue(fall(-1) < 5f, "в отрицательной группе проходят друг сквозь друга")
    }

    @Test
    fun positiveGroupOverridesLayers() {
        val game = testGame()
        val a = game.rectangle(0, 0, 10, 10) { layer = "a"; ignore("b"); collisionGroup = 3 }
        val b = game.rectangle(0, 0, 10, 10) { layer = "b"; collisionGroup = 3 }
        assertTrue(a.canCollideWith(b))
    }

    @Test
    fun circlesRoundTripThroughJson() {
        val game = testGame()
        val a = game.rectangle(0, 0, 10, 10) { addHitbox(20, 20); addHitboxCircle(10, 0, 20) }
        val b = game.rectangle(0, 0, 10, 10) { hitboxFromJson(a.hitboxToJson()) }
        assertEquals(a.hitboxToJson(), b.hitboxToJson())
        assertEquals(a.hitboxHeight, b.hitboxHeight, 0.01f)
    }
}
