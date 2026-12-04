package examples.sandbox

import vector2d.*

fun sandbox() = game("Песочница физики", 900, 600) {
    background = Color.hex("141a2b")
    gravity = 900f

    val wall = Color.hex("3e4c70")

    // Пол и стены
    rectangle(0, 290, 900, 20) { color = wall; solid() }
    rectangle(-440, 0, 20, 600) { color = wall; solid() }
    rectangle(440, 0, 20, 600) { color = wall; solid() }

    // Полки и пружинящий бампер
    rectangle(-170, 40, 280, 20) { color = wall; solid() }
    rectangle(190, -60, 280, 20) { color = wall; solid() }
    val bumper = circle(0, 210, 40) {
        color = Color.GREEN
        bounce = 1f
        outline(Color.WHITE, 3)
        solid()
    }

    // Пунктирная линия от бампера к мыши.
    val aim = line(0, 210, 0, 0, 3) {
        color = Color(1f, 1f, 1f, 0.35f)
        dash = 12f
        gap = 8f
        rounded = true
        attachStart(bumper)
    }

    text("Клик — фигура · R — очистить · G — гравитация · T — замедление · F1 — отладка", 0, -280, 16) {
        ui = true
        color = Color(1f, 1f, 1f, 0.7f)
    }
    val counter = text("", -430, 255, 16) {
        ui = true
        anchor = Anchor.TOP_LEFT
    }

    debug.colliders = true
    debug.fps = true
    debug.enabled = false

    val spawned = mutableListOf<GameObject>()

    fun spawn(x: Float, y: Float) {
        val shape: GameObject = if (chance(50)) {
            circle(x, y, random(10, 26))
        } else {
            rectangle(x, y, random(20, 50), random(20, 50))
        }

        shape.color = Color(random(0.4, 1), random(0.4, 1), random(0.4, 1))
        shape.bounce = 0.6f
        shape.friction = 0.3f
        shape.physics()
        spawned.add(shape)

        // Не даём сцене разрастаться бесконечно.
        if (spawned.size > 150) spawned.removeAt(0).destroy()
    }

    onMouseClick { position -> spawn(position.x, position.y) }

    // Зажатая кнопка мыши — непрерывный поток фигур.
    every(0.06) {
        if (mouseDown) spawn(mouse.x, mouse.y)
    }

    onKey(Key.R) {
        spawned.forEach { it.destroy() }
        spawned.clear()
    }

    onKey(Key.G) { gravity = -gravity }
    onKey(Key.T) { timeScale = if (timeScale == 1f) 0.25f else 1f }

    // Красный лазер из угла целится в мышь и останавливается на первом объекте.
    val laser = ray(-400, -250, 0, 1500) { show(Color.RED) }
    onUpdate {
        aim.end = mouse
        laser.aimAt(mouse)
        laser.cast()
    }
    onUpdate { counter.text = "Объектов: ${spawned.size}" }
}
