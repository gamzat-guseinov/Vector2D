package vector2d

/**
 * Звук. Получить: sound("jump.wav"). Грузится в фоне,
 * поэтому play() можно вызывать сразу: звук заиграет, как только загрузится.
 */
class Sound internal constructor(val path: String) {

    /** Громкость по умолчанию, 0…1. */
    var volume = 1f

    var isLoaded = false
        private set

    private var player: SoundPlayer? = null
    private var finished = false
    private var queuedPlay: (() -> Unit)? = null
    private val waiting = ArrayList<() -> Unit>()

    /** Играть звук. loop = true — по кругу (для музыки). */
    fun play(volume: Number? = null, loop: Boolean = false) {
        val v = (volume ?: this.volume).toFloat()
        val p = player
        if (p != null) {
            p.play(v, loop)
        } else if (!finished) {
            queuedPlay = { player?.play(v, loop) }
        }
    }

    /** Останавливает звук (и все его копии). */
    fun stop() {
        queuedPlay = null
        player?.stop()
    }

    internal fun loaded(newPlayer: SoundPlayer?) {
        player = newPlayer
        isLoaded = newPlayer != null
        finished = true
        queuedPlay?.invoke()
        queuedPlay = null
        for (action in waiting.toList()) action()
        waiting.clear()
    }

    internal fun whenFinished(action: () -> Unit) {
        if (finished) action() else waiting.add(action)
    }
}
