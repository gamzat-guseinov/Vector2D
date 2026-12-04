package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NameTest {

    @Test
    fun objectIsFoundByName() {
        val game = testGame()
        val hero = game.rectangle(10, 20) { name = "hero" }

        assertTrue(game["hero"] === hero)
        assertTrue(game.named("hero") === hero)
    }

    @Test
    fun nameIsOptional() {
        val game = testGame()
        val anonymous = game.rectangle()

        assertNull(anonymous.name)
        assertNull(game.named("nobody"))
    }

    @Test
    fun missingNameGivesClearMessage() {
        val game = testGame { rectangle { name = "a" }; rectangle { name = "b" } }

        val error = assertFailsWith<NoSuchElementException> { game["hero"] }

        assertTrue("'hero'" in error.message!!)
        assertTrue("a, b" in error.message!!)
    }

    @Test
    fun namesInLoopsAreHandy() {
        val game = testGame {
            for (i in 1..5) rectangle(i * 10, 0) { name = "box$i" }
        }

        assertEquals(30f, game["box3"].x)
        assertEquals(50f, game["box5"].x)
    }

    @Test
    fun takenNameIsRejectedAndFirstOwnerKeepsIt() {
        val game = testGame()
        val first = game.rectangle { name = "boss" }
        val second = game.rectangle { name = "boss" }

        assertTrue(game["boss"] === first)
        assertNull(second.name)
    }

    @Test
    fun renamingFreesTheOldName() {
        val game = testGame()
        val box = game.rectangle { name = "old" }

        box.name = "new"

        assertNull(game.named("old"))
        assertTrue(game["new"] === box)
        game.rectangle { name = "old" } // старое имя снова свободно
        assertTrue(game.named("old") != null)
    }

    @Test
    fun failedRenameKeepsTheOldName() {
        val game = testGame()
        game.rectangle { name = "a" }
        val b = game.rectangle { name = "b" }

        b.name = "a"

        assertEquals("b", b.name)
        assertTrue(game["b"] === b)
    }

    @Test
    fun destroyedObjectReleasesItsName() {
        val game = testGame()
        val box = game.rectangle { name = "temp" }

        box.destroy()

        assertNull(game.named("temp"))
        game.rectangle { name = "temp" }
        assertTrue(game.named("temp") != null)
    }

    @Test
    fun nameSetBeforeAddingIsRegistered() {
        val game = testGame()
        val box = Rectangle().also { it.name = "late" }

        game.add(box)

        assertTrue(game["late"] === box)
    }

    @Test
    fun clearSceneForgetsNames() {
        val game = testGame { rectangle { name = "x" } }

        game.clearScene()

        assertNull(game.named("x"))
    }

    @Test
    fun settingNameToNullRemovesIt() {
        val game = testGame()
        val box = game.rectangle { name = "x" }

        box.name = null

        assertNull(game.named("x"))
    }
}
