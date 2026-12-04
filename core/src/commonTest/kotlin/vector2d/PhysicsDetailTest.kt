package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PhysicsDetailTest {

    @Test
    fun densityScalesMass() {
        val game = testGame { gravity = 0f }
        val light = game.rectangle(0, 0, 50, 50) { physics() }
        val heavy = game.rectangle(100, 0, 50, 50) { physics(); density = 4f }
        assertEquals(1f, light.massKg, 0.01f)
        assertEquals(4f, heavy.massKg, 0.01f)
        heavy.mass = 10f
        assertEquals(10f, heavy.massKg, 0.01f)
    }

    @Test
    fun forceAcceleratesLightBodiesMore() {
        val game = testGame { gravity = 0f }
        val light = game.rectangle(0, 0, 50, 50) { physics() }
        val heavy = game.rectangle(0, 200, 50, 50) { physics(); density = 5f }
        game.onUpdate {
            light.applyForce(1000, 0)
            heavy.applyForce(1000, 0)
        }
        game.run(0.5)
        assertTrue(light.vx > heavy.vx * 3f, "light=${light.vx} heavy=${heavy.vx}")
    }

    @Test
    fun impulseChangesVelocityByMass() {
        val game = testGame { gravity = 0f }
        val box = game.rectangle(0, 0, 50, 50) { physics(); density = 2f }
        box.applyImpulse(200, 0)
        game.run(0.05)
        assertEquals(100f, box.vx, 5f)
    }

    @Test
    fun airDragSlowsAndMaxSpeedClamps() {
        val game = testGame { gravity = 0f }
        val free = game.rectangle(0, 0, 50, 50) { physics(); vx = 300f }
        val dragged = game.rectangle(0, 200, 50, 50) { physics(); vx = 300f; drag = 3f }
        val capped = game.rectangle(0, 400, 50, 50) { physics(); vx = 900f; maxSpeed = 200f }
        game.run(0.5)
        assertTrue(dragged.vx < free.vx * 0.5f, "dragged=${dragged.vx} free=${free.vx}")
        assertTrue(capped.vx <= 201f, "capped=${capped.vx}")
    }

    @Test
    fun worldAirDragAppliesToEveryone() {
        val game = testGame { gravity = 0f }
        val a = game.rectangle(0, 0, 50, 50) { physics(); vx = 300f }
        game.world.airDrag = 3f
        game.run(0.5)
        assertTrue(a.vx < 150f, "vx=${a.vx}")
    }

    @Test
    fun frictionJointStopsSliding() {
        val game = testGame { gravity = 0f }
        val puck = game.circle(100, 100, 10) { physics(); vx = 200f }
        game.friction(puck, null, 50, 10)
        game.run(1)
        assertTrue(puck.vx < 20f, "vx=${puck.vx}")
    }
}
