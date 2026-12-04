package mygame

import vector2d.*

/**
 * Шаблон твоей игры. Измени всё, что хочешь: это обычный Kotlin-файл.
 *
 * Запуск без Gradle:  ./run.sh mygame    (Windows: run.bat mygame)
 * Запуск через Gradle: игра уже подключена в App.kt
 */
fun myGame() = game("Моя игра", 900, 600) {
    background = Color.hex("1b2238")
    gravity = 1400f

    // Пол. solid() — неподвижное твёрдое тело.
    rectangle(0, 270, 900, 60) {
        color = Color.hex("3e4c70")
        solid()
    }

    // Игрок. Картинка лежит в app/src/commonMain/composeResources/files/hero.png.
    // Чтобы взять свою, положи файл в ту же папку и поменяй имя.
    val player = sprite("hero.png", 0, 100, 64, 64) {
        physics() // падает и сталкивается
    }

    // Звук из той же папки.
    val jump = sound("jump.wav")

    val hint = text("A / D или стрелки — бег, пробел — прыжок", 0, 0, 18)
    hint.pin(Anchor.TOP_CENTER, 0, 16)

    // Каждый кадр: скорость по горизонтали задаётся кнопками.
    onUpdate { player.vx = axisX * 320 }

    onKey(Key.SPACE) {
        if (player.onGround) {
            player.jump(650)
            jump.play()
        }
    }

    // Камера плавно следует за игроком.
    camera.follow(player)
}
