package vector2d

import kotlin.math.exp
import kotlin.math.max

/** Переводит координаты мира в координаты экрана и обратно. */
class Viewport(var width: Float, var height: Float, var origin: Anchor = Anchor.CENTER) {

    /** Где на экране находится точка (0, 0) мира при камере в (0, 0). */
    val originPoint: Vec2
        get() = Vec2(width * origin.offsetX, height * origin.offsetY)

    fun toScreen(world: Vec2, camera: Camera): Vec2 =
        originPoint + (world - camera.viewPosition) * camera.zoom

    fun toWorld(screen: Vec2, camera: Camera): Vec2 =
        camera.viewPosition + (screen - originPoint) / camera.zoom
}

class Camera {
    var x = 0f
    var y = 0f
    var zoom = 1f

    var position: Vec2
        get() = Vec2(x, y)
        set(value) {
            x = value.x
            y = value.y
        }

    private var target: GameObject? = null
    private var followSpeed = 0f
    private val animator = Animator()

    private var shakePower = 0f
    private var shakeLeft = 0f
    private var shakeTotal = 0f
    private var shakeOffset = Vec2()

    /** Позиция камеры с учётом тряски. */
    internal val viewPosition: Vec2 get() = position + shakeOffset

    /** Камера плавно едет за объектом. speed — "резкость": 0 = прилипнуть мгновенно. */
    fun follow(target: GameObject, speed: Number = 6) {
        this.target = target
        followSpeed = speed.toFloat()
    }

    fun stopFollowing() {
        target = null
    }

    fun lookAt(x: Number, y: Number) {
        position = vec2(x, y)
    }

    fun moveTo(x: Number, y: Number, seconds: Number = 0.5, ease: Ease = Ease.SMOOTH) {
        val from = position
        val to = vec2(x, y)
        animator.play(Animation("move", seconds.toFloat(), ease, null) { t ->
            position = Vec2(lerp(from.x, to.x, t), lerp(from.y, to.y, t))
        })
    }

    fun zoomTo(targetZoom: Number, seconds: Number = 0.5, ease: Ease = Ease.SMOOTH) {
        val from = zoom
        val to = targetZoom.toFloat()
        animator.play(Animation("zoom", seconds.toFloat(), ease, null) { t ->
            zoom = lerp(from, to, t)
        })
    }

    /** Тряска камеры: camera.shake(10, 0.3) */
    fun shake(power: Number = 10, seconds: Number = 0.3) {
        shakePower = power.toFloat()
        shakeTotal = seconds.toFloat()
        shakeLeft = shakeTotal
    }

    internal fun update(dt: Float) {
        animator.update(dt)

        target?.let { t ->
            val goal = t.center
            position = if (followSpeed <= 0f) {
                goal
            } else {
                position + (goal - position) * (1f - exp(-followSpeed * dt))
            }
        }

        if (shakeLeft > 0f && shakeTotal > 0f) {
            shakeLeft = max(0f, shakeLeft - dt)
            val strength = shakePower * (shakeLeft / shakeTotal)
            shakeOffset = Vec2(random(-1, 1) * strength, random(-1, 1) * strength)
        } else {
            shakeOffset = Vec2()
        }
    }
}
