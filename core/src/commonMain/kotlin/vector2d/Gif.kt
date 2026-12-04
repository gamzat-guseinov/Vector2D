package vector2d

/** Кадры GIF: уже собранные в полные картинки ARGB, и задержки в миллисекундах. */
class GifFrames(val width: Int, val height: Int, val frames: List<IntArray>, val delaysMs: List<Int>)

/** Чтение GIF без библиотек: сжатие LZW, прозрачность, наложение кадров, чересстрочность. */
object GifDecoder {

    /** Возвращает null, если это не GIF или файл повреждён. */
    fun decode(data: ByteArray): GifFrames? = try {
        Reader(data).read()
    } catch (e: IndexOutOfBoundsException) {
        null
    }

    private class Reader(val d: ByteArray) {
        var pos = 0

        fun u8() = d[pos++].toInt() and 0xFF
        fun u16(): Int { val lo = u8(); return lo or (u8() shl 8) }

        fun palette(size: Int): IntArray {
            val p = IntArray(size)
            for (i in 0 until size) {
                val r = u8(); val g = u8(); val b = u8()
                p[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            return p
        }

        fun subBlocks(): ByteArray {
            val out = ArrayList<Byte>()
            while (true) {
                val n = u8()
                if (n == 0) break
                for (i in 0 until n) out.add(d[pos++])
            }
            return out.toByteArray()
        }

        fun read(): GifFrames? {
            if (d.size < 13 || d[0] != 'G'.code.toByte() || d[1] != 'I'.code.toByte() || d[2] != 'F'.code.toByte()) return null
            pos = 6
            val w = u16()
            val h = u16()
            val packed = u8()
            u8(); u8() // цвет фона и пропорции: не нужны, фон делаем прозрачным
            if (w <= 0 || h <= 0) return null
            var global: IntArray? = null
            if (packed and 0x80 != 0) global = palette(1 shl ((packed and 7) + 1))

            val canvas = IntArray(w * h)
            val frames = ArrayList<IntArray>()
            val delays = ArrayList<Int>()
            var delay = 100
            var transparent = -1
            var disposal = 0
            var prevDisposal = 0
            var prevRect = intArrayOf(0, 0, 0, 0)
            var backup: IntArray? = null

            while (pos < d.size) {
                when (u8()) {
                    0x21 -> {
                        val label = u8()
                        if (label == 0xF9) {
                            u8() // размер блока
                            val p = u8()
                            disposal = (p shr 2) and 7
                            delay = u16() * 10
                            val t = u8()
                            transparent = if (p and 1 != 0) t else -1
                            u8() // конец блока
                        } else subBlocks()
                    }
                    0x2C -> {
                        val fx = u16(); val fy = u16(); val fw = u16(); val fh = u16()
                        val ip = u8()
                        val palette = if (ip and 0x80 != 0) palette(1 shl ((ip and 7) + 1)) else global
                        val interlaced = ip and 0x40 != 0
                        val minCode = u8()
                        val compressed = subBlocks()

                        // Что было после предыдущего кадра
                        if (prevDisposal == 2) {
                            for (y in prevRect[1] until minOf(prevRect[1] + prevRect[3], h))
                                for (x in prevRect[0] until minOf(prevRect[0] + prevRect[2], w)) canvas[y * w + x] = 0
                        } else if (prevDisposal == 3 && backup != null) {
                            backup.copyInto(canvas)
                        }
                        if (disposal == 3) backup = canvas.copyOf()

                        val indices = lzw(minCode, compressed, fw * fh)
                        val rows = rowOrder(fh, interlaced)
                        if (palette != null) {
                            for (row in 0 until fh) {
                                val y = fy + rows[row]
                                if (y >= h) continue
                                for (col in 0 until fw) {
                                    val x = fx + col
                                    if (x >= w) continue
                                    val idx = indices[row * fw + col].toInt() and 0xFF
                                    if (idx == transparent || idx >= palette.size) continue
                                    canvas[y * w + x] = palette[idx]
                                }
                            }
                        }
                        frames.add(canvas.copyOf())
                        delays.add(if (delay < 20) 100 else delay) // как в браузерах: 0 и 10 мс считаются 100 мс
                        prevDisposal = disposal
                        prevRect = intArrayOf(fx, fy, fw, fh)
                        // параметры графического блока действуют на один кадр
                        disposal = 0; transparent = -1; delay = 100
                    }
                    0x3B -> break
                    else -> return if (frames.isEmpty()) null else GifFrames(w, h, frames, delays)
                }
            }
            return if (frames.isEmpty()) null else GifFrames(w, h, frames, delays)
        }

        /** Номер строки картинки для каждой записанной строки (чересстрочный порядок или обычный). */
        fun rowOrder(h: Int, interlaced: Boolean): IntArray {
            if (!interlaced) return IntArray(h) { it }
            val out = ArrayList<Int>()
            for ((start, step) in listOf(0 to 8, 4 to 8, 2 to 4, 1 to 2)) {
                var y = start
                while (y < h) { out.add(y); y += step }
            }
            return out.toIntArray()
        }

        fun lzw(minCode: Int, data: ByteArray, pixelCount: Int): ByteArray {
            val clear = 1 shl minCode
            val eoi = clear + 1
            val prefix = IntArray(4096)
            val suffix = ByteArray(4096)
            val stack = ByteArray(4097)
            val out = ByteArray(pixelCount)
            for (i in 0 until clear) suffix[i] = i.toByte()
            var codeSize = minCode + 1
            var codeMask = (1 shl codeSize) - 1
            var avail = clear + 2
            var old = -1
            var first = 0
            var bits = 0
            var datum = 0
            var p = 0
            var outPos = 0
            while (outPos < pixelCount) {
                while (bits < codeSize) {
                    if (p >= data.size) return out
                    datum = datum or ((data[p++].toInt() and 0xFF) shl bits)
                    bits += 8
                }
                var code = datum and codeMask
                datum = datum ushr codeSize
                bits -= codeSize
                if (code == clear) {
                    codeSize = minCode + 1
                    codeMask = (1 shl codeSize) - 1
                    avail = clear + 2
                    old = -1
                    continue
                }
                if (code == eoi) break
                if (old == -1) {
                    if (code >= clear) return out
                    out[outPos++] = suffix[code]
                    old = code
                    first = code
                    continue
                }
                val inCode = code
                var sp = 0
                if (code >= avail) {
                    stack[sp++] = first.toByte()
                    code = old
                }
                while (code >= clear) {
                    stack[sp++] = suffix[code]
                    code = prefix[code]
                }
                first = suffix[code].toInt() and 0xFF
                stack[sp++] = first.toByte()
                if (avail < 4096) {
                    prefix[avail] = old
                    suffix[avail] = first.toByte()
                    avail++
                    if (avail and codeMask == 0 && avail < 4096) {
                        codeSize++
                        codeMask = (1 shl codeSize) - 1
                    }
                }
                old = inCode
                while (sp > 0 && outPos < pixelCount) out[outPos++] = stack[--sp]
            }
            return out
        }
    }
}
