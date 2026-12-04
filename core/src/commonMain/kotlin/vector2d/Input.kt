package vector2d

enum class Key {
    SPACE, ENTER, ESCAPE, TAB, SHIFT, CTRL, BACKSPACE,
    UP, DOWN, LEFT, RIGHT,
    F1,
    A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S, T, U, V, W, X, Y, Z,
    N0, N1, N2, N3, N4, N5, N6, N7, N8, N9
}

internal class Input {
    private val down = HashSet<Key>()

    /** Положение мыши в координатах экрана. */
    var mouse = Vec2()
    var mouseDown = false

    fun isDown(key: Key) = key in down

    /** true, если клавиша только что нажата (а не повторяется при удержании). */
    fun press(key: Key) = down.add(key)

    fun release(key: Key) = down.remove(key)

    fun clear() {
        down.clear()
        mouseDown = false
    }
}
