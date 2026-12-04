package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class DrawLog : Renderer {
    class Box(val center: Vec2, val alpha: Float, val rotation: Float, val size: Vec2)

    val boxes = ArrayList<Box>()

    override fun clear(color: Color) {}
    override fun drawBox(center: Vec2, size: Vec2, rotation: Float, color: Color, filled: Boolean, thickness: Float) {
        boxes.add(Box(center, color.a, rotation, size))
    }
    override fun drawCircle(center: Vec2, radius: Float, color: Color, filled: Boolean, thickness: Float) {}
    override fun drawLine(from: Vec2, to: Vec2, color: Color, thickness: Float, rounded: Boolean) {}
    override fun drawTexture(texture: Texture, center: Vec2, size: Vec2, rotation: Float, alpha: Float) {}
    override fun drawText(text: String, topLeft: Vec2, color: Color, fontSize: Float, align: Float) {}
    override fun measureText(text: String, fontSize: Float) = Vec2(10f, 10f)
}

class GroupTest {

    private fun draw(game: Game): DrawLog {
        game.resize(800, 600)
        return DrawLog().also { game.render(it) }
    }

    @Test
    fun childrenFollowTheGroup() {
        val game = testGame()
        val child = game.rectangle(10, 0)
        val group = game.group(100, 50) { add(child) }

        assertEquals(vec2(110, 50), child.worldPosition)

        group.moveTo(300, 0, 0.1, Ease.LINEAR)
        game.run(0.3)

        assertEquals(vec2(310, 0), child.worldPosition)
        assertEquals(vec2(10, 0), child.position) // собственное положение не менялось
    }

    @Test
    fun rotationAndScaleApplyToChildren() {
        val game = testGame()
        val child = game.rectangle(10, 0)
        game.group(100, 0) {
            rotation = 90f
            scale = 2f
            add(child)
        }

        val world = child.worldPosition

        assertEquals(100f, world.x, 0.01f)
        assertEquals(20f, world.y, 0.01f) // (10, 0) * 2, повернули на 90° по часовой
        assertEquals(90f, child.worldRotation)
        assertEquals(2f, child.worldScale)
    }

    @Test
    fun drawnWithGroupTransformAndThenRestored() {
        val game = testGame()
        val child = game.rectangle(10, 0, 20, 20) { alpha = 0.5f }
        game.group(100, 0) { alpha = 0.5f; add(child) }

        val box = draw(game).boxes.single()

        assertEquals(510f, box.center.x, 0.01f) // центр окна 400 + 100 + 10
        assertEquals(0.25f, box.alpha, 0.001f)
        assertEquals(10f, child.x) // после рисования значения вернулись
        assertEquals(0.5f, child.alpha)
    }

    @Test
    fun invisibleGroupHidesChildren() {
        val game = testGame()
        game.group { add(game.rectangle()); visible = false }

        assertEquals(0, draw(game).boxes.size)
    }

    @Test
    fun childrenAreDrawnByZIndexInsideTheGroup() {
        val game = testGame()
        game.group {
            add(game.rectangle(3, 0) { zIndex = 3 })
            add(game.rectangle(1, 0) { zIndex = 1 })
            add(game.rectangle(2, 0) { zIndex = 2 })
        }

        val xs = draw(game).boxes.map { it.center.x }

        assertEquals(listOf(401f, 402f, 403f), xs)
    }

    @Test
    fun nestedGroupsCombine() {
        val game = testGame()
        val child = game.rectangle(1, 0)
        val inner = game.group(10, 0) { add(child) }
        game.group(100, 0) { scale = 2f; add(inner) }

        assertEquals(122f, child.worldPosition.x, 0.01f) // 100 + (10 + 1) * 2
    }

    @Test
    fun destroyingGroupDestroysChildren() {
        val game = testGame()
        val child = game.rectangle { name = "kid" }
        val group = game.group { add(child) }

        group.destroy()

        assertFalse(child.isAlive)
        assertNull(game.named("kid"))
    }

    @Test
    fun destroyedChildLeavesTheGroup() {
        val game = testGame()
        val child = game.rectangle()
        val group = game.group { add(child) }

        child.destroy()

        assertTrue(group.children.isEmpty())
    }

    @Test
    fun removeKeepsTheChildWhereItWas() {
        val game = testGame()
        val child = game.rectangle(10, 0)
        val group = game.group(100, 0) { add(child) }

        group.remove(child)

        assertEquals(vec2(110, 0), child.position)
        assertNull(child.group)
    }

    @Test
    fun movingToAnotherGroupWorks() {
        val game = testGame()
        val child = game.rectangle()
        val a = game.group { add(child) }
        val b = game.group { add(child) }

        assertTrue(a.children.isEmpty())
        assertEquals(listOf(child), b.children)
    }

    @Test
    fun cyclesAreRejected() {
        val game = testGame()
        val outer = game.group()
        val inner = game.group()
        outer.add(inner)

        assertFailsWith<IllegalArgumentException> { inner.add(outer) }
        assertFailsWith<IllegalArgumentException> { outer.add(outer) }
    }

    @Test
    fun clickHitsTheChildWhereItIsDrawn() {
        val game = testGame()
        var clicks = 0
        game.group(200, 0) {
            add(game.rectangle(0, 0, 50, 50) { onClick { clicks++ } })
        }
        game.resize(800, 600)

        game.mousePressed(vec2(400, 300)) // центр мира: ребёнок тут не нарисован
        assertEquals(0, clicks)

        game.mousePressed(vec2(600, 300)) // 400 + 200: ребёнок тут
        assertEquals(1, clicks)
    }

    @Test
    fun plusOperatorAddsChildren() {
        val game = testGame()
        val group = game.group()
        val box = game.rectangle()

        with(group) { +box }

        assertEquals(listOf(box), group.children)
    }
}
