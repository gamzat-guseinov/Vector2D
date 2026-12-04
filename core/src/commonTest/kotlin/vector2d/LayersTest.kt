package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LayersTest {

    @Test
    fun ignoredLayerFallsThrough() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 400, 20) { solid(); layer = "ground" }
        val ghost = game.rectangle(0, 0, 20, 20) { physics(); ignore("ground") }

        game.run(2)

        assertTrue(ghost.y > 200f)
    }

    @Test
    fun collideOnlyFiltersEverythingElse() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 100, 400, 20) { solid() }
        val picky = game.rectangle(0, 0, 20, 20) { physics(); collideOnly("player") }

        game.run(2)

        assertTrue(picky.y > 200f)
    }

    @Test
    fun bothSidesMustAgree() {
        val a = testGame().rectangle { layer = "a"; ignore("b") }
        val b = testGame().rectangle { layer = "b" }

        assertFalse(a.canCollideWith(b))
        assertFalse(b.canCollideWith(a))
    }

    @Test
    fun collideWithAllResetsFilters() {
        val a = testGame().rectangle { ignore("default") }
        val b = testGame().rectangle()
        assertFalse(a.canCollideWith(b))

        a.collideWithAll()

        assertTrue(a.canCollideWith(b))
    }

    @Test
    fun enumLayersWork() {
        val a = testGame().rectangle { layer = Kind.BULLET; ignore(Kind.PLAYER) }
        val b = testGame().rectangle { layer = Kind.PLAYER }

        assertFalse(a.canCollideWith(b))
    }

    private enum class Kind { PLAYER, BULLET }
}
