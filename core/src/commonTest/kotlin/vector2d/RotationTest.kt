package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RotationTest {

    @Test
    fun ordinaryBodiesDoNotRotate() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 400, 20) { solid() }
        val box = game.rectangle(-100, 0, 20, 20) { physics(); setVelocity(0, 0) }
        game.run(2)
        assertEquals(0f, box.rotation)
    }

    @Test
    fun tippingBoxFallsOverAtEdge() {
        val game = testGame { gravity = 1000f }
        // Узкая полка: ящик стоит на краю и опрокидывается.
        game.rectangle(0, 100, 40, 20) { solid() }
        val box = game.rectangle(40, 40, 40, 40) { physics(rotates = true) }

        game.run(2)

        assertTrue(kotlin.math.abs(box.rotation) > 10f, "ящик на краю должен накрениться: ${box.rotation}")
    }

    @Test
    fun rotatingBodyKeepsRotationWhenResting() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 400, 20) { solid() }
        val box = game.rectangle(0, 0, 40, 40) { physics(rotates = true) }
        game.run(3)
        assertEquals(0f, box.rotation, 1f)
        assertEquals(70f, box.y, 1.5f)
    }

    @Test
    fun angularVelocitySpinsTheBody() {
        val game = testGame { gravity = 0f }
        val box = game.rectangle(0, 0, 20, 20) { physics(rotates = true); angularVelocity = 90f }
        game.run(1)
        assertEquals(90f, box.rotation, 5f)
    }

    @Test
    fun rollingBallRollsDownASlope() {
        val game = testGame { gravity = 1000f }
        val floor = game.rectangle(0, 100, 600, 20) { solid() }
        val ball = game.circle(-200, 60, 20) { physics(rotates = true); setVelocity(200, 0) }
        game.run(2)
        assertTrue(ball.x > -100f)
        assertTrue(kotlin.math.abs(ball.rotation) > 20f, "шар должен катиться: ${ball.rotation}")
        assertNotNull(floor)
    }

    @Test
    fun rayHitsRotatedBox() {
        val game = testGame { gravity = 0f }
        game.rectangle(100, 0, 100, 10) { physics(rotates = true); rotation = 90f }
        // Тонкая горизонтальная коробка повёрнута на 90 градусов: теперь она вертикальная и высокая.
        assertNotNull(game.raycast(vec2(100, -200), vec2(100, 200)))
        assertNull(game.raycast(vec2(0, 80), vec2(300, 80)))
    }

    @Test
    fun handSetRotationMovesTheBody() {
        val game = testGame { gravity = 0f }
        val box = game.rectangle(0, 0, 20, 20) { physics(rotates = true) }
        game.run(0.2f)
        box.rotation = 45f
        game.run(0.1f)
        assertEquals(45f, box.rotation, 1f)
    }
}
