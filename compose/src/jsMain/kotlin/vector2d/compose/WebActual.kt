@file:OptIn(ExperimentalEncodingApi::class)

package vector2d.compose

import androidx.compose.runtime.Composable
import vector2d.Game

import kotlinx.browser.localStorage
import org.khronos.webgl.Int8Array
import vector2d.SoundPlayer
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

private val audioContext: dynamic by lazy {
    js("new (window.AudioContext || window.webkitAudioContext)()")
}

private class WebSound(private val decoded: dynamic) : SoundPlayer {
    private val sources = ArrayList<dynamic>()

    override fun play(volume: Float, loop: Boolean) {
        val ctx = audioContext
        if (ctx.state == "suspended") ctx.resume() // браузер разрешает звук после клика
        val source = ctx.createBufferSource()
        source.buffer = decoded
        source.loop = loop
        val gain = ctx.createGain()
        gain.gain.value = volume
        source.connect(gain)
        gain.connect(ctx.destination)
        source.start(0)
        sources.add(source)
    }

    override fun stop() {
        for (source in sources) {
            try {
                source.stop()
            } catch (e: Throwable) {
                // уже остановлен
            }
        }
        sources.clear()
    }
}

/** Звук в браузере: wav, ogg, mp3 и другие форматы, которые умеет браузер. */
internal actual fun decodeSound(bytes: ByteArray, onResult: (SoundPlayer?) -> Unit) {
    val copy = bytes.unsafeCast<Int8Array>().buffer.slice(0)
    audioContext.decodeAudioData(
        copy,
        { decoded: dynamic -> onResult(WebSound(decoded)) },
        { _: dynamic -> onResult(null) }
    )
}

private fun key(game: String, name: String) = "vector2d/$game/$name"

internal actual fun writeUserFile(game: String, name: String, data: ByteArray): Boolean = try {
    localStorage.setItem(key(game, name), Base64.encode(data))
    true
} catch (e: Throwable) {
    false
}

internal actual fun readUserFile(game: String, name: String): ByteArray? = try {
    localStorage.getItem(key(game, name))?.let { Base64.decode(it) }
} catch (e: Throwable) {
    null
}

internal actual fun platformName() = "Web"

@Composable
internal actual fun ApplySafeInsets(game: Game) {
    // Безопасных отступов на этой платформе нет.
}

internal actual fun platformAssetFallback(path: String): ByteArray? = null
