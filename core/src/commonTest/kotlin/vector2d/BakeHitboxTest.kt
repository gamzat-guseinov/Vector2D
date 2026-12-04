package vector2d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BakeHitboxTest {

    /** Картинка w x h: круг (диск) радиуса r в центре. */
    private fun disc(w: Int, h: Int, r: Float): ByteArray {
        val a = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val dx = x + 0.5f - w / 2f
            val dy = y + 0.5f - h / 2f
            if (dx * dx + dy * dy <= r * r) a[y * w + x] = 255.toByte()
        }
        return a
    }

    private fun minMax(p: FloatArray, offset: Int): Pair<Float, Float> {
        var lo = Float.MAX_VALUE; var hi = -Float.MAX_VALUE
        for (i in offset until p.size step 2) { lo = minOf(lo, p[i]); hi = maxOf(hi, p[i]) }
        return lo to hi
    }

    @Test
    fun solidSquareBecomesFourCorners() {
        val a = ByteArray(20 * 20) { 255.toByte() }
        val p = assertNotNull(HitboxBaker.bake(a, 20, 20, 1f, 128))
        assertEquals(8, p.size)
        assertEquals(-10f, minMax(p, 0).first, 0.01f)
        assertEquals(10f, minMax(p, 0).second, 0.01f)
    }

    @Test
    fun discGivesRoundPolygonWithinTolerance() {
        val p = assertNotNull(HitboxBaker.bake(disc(64, 64, 25f), 64, 64, 1.5f, 128))
        assertTrue(p.size / 2 in 8..60, "точек: ${p.size / 2}")
        assertEquals(-25f, minMax(p, 0).first, 1.5f)
        assertEquals(25f, minMax(p, 1).second, 1.5f)
    }

    @Test
    fun largerToleranceGivesFewerPoints() {
        val fine = assertNotNull(HitboxBaker.bake(disc(64, 64, 25f), 64, 64, 0.7f, 128))
        val coarse = assertNotNull(HitboxBaker.bake(disc(64, 64, 25f), 64, 64, 4f, 128))
        assertTrue(coarse.size < fine.size, "coarse=${coarse.size} fine=${fine.size}")
    }

    @Test
    fun transparentImageGivesNull() {
        assertNull(HitboxBaker.bake(ByteArray(100), 10, 10, 1f, 128))
    }

    @Test
    fun smallSpecksAreIgnored() {
        val a = ByteArray(40 * 40)
        for (y in 10 until 30) for (x in 10 until 30) a[y * 40 + x] = 255.toByte()
        a[0] = 255.toByte() // пятнышко в углу
        val p = assertNotNull(HitboxBaker.bake(a, 40, 40, 1f, 128))
        assertEquals(-10f, minMax(p, 0).first, 0.01f)
    }

    @Test
    fun lShapeKeepsItsNotch() {
        val a = ByteArray(40 * 40)
        for (y in 0 until 40) for (x in 0 until 20) a[y * 40 + x] = 255.toByte()
        for (y in 20 until 40) for (x in 20 until 40) a[y * 40 + x] = 255.toByte()
        val p = assertNotNull(HitboxBaker.bake(a, 40, 40, 1f, 128))
        assertEquals(12, p.size) // шесть углов буквы Г
    }

    @Test
    fun bakedPolygonWorksAsHitbox() {
        val game = testGame { gravity = 1000f }
        game.rectangle(0, 300, 1000, 40) { solid() }
        val p = assertNotNull(HitboxBaker.bake(disc(64, 64, 25f), 64, 64, 1.5f, 128))
        val ball = game.rectangle(0, 0, 64, 64) { physics(); hitboxPolygon(*p.toTypedArray()) }
        game.run(2)
        assertEquals(280f, ball.y + 25f, 4f)
    }
}
