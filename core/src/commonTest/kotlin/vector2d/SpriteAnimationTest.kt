@file:OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)

package vector2d

import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val GIF_COLORS = "R0lGODlhBAAEAIEAAP8AAAAAAAAAAAAAACH/C05FVFNDQVBFMi4wAwEAAAAh+QQICgAAACwAAAAABAAEAAAICQABCBxIsCCAgAAh+QQIFAAAACwAAAAABAAEAIEA/wAAAAAAAAAAAAAICQABCBxIsCCAgAAh+QQIHgAAACwAAAAABAAEAIEAAP8AAAAAAAAAAAAICQABCBxIsCCAgAA7"
private const val GIF_SQUARE = "R0lGODlhGAAIAIEAAP///wAAAAAAAAAAACH/C05FVFNDQVBFMi4wAwEAAAAh+QQACgAAACwAAAAAGAAIAAAIIgADCBxIsKDBgwgTDgTAEIBChQ0dPkQYcSLFhhYzatyoMCAAIfkEAQoAAgAsAAACAAoABACB////AAAAAAAAAAAACBgAAwgMIEAAgIMABhI0iFBhQYQJBz5EGBAAIfkEAQoAAgAsBgACAAoABACB////AAAAAAAAAAAACBgAAwgMIEAAgIMABhI0iFBhQYQJBz5EGBAAIfkEAQoAAgAsDAACAAoABACB////AAAAAAAAAAAACBgAAwgMIEAAgIMABhI0iFBhQYQJBz5EGBAAOw=="

/** Платформа для тестов: отдаёт заранее заданные файлы и картинки, ничего не рисует. */
private class FakePlatform(
    val files: Map<String, ByteArray> = emptyMap(),
    val images: Map<String, Texture> = emptyMap()
) : Platform {
    override val name = "test"
    override fun log(message: String) {}
    override fun readBytes(path: String, onResult: (ByteArray?) -> Unit) = onResult(files[path])
    override fun loadImage(path: String, onResult: (Texture?) -> Unit) = onResult(images[path])
    override fun decodeImage(bytes: ByteArray, onResult: (Texture?) -> Unit) {
        // Читаем размер из заголовка PNG (IHDR): байты 16..23
        fun int(at: Int) = ((bytes[at].toInt() and 0xFF) shl 24) or ((bytes[at + 1].toInt() and 0xFF) shl 16) or
            ((bytes[at + 2].toInt() and 0xFF) shl 8) or (bytes[at + 3].toInt() and 0xFF)
        onResult(Texture(bytes, int(16), int(20)))
    }
    override fun loadSound(path: String, onResult: (SoundPlayer?) -> Unit) = onResult(null)
    override fun saveFile(name: String, data: ByteArray) = true
    override fun loadFile(name: String): ByteArray? = null
    override fun quit() {}
}

private class PartLog : Renderer {
    var part: IntArray? = null
    var whole = 0
    override fun clear(color: Color) {}
    override fun drawBox(center: Vec2, size: Vec2, rotation: Float, color: Color, filled: Boolean, thickness: Float) {}
    override fun drawCircle(center: Vec2, radius: Float, color: Color, filled: Boolean, thickness: Float) {}
    override fun drawLine(from: Vec2, to: Vec2, color: Color, thickness: Float, rounded: Boolean) {}
    override fun drawTexture(texture: Texture, center: Vec2, size: Vec2, rotation: Float, alpha: Float) { whole++ }
    override fun drawTexturePart(texture: Texture, srcX: Int, srcY: Int, srcW: Int, srcH: Int, center: Vec2, size: Vec2, rotation: Float, alpha: Float) {
        part = intArrayOf(srcX, srcY, srcW, srcH)
    }
    override fun drawText(text: String, topLeft: Vec2, color: Color, fontSize: Float, align: Float) {}
    override fun measureText(text: String, fontSize: Float) = Vec2(10f, 10f)
}

class SpriteAnimationTest {

    private fun sheetGame(path: String, w: Int = 128, h: Int = 64): Game {
        Assets.attach(FakePlatform(images = mapOf(path to Texture(Any(), w, h, ByteArray(w * h) { 255.toByte() }))))
        return testGame()
    }

    private fun shownPart(game: Game): IntArray {
        game.resize(800, 600)
        val log = PartLog()
        game.render(log)
        return assertNotNull(log.part, "кадр рисуется частью картинки")
    }

    @Test
    fun sheetCutsFramesAndSizesTheSprite() {
        val game = sheetGame("t_sheet1.png")
        val s = game.sprite("t_sheet1.png") { sheet(32, 32) }
        assertEquals(8, s.frameCount) // 4 колонки x 2 строки
        assertEquals(32f, s.width)
        assertEquals(32f, s.height)
    }

    @Test
    fun framesAreNumberedLeftToRightTopToBottom() {
        val game = sheetGame("t_sheet2.png")
        val s = game.sprite("t_sheet2.png") { sheet(32, 32); frame = 5 }
        assertEquals(listOf(32, 32, 32, 32).toList(), shownPart(game).toList())
    }

    @Test
    fun marginAndSpacingShiftFrames() {
        // 2 отступа по 4 и промежуток 2: кадры 30x30 начинаются с x = 4 и x = 36
        val game = sheetGame("t_sheet3.png", 74, 38)
        val s = game.sprite("t_sheet3.png") { sheet(30, 30, margin = 4, spacing = 2); frame = 1 }
        assertEquals(2, s.frameCount)
        assertEquals(listOf(36, 4, 30, 30), shownPart(game).toList())
    }

