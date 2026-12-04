package vector2d.compose

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import vector2d.Renderer
import vector2d.Texture
import vector2d.Vec2
import androidx.compose.ui.graphics.Color as ComposeColor
import vector2d.Color as GameColor

/** Рисует сцену средствами Compose. Работает на Android, iOS, десктопе и в вебе. */
internal class ComposeRenderer(
    private val scope: DrawScope,
    private val measurer: TextMeasurer,
    private val screen: Size
) : Renderer {

    private fun GameColor.toCompose() = ComposeColor(
        r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), a.coerceIn(0f, 1f)
    )

    private fun Vec2.toOffset() = Offset(x, y)

    override fun clear(color: GameColor) {
        scope.drawRect(color.toCompose(), size = screen)
    }

    override fun drawBox(
        center: Vec2,
        size: Vec2,
        rotation: Float,
        color: GameColor,
        filled: Boolean,
        thickness: Float
    ) {
        val style = if (filled) Fill else Stroke(thickness)
        val topLeft = Offset(center.x - size.x / 2f, center.y - size.y / 2f)
        if (rotation == 0f) {
            scope.drawRect(
                color = color.toCompose(),
                topLeft = topLeft,
                size = Size(size.x, size.y),
                style = style
            )
            return
        }
        scope.rotate(rotation, pivot = center.toOffset()) {
            drawRect(
                color = color.toCompose(),
                topLeft = topLeft,
                size = Size(size.x, size.y),
                style = style
            )
        }
    }

    override fun drawCircle(
        center: Vec2,
        radius: Float,
        color: GameColor,
        filled: Boolean,
        thickness: Float
    ) {
        scope.drawCircle(
            color = color.toCompose(),
            radius = radius,
            center = center.toOffset(),
            style = if (filled) Fill else Stroke(thickness)
        )
    }

    override fun drawLine(
        from: Vec2,
        to: Vec2,
        color: GameColor,
        thickness: Float,
        rounded: Boolean
    ) {
        val cap = if (rounded) StrokeCap.Round else StrokeCap.Butt
        scope.drawLine(color.toCompose(), from.toOffset(), to.toOffset(), thickness, cap)
    }

    override fun drawTexture(
        texture: Texture,
        center: Vec2,
        size: Vec2,
        rotation: Float,
        alpha: Float
    ) {
        val image = texture.handle as ImageBitmap
        val topLeft = IntOffset(
            (center.x - size.x / 2f).toInt(),
            (center.y - size.y / 2f).toInt()
        )
        scope.rotate(rotation, pivot = center.toOffset()) {
            drawImage(
                image = image,
                srcSize = IntSize(image.width, image.height),
                dstOffset = topLeft,
                dstSize = IntSize(size.x.toInt(), size.y.toInt()),
                alpha = alpha.coerceIn(0f, 1f)
            )
        }
    }

    override fun drawTexturePart(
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
        val image = texture.handle as ImageBitmap
        val topLeft = IntOffset(
            (center.x - size.x / 2f).toInt(),
            (center.y - size.y / 2f).toInt()
        )
        scope.rotate(rotation, pivot = center.toOffset()) {
            drawImage(
                image = image,
                srcOffset = IntOffset(srcX, srcY),
                srcSize = IntSize(srcW, srcH),
                dstOffset = topLeft,
                dstSize = IntSize(size.x.toInt(), size.y.toInt()),
                alpha = alpha.coerceIn(0f, 1f)
            )
        }
    }

    private fun styleOf(fontSize: Float, color: ComposeColor, align: Float): TextStyle {
        val textAlign = when {
            align >= 1f -> TextAlign.End
            align > 0f -> TextAlign.Center
            else -> TextAlign.Start
        }
        return TextStyle(
            color = color,
            fontSize = with(scope) { fontSize.toSp() },
            textAlign = textAlign
        )
    }

    override fun drawText(
        text: String,
        topLeft: Vec2,
        color: GameColor,
        fontSize: Float,
        align: Float
    ) {
        // Один замер на текст: результат берётся из кеша измерителя (см. GameView).
        val layout = measurer.measure(text, styleOf(fontSize, color.toCompose(), align))
        scope.drawText(layout, topLeft = topLeft.toOffset())
    }

    override fun measureText(text: String, fontSize: Float): Vec2 {
        val size = measurer.measure(text, styleOf(fontSize, ComposeColor.White, 0f)).size
        return Vec2(size.width.toFloat(), size.height.toFloat())
    }
}
