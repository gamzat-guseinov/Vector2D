package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MathTest {

    @Test
    fun vectorOperations() {
        val v = vec2(3, 4)
        assertEquals(5f, v.length)
        assertEquals(vec2(6, 8), v * 2)
        assertEquals(vec2(1, 2), vec2(2, 4) / 2)
        assertEquals(vec2(4, 6), v + vec2(1, 2))
        assertEquals(1f, v.normalized().length, 0.0001f)
        assertEquals(Vec2(), Vec2().normalized())
    }

    @Test
    fun colorFromHex() {
        assertEquals(Color.rgb(255, 128, 0), Color.hex("ff8000"))
        assertEquals(Color.hex("ff8000"), Color.hex("#ff8000"))
        assertEquals(0.5f, Color.hex("ffffff80").a, 0.01f)
    }

    @Test
    fun easeCurvesStartAtZeroAndEndAtOne() {
        for (ease in Ease.all) {
            assertEquals(0f, ease.curve(0f), 0.0001f, ease.name)
            assertEquals(1f, ease.curve(1f), 0.0001f, ease.name)
        }
    }

    @Test
    fun randomAndChanceStayInRange() {
        repeat(200) {
            assertTrue(random(10, 20) in 10f..20f)
        }
        assertTrue(!chance(0))
        assertTrue(chance(100))
    }

    @Test
    fun allReadyCurvesExistAndHaveUniqueNames() {
        assertEquals(29, Ease.all.size)
        assertEquals(Ease.all.size, Ease.all.map { it.name }.toSet().size)
    }

    @Test
    fun backOvershootsAndInCurvesStartSlow() {
        assertTrue(Ease.BACK_OUT(0.8f) > 1f, "проскок за финиш")
        assertTrue(Ease.BACK_IN(0.2f) < 0f, "отъезд назад")
        assertTrue(Ease.QUAD_IN(0.5f) < 0.5f)
        assertTrue(Ease.QUAD_OUT(0.5f) > 0.5f)
        assertEquals(0.5f, Ease.QUAD_IN_OUT(0.5f), 0.0001f)
    }

    @Test
    fun customCurveWorksWithFormula() {
        val cube = Ease { t -> t * t * t }

        assertEquals(0.125f, cube(0.5f), 0.0001f)
    }

    @Test
    fun cssBezierMatchesKnownValues() {
        val linearLike = Ease.bezier(0.0, 0.0, 1.0, 1.0)
        assertEquals(0.5f, linearLike(0.5f), 0.001f)

        val easeOut = Ease.bezier(0.0, 0.0, 0.58, 1.0)
        assertTrue(easeOut(0.5f) > 0.5f)
        assertEquals(0f, easeOut(0f))
        assertEquals(1f, easeOut(1f))
    }

    @Test
    fun stepsJumpBetweenLevels() {
        val steps = Ease.steps(4)

        assertEquals(0f, steps(0.2f))
        assertEquals(0.25f, steps(0.3f))
        assertEquals(0.75f, steps(0.9f))
        assertEquals(1f, steps(1f))
    }

    @Test
    fun bezierPointsPassThroughEnds() {
        val path = listOf(vec2(0, 0), vec2(100, 200), vec2(200, 0))

        assertEquals(vec2(0, 0), bezier(path, 0f))
        assertEquals(vec2(200, 0), bezier(path, 1f))
        assertEquals(vec2(100, 100), bezier(path, 0.5f))
    }
}
