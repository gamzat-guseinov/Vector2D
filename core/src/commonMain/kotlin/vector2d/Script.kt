package vector2d

/**
 * Сценарий анимации: шаги идут один за другим. Создаётся через obj.animate { ... }.
 *
 *     hero.animate {
 *         moveTo(200, 0, 1.0, Ease.BACK_OUT)     // дойти
 *         wait(0.5)                              // постоять
 *         parallel {                             // одновременно:
 *             scaleTo(2)                         //   вырасти
 *             fadeOut(1)                         //   и исчезнуть
 *         }
 *         call { hero.destroy() }                // выполнить действие
 *     }
 *
 * Остановить сценарий: obj.stopAnimations().
 */
class AnimationScript internal constructor(private val obj: GameObject) {

    private val steps = ArrayList<(() -> Unit) -> Unit>()

    /** Шаг получает функцию «следующий» и должен вызвать её, когда закончит. */
    private fun step(start: (next: () -> Unit) -> Unit) {
        steps.add(start)
    }

    fun moveTo(x: Number, y: Number, seconds: Number = 0.5, ease: Ease = Ease.SMOOTH) =
        step { next -> obj.moveTo(x, y, seconds, ease, next) }

    fun moveBy(dx: Number, dy: Number, seconds: Number = 0.5, ease: Ease = Ease.SMOOTH) =
        step { next -> obj.moveBy(dx, dy, seconds, ease, next) }

    fun moveAlongCurve(
        points: List<Vec2>,
        seconds: Number = 1.0,
        ease: Ease = Ease.SMOOTH
    ) = step { next -> obj.moveAlongCurve(points, seconds, ease, next) }

    fun fadeTo(target: Number, seconds: Number = 0.5, ease: Ease = Ease.LINEAR) =
        step { next -> obj.fadeTo(target, seconds, ease, next) }

    fun fadeIn(seconds: Number = 0.5) = fadeTo(1, seconds)

    fun fadeOut(seconds: Number = 0.5) = fadeTo(0, seconds)

    fun rotateTo(degrees: Number, seconds: Number = 0.5, ease: Ease = Ease.SMOOTH) =
        step { next -> obj.rotateTo(degrees, seconds, ease, next) }

    fun rotateBy(degrees: Number, seconds: Number = 0.5, ease: Ease = Ease.SMOOTH) =
        step { next -> obj.rotateBy(degrees, seconds, ease, next) }

    fun scaleTo(target: Number, seconds: Number = 0.3, ease: Ease = Ease.SMOOTH) =
        step { next -> obj.scaleTo(target, seconds, ease, next) }

    fun resizeTo(width: Number, height: Number, seconds: Number = 0.3, ease: Ease = Ease.SMOOTH) =
        step { next -> obj.resizeTo(width, height, seconds, ease, next) }

    fun colorTo(target: Color, seconds: Number = 0.3, ease: Ease = Ease.LINEAR) =
        step { next -> obj.colorTo(target, seconds, ease, next) }

    /** Пауза между шагами. */
    fun wait(seconds: Number) =
        step { next -> obj.tween(0, 1, seconds, Ease.LINEAR, "wait", next) { } }

    /** Выполнить действие и сразу перейти дальше. */
    fun call(action: () -> Unit) = step { next ->
        action()
        next()
    }

    /** Все шаги внутри запускаются одновременно, дальше идём, когда закончится самый долгий. */
    fun parallel(block: AnimationScript.() -> Unit) {
        val inner = AnimationScript(obj).apply(block)
        step { next ->
            var left = inner.steps.size
            if (left == 0) next()
            for (start in inner.steps) start {
                left -= 1
                if (left == 0) next()
            }
        }
    }

    /** Цепочка шагов как один шаг. Нужна внутри parallel, чтобы одна дорожка состояла из нескольких шагов. */
    fun sequence(block: AnimationScript.() -> Unit) {
        val inner = AnimationScript(obj).apply(block)
        step { next -> inner.runFrom(0, next) }
    }

    /** Повторить шаги внутри указанное число раз. */
    fun repeat(times: Int, block: AnimationScript.() -> Unit) {
        val inner = AnimationScript(obj).apply(block)
        step { next ->
            var done = 0
            fun again() {
                if (done >= times) {
                    next()
                } else {
                    done += 1
                    inner.runFrom(0, ::again)
                }
            }
            again()
        }
    }

    /**
     * Повторять шаги бесконечно (пока не вызван stopAnimations или объект не удалён).
     * Внутри должен быть хотя бы один шаг с ненулевой длительностью.
     */
    fun forever(block: AnimationScript.() -> Unit) {
        val inner = AnimationScript(obj).apply(block)
        step { _ ->
            fun again() = inner.runFrom(0, ::again)
            again()
        }
    }

    internal fun runFrom(index: Int, onDone: () -> Unit) {
        if (index >= steps.size) {
            onDone()
            return
        }
        steps[index] { runFrom(index + 1, onDone) }
    }
}

/** Запускает сценарий: obj.animate { moveTo(100, 0); wait(1); fadeOut() } */
fun GameObject.animate(onDone: () -> Unit = {}, build: AnimationScript.() -> Unit) {
    AnimationScript(this).apply(build).runFrom(0, onDone)
}
