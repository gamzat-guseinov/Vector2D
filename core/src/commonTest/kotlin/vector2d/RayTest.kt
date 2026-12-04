package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RayTest {

    private fun scene(): Game = testGame {
        rectangle(100, 0, 20, 40) { solid(); tag = "box" }
        circle(300, 0, 40) { solid(); tag = "ball"; layer = "enemy" }
        circle(200, 0, 10) { trigger(); tag = "coin" }
        rectangle(150, 0, 10, 10) // декорация без физики
    }

    @Test
    fun stopsOnFirstObject() {
        val game = scene()
        val ray = game.ray(0, 0, 0, 1000)

        ray.cast()

        assertEquals("box", ray.firstHit?.obj?.tag)
        assertEquals(90f, ray.firstHit!!.distance, 0.01f)
        assertEquals(vec2(-1, 0), ray.firstHit!!.normal)
        assertEquals(90f, ray.reach, 0.01f)
    }

    @Test
    fun passesThroughAndCollectsAll() {
        val ray = scene().ray(0, 0, 0, 1000) { stopOnHit = false }

        ray.cast()

        assertEquals(listOf<Any>("box", "ball"), ray.hits.map { it.obj.tag })
    }

    @Test
    fun triggersAreSeenOnlyWhenAsked() {
        val ray = scene().ray(0, 0, 0, 1000) { stopOnHit = false; hitTriggers = true }

        ray.cast()

        assertEquals(listOf<Any>("box", "coin", "ball"), ray.hits.map { it.obj.tag })
    }

    @Test
    fun maxDistanceLimitsTheRay() {
        val ray = scene().ray(0, 0, 0, 50)

        ray.cast()

        assertFalse(ray.hasHit)
        assertEquals(50f, ray.reach)
    }

    @Test
    fun layersAndIgnoredObjectsAreSkipped() {
        val game = scene()
        val ray = game.ray(0, 0, 0, 1000) { stopOnHit = false; ignore("enemy") }
        ray.cast()
        assertEquals(listOf<Any>("box"), ray.hits.map { it.obj.tag })

        ray.collideWithAll()
        ray.ignoreObjects(game.find("box")!!)
        ray.cast()
        assertEquals(listOf<Any>("ball"), ray.hits.map { it.obj.tag })
    }

    @Test
    fun aimAtPointsTheRay() {
        val ray = testGame().ray(0, 0)

        ray.aimAt(vec2(0, 100))

        assertEquals(90f, ray.angle, 0.01f)
        assertEquals(1f, ray.direction.y, 0.001f)
    }

    @Test
    fun circleHitHasCorrectPointAndNormal() {
        val game = testGame { circle(100, 0, 40) { solid(); tag = "c" } }
        val ray = game.ray(0, 0, 0, 500)

        ray.cast()

        val hit = ray.firstHit!!
        assertEquals(60f, hit.distance, 0.01f) // центр 100, радиус 40
        assertEquals(60f, hit.point.x, 0.01f)
        assertEquals(-1f, hit.normal.x, 0.01f)
    }

    @Test
    fun rayThatMissesFindsNothing() {
        val game = testGame { rectangle(100, 200, 20, 20) { solid() } }
        val ray = game.ray(0, 0, 0, 500)

        ray.cast()

        assertFalse(ray.hasHit)
    }

    @Test
    fun flyingRayReportsHitsAndFinishes() {
        val game = scene()
        val ray = game.ray(0, 0, 0, 1000)
        val seen = ArrayList<Any>()
        var finished = false
        ray.onHit { seen.add(it.obj.tag) }
        ray.onFinish { finished = true }

        ray.fire(400)
        game.run(0.1) // кончик ещё не дошёл до коробки (40 из 90)
        assertTrue(seen.isEmpty())
        assertTrue(ray.isFlying)

        game.run(1)
        assertEquals(listOf<Any>("box"), seen)
        assertTrue(finished)
        assertFalse(ray.isFlying)
    }

    @Test
    fun raycastBetweenTwoPoints() {
        val game = scene()

        val hit = game.raycast(vec2(0, 0), vec2(500, 0))
        assertNotNull(hit)
        assertEquals("box", hit.obj.tag)

        assertNull(game.raycast(vec2(0, 0), vec2(50, 0)))
        assertNull(game.raycast(vec2(0, 0), vec2(0, 0)))
    }
}
