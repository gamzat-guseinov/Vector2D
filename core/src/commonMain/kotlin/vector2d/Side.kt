package vector2d

/** Сторона объекта. Используется, например, в solidFrom(Side.TOP). Угол в градусах: 0 вправо, 90 вниз. */
enum class Side(val angle: Float) {
    TOP(-90f),
    BOTTOM(90f),
    LEFT(180f),
    RIGHT(0f)
}
