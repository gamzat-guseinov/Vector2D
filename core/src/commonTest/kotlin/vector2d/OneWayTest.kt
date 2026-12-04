package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OneWayTest {

    @Test
    fun jumpsUpThroughAndLandsOnTop() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 200, 10) { solid(); solidFrom(Side.TOP) }
        val box = game.rectangle(0, 200, 20, 20) { physics(); setVelocity(0, -800) }

        game.run(3)

        assertTrue(box.onGround, "после прыжка сквозь платформу тело должно встать сверху")
        assertEquals(85f, box.y, 2f)   // верх платформы 95, половина коробки 10
    }

    @Test
    fun fallingFromAboveLands() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 200, 10) { solid(); solidFrom(Side.TOP) }
        val box = game.rectangle(0, 0, 20, 20) { physics() }

        game.run(2)

        assertTrue(box.onGround)
        assertEquals(85f, box.y, 2f)
    }

    @Test
    fun ordinarySolidBlocksFromBelow() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 200, 10) { solid() }
        val box = game.rectangle(0, 200, 20, 20) { physics(); setVelocity(0, -800) }

        game.run(1)

        assertTrue(box.y > 110f, "обычная твёрдая платформа не пускает снизу: y=${box.y}")
    }

    @Test
    fun sideWallIsSolidOnlyFromOneSide() {
        val game = testGame { gravity = 0f }
        game.rectangle(100, 0, 10, 400) { solid(); solidFrom(Side.RIGHT) }
        val fromRight = game.rectangle(250, -100, 20, 20) { physics(); setVelocity(-300, 0) }
        val fromLeft = game.rectangle(0, 100, 20, 20) { physics(); setVelocity(300, 0) }

        game.run(1)

        assertTrue(fromRight.x > 100f, "справа стена твёрдая: x=${fromRight.x}")
        assertTrue(fromLeft.x > 150f, "слева стену можно пройти: x=${fromLeft.x}")
    }

    @Test
    fun passingThroughDoesNotFireCollide() {
        val game = testGame { gravity = 1000f }
        var hits = 0
        game.rectangle(0, 100, 200, 10) { solid(); solidFrom(Side.TOP); onCollide { hits++ } }
        game.rectangle(0, 200, 20, 20) { physics(); setVelocity(0, -800) }

        game.run(0.35f)

        assertEquals(0, hits)
    }

    @Test
    fun solidFromAllSidesRestoresBlocking() {
        val game = testGame { gravity = 1000f }
        val platform = game.rectangle(0, 100, 200, 10) { solid(); solidFrom(Side.TOP) }
        platform.solidFromAllSides()
        val box = game.rectangle(0, 200, 20, 20) { physics(); setVelocity(0, -800) }

        game.run(1)

        assertTrue(box.y > 110f)
    }

    @Test
    fun rotatedSolidPlatformIsASlope() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 400, 20) { solid(); rotation = 30f }
        val ball = game.circle(0, 0, 10) { physics() }

        game.run(1.5f)

        assertTrue(ball.x > 30f, "шар должен съехать по наклонной платформе: x=${ball.x}")
    }
}
