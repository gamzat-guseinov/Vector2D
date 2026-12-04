package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnimationScriptTest {

    @Test
    fun stepsRunOneAfterAnother() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10)

        box.animate {
            moveTo(100, 0, 0.5, Ease.LINEAR)
            moveTo(100, 50, 0.5, Ease.LINEAR)
        }

        game.run(0.25)
        assertEquals(50f, box.x, 3f)
        assertEquals(0f, box.y, 0.1f)

        game.run(0.5)
        assertEquals(100f, box.x, 0.5f)
        assertTrue(box.y > 0f)

        game.run(1)
        assertEquals(50f, box.y, 0.5f)
    }

    @Test
    fun waitPausesTheScript() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10)

        box.animate {
            wait(1)
            moveTo(100, 0, 0.2)
        }

        game.run(0.8)
        assertEquals(0f, box.x)

        game.run(1)
        assertEquals(100f, box.x, 0.5f)
    }

    @Test
    fun parallelRunsTogetherAndWaitsForTheLongest() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10)
        var done = false

        box.animate(onDone = { done = true }) {
            parallel {
                moveTo(100, 0, 0.3, Ease.LINEAR)
                fadeTo(0.5, 1.0)
            }
        }

        game.run(0.4)
        assertEquals(100f, box.x, 0.5f)
        assertTrue(box.alpha < 1f)
        assertFalse(done)

        game.run(1)
        assertTrue(done)
        assertEquals(0.5f, box.alpha, 0.01f)
    }

    @Test
    fun repeatRunsStepsSeveralTimes() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10)
        var calls = 0

        box.animate {
            repeat(3) {
                moveBy(10, 0, 0.1, Ease.LINEAR)
                call { calls++ }
            }
        }
        game.run(1)

        assertEquals(3, calls)
        assertEquals(30f, box.x, 0.5f)
    }

    @Test
    fun foreverLoopsUntilStopped() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10)
        var laps = 0

        box.animate {
            forever {
                moveBy(100, 0, 0.2)
                moveBy(-100, 0, 0.2)
                call { laps++ }
            }
        }
        game.run(2)
        assertTrue(laps in 4..5, "кругов: $laps")

        box.stopAnimations()
        val stopped = laps
        game.run(1)
        assertEquals(stopped, laps)
    }

    @Test
    fun sequenceInsideParallelMakesATrack() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10)
        var done = false

        box.animate(onDone = { done = true }) {
            parallel {
                sequence {
                    moveTo(50, 0, 0.2)
                    moveTo(50, 50, 0.2)
                }
                rotateBy(90, 0.3)
            }
        }
        game.run(1)

        assertTrue(done)
        assertEquals(50f, box.y, 0.5f)
        assertEquals(90f, box.rotation, 0.5f)
    }

    @Test
    fun customTweenAnimatesAnyNumber() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10)

        box.tween(10, 110, 0.5, Ease.LINEAR) { box.width = it }
        game.run(0.25)
        assertEquals(60f, box.width, 3f)

        game.run(1)
        assertEquals(110f, box.width, 0.5f)
    }

    @Test
    fun moveAlongCurveEndsAtTheLastPoint() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10)

        box.moveAlongCurve(listOf(vec2(100, -200), vec2(200, 0)), 1.0, Ease.LINEAR)
        game.run(0.5)
        assertEquals(100f, box.x, 3f)
        assertEquals(-100f, box.y, 3f)

        game.run(1)
        assertEquals(200f, box.x, 0.5f)
        assertEquals(0f, box.y, 0.5f)
    }

    @Test
    fun resizeAndRotateByWork() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10)

        box.resizeTo(40, 20, 0.2)
        box.rotateBy(45, 0.2)
        game.run(0.5)

        assertEquals(40f, box.width, 0.5f)
        assertEquals(20f, box.height, 0.5f)
        assertEquals(45f, box.rotation, 0.5f)
    }

    @Test
    fun timeScaleSlowsAnimations() {
        val game = testGame { timeScale = 0.5f }
        val box = game.rectangle(0, 0, 10, 10)

        box.moveTo(100, 0, 1.0, Ease.LINEAR)
        game.run(1)

        assertEquals(50f, box.x, 3f)
    }
}
