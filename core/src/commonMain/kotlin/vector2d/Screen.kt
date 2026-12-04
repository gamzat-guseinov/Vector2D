package vector2d

import kotlin.math.max
import kotlin.math.min

/** Как игровое поле подгоняется под окно. */
enum class ScaleMode {
    /** Поле целиком, пропорции сохраняются, по краям чёрные поля. */
    FIT,

    /** Окно целиком заполнено игрой: по краям виден больше мир. Интерфейс держится у краёв. */
    EXPAND
}

/**
 * Размер окна и то, как игровое поле в него вписано.
 * Единицы: «пиксели игры» — те же, в которых заданы размеры объектов.
 */
class Screen internal constructor(val designWidth: Float, val designHeight: Float) {

    var mode = ScaleMode.FIT
        internal set

    /** Во сколько раз игровой пиксель больше настоящего. */
    var scale = 1f
        private set

    /** Отступ поля от левого и верхнего края окна (настоящие пиксели). */
    var offsetX = 0f
        private set
    var offsetY = 0f
        private set

    /** Размер видимой области в игровых пикселях. */
    var width = designWidth
        private set
    var height = designHeight
        private set

    /** Безопасная зона: сколько с каждой стороны закрыто чёлкой и системными панелями. */
    var safeLeft = 0f
        private set
    var safeTop = 0f
        private set
    var safeRight = 0f
        private set
    var safeBottom = 0f
        private set

    /** Размер окна в настоящих пикселях. */
    var pixelWidth = designWidth
        private set
    var pixelHeight = designHeight
        private set

    private var insets = FloatArray(4)

    internal fun resize(pixelWidth: Float, pixelHeight: Float) {
        if (pixelWidth <= 0f || pixelHeight <= 0f) return
        this.pixelWidth = pixelWidth
        this.pixelHeight = pixelHeight
        scale = min(pixelWidth / designWidth, pixelHeight / designHeight)

        if (mode == ScaleMode.FIT) {
            width = designWidth
            height = designHeight
            offsetX = (pixelWidth - designWidth * scale) / 2f
            offsetY = (pixelHeight - designHeight * scale) / 2f
        } else {
            width = pixelWidth / scale
            height = pixelHeight / scale
            offsetX = 0f
            offsetY = 0f
        }
        updateSafeArea()
    }

    /** Вызывает платформа: закрытые края окна в настоящих пикселях. */
    internal fun setInsets(left: Float, top: Float, right: Float, bottom: Float) {
        insets = floatArrayOf(left, top, right, bottom)
        updateSafeArea()
    }

    private fun updateSafeArea() {
        // Если чёрные поля уже шире закрытой зоны, ничего отступать не нужно.
        safeLeft = max(0f, insets[0] - offsetX) / scale
        safeTop = max(0f, insets[1] - offsetY) / scale
        safeRight = max(0f, insets[2] - offsetX) / scale
        safeBottom = max(0f, insets[3] - offsetY) / scale
    }

    /** Точка окна (в пикселях) -> точка игрового поля. */
    fun toGame(point: Vec2) = Vec2((point.x - offsetX) / scale, (point.y - offsetY) / scale)
}
