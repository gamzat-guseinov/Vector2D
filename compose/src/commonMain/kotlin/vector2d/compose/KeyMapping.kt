package vector2d.compose

import vector2d.Key
import androidx.compose.ui.input.key.Key as ComposeKey

private val letters = listOf(
    ComposeKey.A, ComposeKey.B, ComposeKey.C, ComposeKey.D, ComposeKey.E, ComposeKey.F,
    ComposeKey.G, ComposeKey.H, ComposeKey.I, ComposeKey.J, ComposeKey.K, ComposeKey.L,
    ComposeKey.M, ComposeKey.N, ComposeKey.O, ComposeKey.P, ComposeKey.Q, ComposeKey.R,
    ComposeKey.S, ComposeKey.T, ComposeKey.U, ComposeKey.V, ComposeKey.W, ComposeKey.X,
    ComposeKey.Y, ComposeKey.Z
)

private val digits = listOf(
    ComposeKey.Zero, ComposeKey.One, ComposeKey.Two, ComposeKey.Three, ComposeKey.Four,
    ComposeKey.Five, ComposeKey.Six, ComposeKey.Seven, ComposeKey.Eight, ComposeKey.Nine
)

/** Клавиша Compose -> клавиша движка (или null, если движок её не знает). */
internal fun mapKey(key: ComposeKey): Key? {
    val letter = letters.indexOf(key)
    if (letter >= 0) return Key.valueOf(('A' + letter).toString())

    val digit = digits.indexOf(key)
    if (digit >= 0) return Key.valueOf("N$digit")

    return when (key) {
        ComposeKey.DirectionUp -> Key.UP
        ComposeKey.DirectionDown -> Key.DOWN
        ComposeKey.DirectionLeft -> Key.LEFT
        ComposeKey.DirectionRight -> Key.RIGHT
        ComposeKey.Spacebar -> Key.SPACE
        ComposeKey.Enter -> Key.ENTER
        ComposeKey.Escape -> Key.ESCAPE
        ComposeKey.Tab -> Key.TAB
        ComposeKey.Backspace -> Key.BACKSPACE
        ComposeKey.ShiftLeft, ComposeKey.ShiftRight -> Key.SHIFT
        ComposeKey.CtrlLeft, ComposeKey.CtrlRight -> Key.CTRL
        ComposeKey.F1 -> Key.F1
        else -> null
    }
}
