package vector2d

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JointTest {

    private fun distance(a: GameObject, b: GameObject): Float {
        val dx = a.center.x - b.center.x
        val dy = a.center.y - b.center.y
        return sqrt(dx * dx + dy * dy)
    }

    @Test
    fun hingeMakesAPendulum() {
        val game = testGame { gravity = 1000f }
        val ball = game.circle(100, 0, 10) { physics() }
        game.hinge(ball, null, 0, 0)

        game.run(1)

        assertEquals(100f, sqrt(ball.center.x * ball.center.x + ball.center.y * ball.center.y), 3f)
        assertTrue(ball.center.y > 20f, "шар должен качнуться вниз: y=${ball.center.y}")
    }

    @Test
    fun rodKeepsTheDistance() {
        val game = testGame { gravity = 1000f }
        val top = game.rectangle(0, 0, 20, 20) { solid() }
        val weight = game.circle(100, 0, 10) { physics() }
        game.rod(top, weight)

        game.run(1)

        assertEquals(100f, distance(top, weight), 2f)
    }

    @Test
    fun ropeLimitsButAllowsApproach() {
        val game = testGame { gravity = 1000f }
        val top = game.rectangle(0, 0, 20, 20) { solid() }
        val weight = game.circle(0, 50, 10) { physics() }
        game.rope(top, weight, 150)

        game.run(2)

        assertTrue(distance(top, weight) <= 153f, "верёвка не должна растягиваться: ${distance(top, weight)}")
        assertTrue(distance(top, weight) > 140f, "груз должен повиснуть на верёвке")
    }

    @Test
    fun springStretchesMoreThanARod() {
        val game = testGame { gravity = 1000f }
        val top = game.rectangle(0, 0, 20, 20) { solid() }
        val soft = game.circle(0, 100, 10) { physics() }
        game.spring(top, soft, frequency = 1, damping = 0.2f)

        var maxDistance = 0f
        repeat(120) { game.run(1f / 60f); maxDistance = maxOf(maxDistance, distance(top, soft)) }

        assertTrue(maxDistance > 110f, "пружина должна растянуться: $maxDistance")
    }

    @Test
    fun weldHoldsBodiesTogether() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 200, 600, 20) { solid() }
        val left = game.rectangle(-30, 0, 40, 40) { physics() }
        val right = game.rectangle(30, 0, 40, 40) { physics() }
        game.weld(left, right, 0, 0)

        game.run(2)

        assertEquals(60f, abs(right.center.x - left.center.x), 3f)
        assertTrue(left.onGround || right.onGround)
    }

    @Test
    fun pistonLimitsTheTravel() {
        val game = testGame { gravity = 0f }
        val base = game.rectangle(0, 0, 20, 20) { solid() }
        val slider = game.rectangle(0, 0, 20, 20) { physics(); setVelocity(500, 0) }
        game.piston(slider, base, 0, 0, 1, 0).limits(0, 100)

        game.run(2)

        assertEquals(100f, slider.center.x, 4f)
    }

    @Test
    fun hingeMotorSpins() {
        val game = testGame { gravity = 0f }
        val wheel = game.circle(0, 0, 20) { physics() }
        val joint = game.hinge(wheel, null, 0, 0)
        joint.motor(speed = 90, torque = 1000)

        game.run(1)

        assertEquals(90f, joint.speed, 10f)
    }

    @Test
    fun destroyingBreaksTheJoint() {
        val game = testGame { gravity = 1000f }
        val ball = game.circle(100, 0, 10) { physics() }
        val joint = game.hinge(ball, null, 0, 0)
        joint.destroy()
        assertFalse(joint.isAlive)

        game.run(1)

        assertTrue(ball.center.y > 300f, "после разрыва шар падает свободно")
    }

    @Test
    fun jointNeedsPhysics() {
        val game = testGame()
        val plain = game.rectangle(0, 0, 20, 20)
        val other = game.rectangle(50, 0, 20, 20) { physics() }
        assertFailsWith<IllegalStateException> { game.rod(plain, other) }
    }
}
