package vector2d

/** Игра без окна для тестов: шаг по 1/60 секунды. */
fun testGame(setup: Game.() -> Unit = {}): Game = game("test", 800, 600, setup)

/** Проматывает игру на указанное число секунд. */
fun Game.run(seconds: Number) {
    val frames = (seconds.toFloat() * 60f).toInt()
    repeat(frames) { update(1f / 60f) }
}
