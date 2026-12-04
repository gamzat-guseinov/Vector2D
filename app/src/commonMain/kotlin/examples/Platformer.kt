package examples.platformer

import vector2d.*

fun platformer() = game("Платформер", 900, 600) {
    background = Color.hex("182034")
    gravity = 1700f
    scaleMode = ScaleMode.EXPAND // игра занимает всё окно, интерфейс держится у краёв

    debug.colliders = true
    debug.fps = true
    debug.enabled = false // F1 — показать коллайдеры

    val jumpSound = sound("jump.wav")
    val coinSound = sound("coin.wav")

    // ----- Уровень -----
    val stone = Color.hex("3e4c70")

    fun platform(x: Number, y: Number, width: Number, height: Number = 24) =
        rectangle(x, y, width, height) {
            color = stone
            solid()
        }

    platform(600, 270, 2400, 60)   // земля
    platform(-620, 0, 40, 1000)    // левая стена
    platform(1820, 0, 40, 1000)    // правая стена

    platform(300, 150, 180)
    platform(560, 70, 180)
    platform(850, -10, 160)
    platform(1150, 80, 200)
    platform(1450, 0, 160)

    // Батут: отбрасывает сильнее, чем падаешь.
    rectangle(1000, 228, 80, 24) {
        color = Color.GREEN
        bounce = 1.1f
        solid()
    }

    // Тяжёлые ящики, которые можно толкать.
    for (x in listOf(700, 760)) {
        rectangle(x, 205, 50, 50) {
            color = Color.ORANGE
            mass = 3f
            friction = 0.6f
            physics()
        }
    }

    // Монеты: trigger() — касаемся, но не отталкиваемся.
    var total = 0
    fun coin(x: Number, y: Number) {
        total += 1
        circle(x, y, 11) {
            color = Color.YELLOW
            tag = "coin"
            trigger()
        }
    }
    coin(300, 110); coin(560, 30); coin(850, -50); coin(1150, 40); coin(1450, -40)
    coin(100, 200); coin(1300, 210); coin(1650, 200)

    // ----- Игрок -----
    val player = rectangle(0, 200, 36, 54) {
        color = Color.hex("4da3ff")
        friction = 0f // не липнуть к стенам
        physics()
    }

    camera.follow(player, 6)

    // ----- Интерфейс -----
    var collected = 0
    val hud = text("Монеты: 0 / $total", 0, 0, 22) {
        pin(Anchor.TOP_LEFT, 20, 16)
    }
    text("A D / ← → — бег   Пробел / W — прыжок   F1 — отладка", 0, 0, 16) {
        pin(Anchor.BOTTOM_CENTER, 0, 12)
        color = Color(1f, 1f, 1f, 0.6f)
    }

    // ----- Управление -----
    onUpdate {
        player.vx = axisX * 320

        if (player.y > 700) { // упал в пропасть
            player.setPosition(0, 200)
            player.setVelocity(0, 0)
        }
    }

    onKey(Key.SPACE, Key.W, Key.UP) {
        if (player.onGround) {
            player.jump(720)
            jumpSound.play()
        }
    }

    player.onCollide { other ->
        if (other.tag == "coin") {
            other.destroy()
            coinSound.play()
            collected += 1
            hud.text = "Монеты: $collected / $total"
            camera.shake(3, 0.1)

            if (collected == total) {
                text("Победа!", 0, -40, 64) {
                    ui = true
                    color = Color.YELLOW
                    zIndex = 100
                }
            }
        }
    }
}
