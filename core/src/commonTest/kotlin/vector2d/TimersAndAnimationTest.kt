package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TimersAndAnimationTest {

    @Test
    fun afterFiresOnce() {
        val game = testGame()
        var count = 0
        game.after(0.5) { count++ }

        game.run(0.4)
        assertEquals(0, count)
        game.run(1)
        assertEquals(1, count)
    }

    @Test
    fun everyRepeatsAndCanBeLimited() {
        val game = testGame()
        var count = 0
        game.every(0.1, times = 3) { count++ }

        game.run(2)

        assertEquals(3, count)
    }

    @Test
    fun cancelledTimerDoesNotFire() {
        val game = testGame()
        var fired = false
        game.after(0.2) { fired = true }.cancel()

        game.run(1)

        assertEquals(false, fired)
    }

    @Test
    fun moveByReachesTarget() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10)
        var done = false

        box.moveBy(100, 50, 0.5, Ease.LINEAR)
        game.run(0.25)
        assertTrue(box.x in 40f..60f, "на полпути x=${box.x}")
        game.run(1)

        assertEquals(100f, box.x, 0.5f)
        assertEquals(50f, box.y, 0.5f)
    }

    @Test
    fun fadeOutCallsBackAndFinishesAtZero() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10)
        var done = false

        box.fadeOut(0.3) { done = true }
        game.run(1)

        assertTrue(done)
        assertEquals(0f, box.alpha, 0.01f)
    }

    @Test
    fun destroyedObjectIsRemoved() {
        val game = testGame()
        val box = game.rectangle(0, 0, 10, 10) { tag = "x" }

        box.destroy()

        assertEquals(null, game.find("x"))
        assertEquals(false, box.isAlive)
    }
}
