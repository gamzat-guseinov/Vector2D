package vector2d

/**
 * Картинка. handle — то, что понимает бэкенд рисования
 * (например, ImageBitmap или java.awt.Image). Движок его не трогает.
 */
/**
 * Картинка, загруженная платформой. alpha — прозрачность по байту на пиксель (по строкам, 0 — прозрачный);
 * нужна для запекания хитбокса. Если платформа её не дала, остаётся null.
 */
class Texture(val handle: Any, val width: Int, val height: Int, val alpha: ByteArray? = null)

/**
 * Всё, что умеет рисовать движок. Координаты — в пикселях экрана.
 * Чтобы подключить другую графику, достаточно реализовать этот интерфейс.
 */
interface Renderer {
    fun clear(color: Color)

    fun drawBox(
        center: Vec2,
        size: Vec2,
        rotation: Float,
        color: Color,
        filled: Boolean = true,
        thickness: Float = 1f
    )

    fun drawCircle(
        center: Vec2,
        radius: Float,
        color: Color,
        filled: Boolean = true,
        thickness: Float = 1f
    )

    fun drawLine(
        from: Vec2,
        to: Vec2,
        color: Color,
        thickness: Float = 1f,
        rounded: Boolean = false
    )

    /**
     * Рисует часть картинки: прямоугольник (srcX, srcY, srcW, srcH) в пикселях картинки.
     * Нужна листам спрайтов и GIF. Платформа без этой функции рисует картинку целиком.
     */
    fun drawTexturePart(
        texture: Texture,
        srcX: Int,
        srcY: Int,
        srcW: Int,
        srcH: Int,
        center: Vec2,
        size: Vec2,
        rotation: Float,
        alpha: Float
    ) {
        drawTexture(texture, center, size, rotation, alpha)
    }

    fun drawTexture(
        texture: Texture,
        center: Vec2,
        size: Vec2,
        rotation: Float,
        alpha: Float
    )

    /** align: 0 — строки по левому краю, 0.5 — по центру, 1 — по правому. */
    fun drawText(
        text: String,
        topLeft: Vec2,
        color: Color,
        fontSize: Float,
        align: Float = 0f
    )

    fun measureText(text: String, fontSize: Float): Vec2
}
