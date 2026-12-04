package vector2d.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import vector2d.Assets
import vector2d.Game
import vector2d.Vec2

/**
 * Показывает игру. Одна и та же функция работает на Android, iOS, десктопе и в вебе.
 *
 * assets — как прочитать файл по имени (обычно: { readResourceBytes("composeResources/vector2d.app.resources/files/$it") }).
 * onQuit — что делать при game.quit().
 * Размер окна подхватывается сам. Как поле подгоняется под окно, задаёт game.scaleMode.
 */
@Composable
fun GameView(
    game: Game,
    modifier: Modifier = Modifier.fillMaxSize(),
    assets: suspend (path: String) -> ByteArray = {
        throw IllegalStateException("Не задан загрузчик assets")
    },
    onQuit: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer(cacheSize = 128)
    val focus = remember { FocusRequester() }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var frame by remember { mutableStateOf(0L) }

    // Главный цикл: каждый кадр обновляем игру и просим перерисовать.
    LaunchedEffect(game) {
        Assets.attach(ComposePlatform(game.title, scope, assets, onQuit))
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) game.update((now - last) / 1_000_000_000f)
                last = now
                frame = now
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    // Чёлка и системные панели: игра узнаёт, какие края окна закрыты (только Android и iOS).
    ApplySafeInsets(game)

    val screen = game.screen

    Canvas(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged {
                canvasSize = it
                game.resize(it.width, it.height)
            }
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { event ->
                val key = mapKey(event.key)
                if (key == null) {
                    false
                } else {
                    when (event.type) {
                        KeyEventType.KeyDown -> game.keyDown(key)
                        KeyEventType.KeyUp -> game.keyUp(key)
                    }
                    true
                }
            }
            .pointerInput(game, canvasSize) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        val point = game.screen.toGame(Vec2(change.position.x, change.position.y))
                        when (event.type) {
                            PointerEventType.Press -> game.mousePressed(point)
                            PointerEventType.Release -> game.mouseReleased()
                            PointerEventType.Move -> game.mouseMoved(point)
                        }
                    }
                }
            }
    ) {
        frame // читаем состояние, чтобы Compose перерисовывал каждый кадр
        drawRect(Color.Black)
        withTransform({
            translate(screen.offsetX, screen.offsetY)
            scale(screen.scale, screen.scale, pivot = Offset.Zero)
        }) {
            clipRect(0f, 0f, screen.width, screen.height) {
                game.render(ComposeRenderer(this, measurer, Size(screen.width, screen.height)))
            }
        }
    }
}
