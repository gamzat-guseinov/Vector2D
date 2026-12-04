package examples.clicker

import vector2d.*
import kotlin.math.pow

class Upgrade(
    val name: String,
    val description: String,
    private val baseCost: Double,
    private val growth: Double,
    val effect: Double
) {
    var level = 0

    val cost: Double get() = baseCost * growth.pow(level)
}

/** Округление без String.format, чтобы код работал на всех платформах. */
private fun round(value: Double, k: Int) = (value * k).toInt() / k.toDouble()

fun format(value: Double): String = when {
    value >= 1_000_000.0 -> "${round(value / 1_000_000.0, 100)}M"
    value >= 1_000.0 -> "${round(value / 1_000.0, 10)}K"
    else -> value.toInt().toString()
}

fun clicker() = game("Vector2D Clicker", 900, 650) {
    background = Color.hex("121729")

    var coins = 0.0
    var clickPower = 1.0
    var income = 0.0
    var critChance = 0.0

    val clickUpgrade = Upgrade("Сила клика", "+1 монета за клик", 15.0, 1.55, 1.0)
    val autoUpgrade = Upgrade("Автодобыча", "+1 монета в секунду", 50.0, 1.7, 1.0)
    val critUpgrade = Upgrade(
        "Критический клик", "+5% шанс получить x10", 120.0, 1.8, 5.0
    )

    // ----- Интерфейс -----
    text("VECTOR2D CLICKER", 0, -270, 30)
    val coinsLabel = text("", 0, -215, 28) { color = Color.YELLOW }
    val incomeLabel = text("", 0, -175, 18) { color = Color.hex("b3e5ff") }
    val powerLabel = text("", -220, 210, 18)

    val coin = circle(-220, 40, 130) {
        color = Color.hex("ffc83d")
        zIndex = 10
    }
    text("КЛИК!", -220, 40, 34) {
        color = Color.hex("5a3a00")
        zIndex = 20
    }

    // ----- Магазин -----
    fun shopItem(
        upgrade: Upgrade,
        y: Int,
        onBuy: () -> Unit
    ): Button = button("", 190, y, 420, 84) {
        fontSize = 16f
        onClick {
            if (coins >= upgrade.cost) {
                coins -= upgrade.cost
                upgrade.level += 1
                onBuy()
                pulse()
            }
        }
    }

    val shop = listOf(
        clickUpgrade to shopItem(clickUpgrade, -150) { clickPower += clickUpgrade.effect },
        autoUpgrade to shopItem(autoUpgrade, -50) { income += autoUpgrade.effect },
        critUpgrade to shopItem(critUpgrade, 50) { critChance += critUpgrade.effect }
    )

    button("СБРОСИТЬ ПРОГРЕСС", 190, 170, 420, 50) {
        color = Color.hex("7a2e2e")
        onClick {
            coins = 0.0
            clickPower = 1.0
            income = 0.0
            critChance = 0.0
            for ((upgrade, _) in shop) upgrade.level = 0
        }
    }

    // ----- Клик по монете -----
    coin.onClick {
        val critical = chance(critChance)
        val earned = if (critical) clickPower * 10 else clickPower
        coins += earned

        coin.pulse(0.1, 0.12)

        // Всплывающая цифра: поднимается вверх и исчезает.
        val size = if (critical) 34 else 24
        val popup = text("+" + format(earned), mouse.x, mouse.y - 20f, size) {
            color = if (critical) Color.ORANGE else Color.YELLOW
            zIndex = 50
        }
        popup.moveBy(0, -70, 0.8, Ease.OUT)
        popup.fadeOut(0.8) { popup.destroy() }
    }

    // ----- Каждый кадр -----
    onUpdate { dt ->
        coins += income * dt

        coinsLabel.text = "Монеты: ${format(coins)}"
        incomeLabel.text = "Доход: ${format(income)} / сек   Крит: ${critChance.toInt()}%"
        powerLabel.text = "Сила клика: ${format(clickPower)}"

        coin.color = if (coin.isHovered) Color.hex("ffd966") else Color.hex("ffc83d")

        for ((upgrade, button) in shop) {
            val affordable = coins >= upgrade.cost
            button.label = "${upgrade.name} · ур. ${upgrade.level}\n" +
                    "${upgrade.description}\nЦена: ${format(upgrade.cost)}"
            button.color = if (affordable) Color.hex("2f7d4f") else Color.hex("2a3350")
            button.textColor = if (affordable) Color.WHITE else Color.hex("9aa3bd")
        }
    }
}
