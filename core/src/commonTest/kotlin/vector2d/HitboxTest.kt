package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HitboxTest {

    @Test
    fun defaultHitboxIsTheObjectSize() {
        val game = testGame()
        val box = game.rectangle(0, 0, 40, 20)
        assertEquals(40f, box.hitboxWidth)
        assertEquals(20f, box.hitboxHeight)
        assertEquals(box.center.x, box.hitboxCenter.x)
    }

    @Test
    fun smallerHitboxLandsLower() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 400, 20) { solid() }
        val box = game.rectangle(0, 0, 40, 40) { physics(); hitbox(40, 20) }

        game.run(2)

        // Хитбокс высотой 20 стоит на полу (верх 90): центр на 80, половина хитбокса 10.
        assertEquals(80f, box.y, 1f)
    }

    @Test
    fun offsetMovesTheSolidPart() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 400, 20) { solid() }
        // Хитбокс только внизу картинки: сдвиг на 15 вниз.
        val box = game.rectangle(0, 0, 40, 40) { physics(); hitbox(40, 10, 0, 15) }

        game.run(2)

        // Низ хитбокса = y + 15 + 5 = 90 (верх пола), значит y = 70.
        assertEquals(70f, box.y, 1f)
    }

    @Test
    fun resetReturnsFullSize() {
        val game = testGame()
        val box = game.rectangle(0, 0, 40, 40) { hitbox(10, 10) }
        box.resetHitbox()
        assertEquals(40f, box.hitboxWidth)
    }

    @Test
    fun circleHitboxOnRectangleImage() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 400, 20) { solid() }
        val ball = game.rectangle(0, 0, 40, 40) { physics(); hitboxCircle(20) }

        game.run(2)

        assertTrue(ball.onGround)
        assertEquals(80f, ball.y, 1.5f)
    }

    @Test
    fun hitboxCanChangeWhileRunning() {
        val game = testGame { gravity = 0f }
        val wall = game.rectangle(100, 0, 20, 200) { solid() }
        val box = game.rectangle(0, 0, 20, 20) { physics(); setVelocity(200, 0) }
        wall.hitbox(2, 2, 0, 500)   // стена «выключена»: хитбокс далеко внизу

        game.run(1)

        assertTrue(box.x > 100f, "объект должен пройти сквозь убранный хитбокс: x=${box.x}")
    }

    @Test
    fun rayHitsTheHitboxNotTheImage() {
        val game = testGame()
        game.rectangle(100, 0, 100, 100) { solid(); hitbox(20, 20) }

        assertNull(game.raycast(vec2(0, 45), vec2(300, 45)))   // над хитбоксом, но в картинке
        assertNotNull(game.raycast(vec2(0, 0), vec2(300, 0)))
    }

    @Test
    fun clickStillUsesTheImage() {
        val game = testGame()
        val box = game.rectangle(0, 0, 100, 100) { hitbox(10, 10) }
        assertTrue(box.contains(vec2(40, 40)))
        assertFalse(box.hitboxWidth >= 100f)
    }
}
