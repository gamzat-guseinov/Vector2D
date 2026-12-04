package vector2d

import kotlin.math.max

/**
 * Таймер. Создаётся через after(...) и every(...), ими же и управляется:
 *
 *     val bomb = after(3) { explode() }
 *     bomb.pause()          // остановить
 *     bomb.resume()         // продолжить
 *     bomb.restart()        // начать отсчёт заново (работает и после срабатывания)
 *     bomb.cancel()         // отменить совсем
 *
 * Таймеры замирают вместе с игрой на паузе и идут медленнее при game.timeScale < 1.
 */
class Timer internal constructor(
    seconds: Float,
    private val repeat: Boolean,
    private val times: Int,
    private val action: () -> Unit
) {
    /** Сколько секунд между срабатываниями. */
    val interval: Float = max(seconds, 0.001f)

    /** Сколько раз таймер уже сработал. */
    var runs = 0
        private set

    /** Таймер закончил работу или был отменён. */
    var finished = false
        private set

    /** Стоит ли таймер на паузе. */
    var isPaused = false
        private set

    /** true — таймер идёт по настоящему времени, даже когда игра замедлена (timeScale). */
    var ignoreTimeScale = false

    private var time = 0f
    private var owner: GameObject? = null
    private val finishHandlers = ArrayList<() -> Unit>()
    internal var game: Game? = null

    /** Сколько секунд осталось до следующего срабатывания. */
    val timeLeft: Float get() = interval - time

    /** Какая часть текущего интервала прошла: от 0 до 1. Удобно для полосок перезарядки. */
    val progress: Float get() = (time / interval).coerceIn(0f, 1f)

    fun pause() {
        isPaused = true
    }

    fun resume() {
        isPaused = false
    }

    /** Отменяет таймер. Действие больше не выполнится. */
    fun cancel() {
        finished = true
    }

    /** Начинает отсчёт заново. Если таймер уже закончил работу, он запускается снова. */
    fun restart() {
        time = 0f
        runs = 0
        isPaused = false
        if (finished) {
            finished = false
            game?.reschedule(this)
        }
    }

    /** Таймер исчезнет вместе с объектом: не нужно отменять его вручную. */
    fun attachTo(obj: GameObject): Timer {
        owner = obj
        return this
    }

    /** Вызывается, когда таймер отработал все повторы (для after — после единственного срабатывания). */
    fun onFinish(action: () -> Unit): Timer {
        finishHandlers.add(action)
        return this
    }

    internal fun update(dt: Float) {
        if (finished || isPaused) return
        if (owner?.isAlive == false) {
            finished = true
            return
        }
        time += dt

        while (!finished && time >= interval) {
            time -= interval
            runs += 1
            val last = !repeat || (times > 0 && runs >= times)
            if (last) finished = true

            action()

            // Если в действии вызвали restart(), таймер снова жив и «последним» не был.
            if (last && finished) finishHandlers.toList().forEach { it() }
        }
    }
}
