package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TimerTest {

    @Test
    fun pausedTimerWaitsAndResumes() {
        val game = testGame()
        var fired = 0
        val timer = game.after(1) { fired++ }

        game.run(0.5)
        timer.pause()
        game.run(2)
        assertEquals(0, fired)
        assertTrue(timer.isPaused)

        timer.resume()
        game.run(0.6)
        assertEquals(1, fired)
    }

    @Test
    fun restartRunsAFinishedTimerAgain() {
        val game = testGame()
        var fired = 0
        val timer = game.after(0.5) { fired++ }

        game.run(1)
        assertEquals(1, fired)
        assertTrue(timer.finished)

        timer.restart()
        game.run(1)
        assertEquals(2, fired)
    }

    @Test
    fun restartResetsTheCountdown() {
        val game = testGame()
        var fired = 0
        val timer = game.after(1) { fired++ }

        game.run(0.8)
        timer.restart()
        game.run(0.8)
        assertEquals(0, fired)

        game.run(0.4)
        assertEquals(1, fired)
    }

    @Test
    fun progressAndTimeLeftAreReported() {
        val game = testGame()
        val timer = game.after(2) { }

        game.run(0.5)

        assertEquals(0.25f, timer.progress, 0.02f)
        assertEquals(1.5f, timer.timeLeft, 0.05f)
    }

    @Test
    fun onFinishFiresAfterTheLastRepeat() {
        val game = testGame()
        var ticks = 0
        var finishedAt = -1
        game.every(0.1, times = 3) { ticks++ }.onFinish { finishedAt = ticks }

        game.run(1)

        assertEquals(3, ticks)
        assertEquals(3, finishedAt)
    }

    @Test
    fun onFinishFiresForAfterToo() {
        val game = testGame()
        var done = false
        game.after(0.2) { }.onFinish { done = true }

        game.run(0.5)

        assertTrue(done)
    }

    @Test
    fun cancelledTimerNeverCallsOnFinish() {
        val game = testGame()
        var done = false
        game.after(0.2) { }.onFinish { done = true }.cancel()

        game.run(1)

        assertFalse(done)
    }

    @Test
    fun timerDiesWithItsObject() {
        val game = testGame()
        val box = game.rectangle()
        var fired = 0
        game.every(0.1) { fired++ }.attachTo(box)

        game.run(0.35)
        box.destroy()
        val before = fired
        game.run(1)

        assertEquals(before, fired)
    }

    @Test
    fun timeScaleSlowsTimersAndObjects() {
        val game = testGame { timeScale = 0.5f }
        var fired = false
        game.after(1) { fired = true }

        game.run(1)
        assertFalse(fired)

        game.run(1.2)
        assertTrue(fired)
    }

    @Test
    fun ignoreTimeScaleKeepsRealTime() {
        val game = testGame { timeScale = 0f }
        var slow = false
        var real = false
        game.after(0.5) { slow = true }
        game.after(0.5) { real = true }.also { it.ignoreTimeScale = true }

        game.run(1)

        assertFalse(slow)
        assertTrue(real)
    }

    @Test
    fun restartInsideTheActionKeepsItRunning() {
        val game = testGame()
        var fired = 0
        lateinit var timer: Timer
        timer = game.after(0.2) {
            fired++
            if (fired < 3) timer.restart()
        }

        game.run(2)

        assertEquals(3, fired)
    }
}
