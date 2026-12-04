package vector2d

/** Одна анимация (твин). Создавать вручную не нужно: см. moveTo, fadeOut, zoomTo. */
class Animation internal constructor(
    val tag: String,
    private val seconds: Float,
    private val ease: Ease,
    private val onDone: (() -> Unit)?,
    private val onProgress: (progress: Float) -> Unit
) {
    private var time = 0f

    var finished = false
        private set

    internal fun update(dt: Float) {
        time += dt
        val t = if (seconds <= 0f) 1f else (time / seconds).coerceIn(0f, 1f)
        onProgress(ease.curve(t))
        if (t >= 1f) finished = true
    }

    internal fun complete() {
        onDone?.invoke()
    }
}

/** Хранит и обновляет анимации. Анимация с тем же тегом заменяет предыдущую. */
internal class Animator {
    private val active = ArrayList<Animation>()

    fun play(animation: Animation) {
        active.removeAll { it.tag == animation.tag }
        active.add(animation)
    }

    fun stop(tag: String? = null) {
        if (tag == null) active.clear() else active.removeAll { it.tag == tag }
    }

    fun update(dt: Float) {
        for (animation in active.toList()) {
            if (animation !in active) continue // её уже остановили или заменили
            animation.update(dt)
            if (animation.finished) {
                active.remove(animation)
                animation.complete() // можно запускать новую анимацию с тем же тегом
            }
        }
    }
}
