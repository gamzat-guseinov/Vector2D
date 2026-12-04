package vector2d

import kotlin.test.Test
import kotlin.test.assertTrue

class SurfaceTest {

    private fun slide(setup: Game.() -> Unit): Float {
        val game = testGame { gravity = 1000f; setup() }
        game.rectangle(0, 100, 2000, 40) { solid(); layer = "ice"; friction = 0.8f }
        val box = game.rectangle(-500, 60, 40, 40) { physics(); layer = "player"; friction = 0.8f; vx = 300f }
        game.run(1)
        return box.vx
    }

    @Test
    fun pairFrictionMakesIceSlippery() {
        val normal = slide { }
        val ice = slide { surface("ice", "player", friction = 0.01) }
        assertTrue(ice > normal + 100f, "ice=$ice normal=$normal")
    }

    @Test
    fun pairBounceWorksInBothOrders() {
        val game = testGame { gravity = 1000f; surface("player", "pad", bounce = 0.9) }
        game.rectangle(0, 300, 400, 40) { solid(); layer = "pad" }
        val ball = game.circle(0, 0, 15) { physics(); layer = "player" }
        var top = 0f
        var wasDown = false
        game.onUpdate {
            if (ball.vy > 0f) wasDown = true
            if (wasDown && ball.vy < -100f) top = minOf(top, ball.vy)
        }
        game.run(2)
        assertTrue(top < -300f, "после отскока скорость вверх должна быть большой: $top")
    }

    @Test
    fun clearSurfacesRestoresDefaults() {
        val cleared = slide { surface("ice", "player", friction = 0.01); clearSurfaces() }
        val normal = slide { }
        assertTrue(kotlin.math.abs(cleared - normal) < 1f, "cleared=$cleared normal=$normal")
    }
}
