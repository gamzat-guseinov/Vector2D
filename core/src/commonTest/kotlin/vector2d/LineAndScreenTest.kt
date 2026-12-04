package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LineAndScreenTest {

    @Test
    fun lineHasLengthAndCanBeClicked() {
        val line = testGame().line(0, 0, 100, 0, 4)

        assertEquals(100f, line.length, 0.01f)
        assertTrue(line.contains(vec2(50, 2)))
        assertFalse(line.contains(vec2(50, 40)))
    }

    @Test
    fun lineFollowsAttachedObjects() {
        val game = testGame()
        val target = game.circle(300, 300, 20)
        val line = game.line(0, 0, 10, 0)

        line.attachEnd(target)
        assertEquals(vec2(300, 300), line.end)

        line.detach()
        target.x = 0f
        assertEquals(vec2(300, 300), line.end)
    }

    @Test
    fun movingTheLineMovesBothEnds() {
        val line = testGame().line(0, 0, 100, 0)

        line.position = vec2(10, 10)

        assertEquals(vec2(110, 10), line.end)
    }

    @Test
    fun fitModeKeepsFieldAndAddsBars() {
        val game = testGame()

        game.resize(1600, 600)

        assertEquals(1f, game.screen.scale, 0.001f)
        assertEquals(400f, game.screen.offsetX, 0.001f)
        assertEquals(800f, game.screen.width)
        assertEquals(vec2(0, 0), game.screen.toGame(vec2(400, 0)))
    }

    @Test
    fun expandModeFillsTheWindow() {
        val game = testGame { scaleMode = ScaleMode.EXPAND }

        game.resize(1600, 600)

        assertEquals(1600f, game.screen.width, 0.01f)
        assertEquals(0f, game.screen.offsetX)
    }

    @Test
    fun pinnedObjectStaysAtTheCorner() {
        val game = testGame { scaleMode = ScaleMode.EXPAND }
        val label = game.text("Счёт") { pin(Anchor.TOP_LEFT, 20, 10) }

        game.resize(1600, 600)
        game.update(0.016f)

        // начало мира в центре окна: левый верхний угол = (-800 + 20, -300 + 10)
        assertEquals(-780f, label.x, 0.01f)
        assertEquals(-290f, label.y, 0.01f)
    }

    @Test
    fun safeAreaShiftsPinnedObjects() {
        val game = testGame { scaleMode = ScaleMode.EXPAND }
        val label = game.text("Счёт") { pin(Anchor.TOP_LEFT, 0, 0) }

        game.resize(800, 600)
        game.setInsets(50, 0, 0, 0)
        game.update(0.016f)

        assertEquals(50f, game.screen.safeLeft, 0.01f)
        assertEquals(-350f, label.x, 0.01f)
    }
}
