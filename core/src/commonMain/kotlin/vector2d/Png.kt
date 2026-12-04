package vector2d

/**
 * Минимальный писатель PNG без сжатия. Нужен, чтобы превратить кадры GIF в одну картинку
 * и отдать её платформе обычным способом: так одинаково работает на всех системах.
 */
object PngWriter {

    private val crcTable = IntArray(256) { n ->
        var c = n
        repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }
        c
    }

    private fun crc(data: ByteArray, from: Int, to: Int): Int {
        var c = -1
        for (i in from until to) c = crcTable[(c xor data[i].toInt()) and 0xFF] xor (c ushr 8)
        return c.inv()
    }

    private class Out {
        var buf = ByteArray(1024)
        var size = 0
        fun byte(v: Int) {
            if (size == buf.size) buf = buf.copyOf(buf.size * 2)
            buf[size++] = v.toByte()
        }
        fun int(v: Int) { byte(v ushr 24); byte(v ushr 16); byte(v ushr 8); byte(v) }
        fun bytes(b: ByteArray, from: Int = 0, to: Int = b.size) { for (i in from until to) byte(b[i].toInt()) }
    }

    private fun chunk(out: Out, type: String, data: ByteArray) {
        out.int(data.size)
        val body = ByteArray(4 + data.size)
        for (i in 0 until 4) body[i] = type[i].code.toByte()
        data.copyInto(body, 4)
        out.bytes(body)
        out.int(crc(body, 0, body.size))
    }

    /** Кодирует пиксели ARGB (по строкам) в PNG с прозрачностью. */
    fun encode(argb: IntArray, w: Int, h: Int): ByteArray {
        require(argb.size >= w * h && w > 0 && h > 0) { "[Vector2D] PngWriter: неверный размер картинки" }
        val raw = ByteArray((1 + w * 4) * h)
        var p = 0
        for (y in 0 until h) {
            raw[p++] = 0 // фильтр «нет»
            for (x in 0 until w) {
                val c = argb[y * w + x]
                raw[p++] = (c ushr 16).toByte()
                raw[p++] = (c ushr 8).toByte()
                raw[p++] = c.toByte()
                raw[p++] = (c ushr 24).toByte()
            }
        }
        // zlib-поток из несжатых блоков
        val z = Out()
        z.byte(0x78); z.byte(0x01)
        var pos = 0
        while (pos < raw.size) {
            val n = minOf(65535, raw.size - pos)
            z.byte(if (pos + n >= raw.size) 1 else 0)
            z.byte(n); z.byte(n ushr 8)
            z.byte(n.inv()); z.byte(n.inv() ushr 8)
            z.bytes(raw, pos, pos + n)
            pos += n
        }
        var a = 1
        var b = 0
        for (v in raw) { a = (a + (v.toInt() and 0xFF)) % 65521; b = (b + a) % 65521 }
        z.int((b shl 16) or a)

        val out = Out()
        out.bytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        val ihdr = Out()
        ihdr.int(w); ihdr.int(h); ihdr.byte(8); ihdr.byte(6); ihdr.byte(0); ihdr.byte(0); ihdr.byte(0)
        chunk(out, "IHDR", ihdr.buf.copyOf(ihdr.size))
        chunk(out, "IDAT", z.buf.copyOf(z.size))
        chunk(out, "IEND", ByteArray(0))
        return out.buf.copyOf(out.size)
    }
}