    @Test
    fun cropCutsInsideEachFrame() {
        val game = sheetGame("t_sheet4.png")
        val s = game.sprite("t_sheet4.png") { sheet(32, 32); crop(8, 4, 16, 20); frame = 1 }
        assertEquals(16f, s.width)
        assertEquals(20f, s.height)
        assertEquals(listOf(32 + 8, 4, 16, 20), shownPart(game).toList())
    }

    @Test
    fun cropWorksOnPlainImageToo() {
        val game = sheetGame("t_plain.png")
        game.sprite("t_plain.png") { crop(10, 10, 50, 40) }
        assertEquals(listOf(10, 10, 50, 40), shownPart(game).toList())
    }

    @Test
    fun animationAdvancesByTimeAndLoops() {
        val game = sheetGame("t_anim.png")
        val s = game.sprite("t_anim.png") {
            sheet(32, 32)
            animation("run", 2..4, fps = 10)
            play("run")
        }
        assertEquals(2, s.frame)
        game.run(0.11)
        assertEquals(3, s.frame)
        game.run(0.2)
        assertEquals(2, s.frame) // 3 кадра по 0.1 с: после 0.31 с снова первый
    }

    @Test
    fun nonLoopingAnimationStopsAndCallsBack() {
        val game = sheetGame("t_anim2.png")
        var done = 0
        val s = game.sprite("t_anim2.png") {
            sheet(32, 32)
            animation("hit", listOf(0, 1, 2), fps = 10, loop = false)
            play("hit", onFinish = { done++ })
        }
        game.run(1)
        assertEquals(2, s.frame)
        assertEquals(1, done)
        assertTrue(!s.isPlaying)
    }

    @Test
    fun playingTheSameAnimationDoesNotRestartIt() {
        val game = sheetGame("t_anim3.png")
        val s = game.sprite("t_anim3.png") {
            sheet(32, 32)
            animation("run", 0..3, fps = 10)
            play("run")
        }
        game.run(0.25)
        val before = s.frame
        s.play("run")
        assertEquals(before, s.frame)
    }

    @Test
    fun speedMultiplierWorks() {
        val game = sheetGame("t_anim4.png")
        val s = game.sprite("t_anim4.png") {
            sheet(32, 32)
            animation("run", 0..7, fps = 10)
            animationSpeed = 2f
            play("run")
        }
        game.run(0.25)
        assertEquals(5, s.frame) // при двойной скорости за 0.25 с прошло 5 кадров
    }

    @Test
    fun unknownAnimationGivesClearError() {
        val game = sheetGame("t_anim5.png")
        val s = game.sprite("t_anim5.png") { sheet(32, 32) }
        assertFailsWith<IllegalStateException> { s.play("nope") }
    }

    @Test
    fun gifPlaysItselfWithItsOwnDelays() {
        Assets.attach(FakePlatform(files = mapOf("t_colors.gif" to Base64.decode(GIF_COLORS))))
        val game = testGame()
        val s = game.sprite("t_colors.gif")
        assertEquals(3, s.frameCount)
        assertEquals(4f, s.width)
        assertEquals(0, s.frame)
        game.run(0.15)
        assertEquals(1, s.frame) // первый кадр 0.1 с
        game.run(0.25)
        assertEquals(2, s.frame) // второй кадр 0.2 с
    }

    @Test
    fun gifFramesAreDecodedCorrectly() {
        val gif = assertNotNull(GifDecoder.decode(Base64.decode(GIF_COLORS)))
        assertEquals(listOf(100, 200, 300), gif.delaysMs)
        assertEquals(0xFFFF0000.toInt(), gif.frames[0][0])
        assertEquals(0xFF00FF00.toInt(), gif.frames[1][5])
        assertEquals(0xFF0000FF.toInt(), gif.frames[2][15])
    }

    @Test
    fun optimizedGifKeepsMovingSquare() {
        val gif = assertNotNull(GifDecoder.decode(Base64.decode(GIF_SQUARE)))
        assertEquals(4, gif.frames.size)
        for (k in 0 until 4) {
            val f = gif.frames[k]
            assertEquals(0xFFFFFFFF.toInt(), f[3 * 24 + k * 6 + 1], "квадрат в кадре $k")
            if (k > 0) assertEquals(0xFF000000.toInt(), f[3 * 24 + (k - 1) * 6 + 1], "прошлое место очищено в кадре $k")
        }
    }

    @Test
    fun gifCanBeCropped() {
        Assets.attach(FakePlatform(files = mapOf("t_colors2.gif" to Base64.decode(GIF_COLORS))))
        val game = testGame()
        val s = game.sprite("t_colors2.gif") { crop(1, 1, 2, 2) }
        assertEquals(2f, s.width)
        assertEquals(listOf(1, 1, 2, 2), shownPart(game).toList())
    }

    @Test
    fun notAGifGivesNull() {
        assertEquals(null, GifDecoder.decode(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14)))
    }

    @Test
    fun pngWriterProducesValidHeader() {
        val png = PngWriter.encode(IntArray(6) { 0xFF112233.toInt() }, 3, 2)
        assertEquals(0x89, png[0].toInt() and 0xFF)
        assertEquals('P'.code, png[1].toInt())
        assertEquals(3, png[19].toInt())
        assertEquals(2, png[23].toInt())
    }
}
