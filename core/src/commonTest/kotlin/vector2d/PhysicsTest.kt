package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhysicsTest {

    @Test
    fun objectFallsAndLandsOnFloor() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 400, 20) { solid() }
        val box = game.rectangle(0, 0, 20, 20) { physics() }

        game.run(2)

        assertTrue(box.onGround)
        assertEquals(80f, box.y, 1f) // верх пола 90, половина коробки 10
    }

    @Test
    fun fastObjectDoesNotTunnelThroughWall() {
        val game = testGame { gravity = 0f }
        game.rectangle(200, 0, 10, 400) { solid() }
        val bullet = game.circle(0, 0, 10) { physics(); setVelocity(3000, 0) }

        game.run(1)

        assertTrue(bullet.x < 200f, "пуля пролетела сквозь стену: x=${bullet.x}")
    }

    @Test
    fun collisionEventFiresOnce() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 400, 20) { solid() }
        var hits = 0
        game.rectangle(0, 0, 20, 20) {
            physics()
            onCollide { hits++ }
        }

        game.run(2)

        assertEquals(1, hits)
    }

    @Test
    fun triggerDetectsButDoesNotBlock() {
        val game = testGame { gravity = 1000f }
        var entered = false
        game.rectangle(0, 100, 100, 20) { trigger(); onCollide { entered = true } }
        val box = game.rectangle(0, 0, 20, 20) { physics() }

        game.run(1)

        assertTrue(entered)
        assertTrue(box.y > 100f, "триггер не должен держать объект")
    }

    @Test
    fun bouncyBallBounces() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 300, 400, 20) { solid() }
        val ball = game.circle(0, 0, 20) { physics(); bounce = 0.9f }

        var wentUpAfterHit = false
        repeat(240) {
            game.update(1f / 60f)
            if (ball.y > 250f && ball.vy < -100f) wentUpAfterHit = true
        }

        assertTrue(wentUpAfterHit)
    }

    @Test
    fun pausedGameDoesNotMove() {
        val game = testGame { gravity = 1000f }
        val box = game.rectangle(0, 0, 20, 20) { physics() }
        game.paused = true

        game.run(1)

        assertEquals(0f, box.y)
        assertFalse(box.onGround)
    }
}
