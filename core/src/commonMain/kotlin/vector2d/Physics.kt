package vector2d

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.max
import kotlin.math.min
import org.jbox2d.callbacks.ContactFilter
import org.jbox2d.callbacks.ContactImpulse
import org.jbox2d.callbacks.ContactListener
import org.jbox2d.collision.Manifold
import org.jbox2d.collision.WorldManifold
import org.jbox2d.collision.shapes.CircleShape
import org.jbox2d.collision.shapes.MassData
import org.jbox2d.collision.shapes.PolygonShape
import org.jbox2d.dynamics.BodyDef
import org.jbox2d.dynamics.BodyType
import org.jbox2d.dynamics.Fixture
import org.jbox2d.dynamics.FixtureDef
import org.jbox2d.dynamics.World
import org.jbox2d.dynamics.contacts.Contact
import org.jbox2d.common.Vec2 as B2Vec
import org.jbox2d.dynamics.Body as B2Body

/** Сколько пикселей в одном метре Box2D. Box2D лучше всего считает тела размером 0.1 - 10 м. */
internal const val PIXELS_PER_METER = 50f

/**
 * Физика игры. Внутри работает Box2D (исходники лежат в пакете org.jbox2d),
 * а снаружи всё по-прежнему просто: физику объекту включают вызовами physics(), solid(), trigger().
 *
 * Как это устроено: для каждого объекта с физикой создаётся тело Box2D. Перед шагом мы переносим
 * в тело то, что игрок изменил руками (положение, скорость, хитбокс), после шага забираем
 * новые положение и скорость обратно в объект. Box2D считает в метрах, поэтому пиксели переводим
 * (PIXELS_PER_METER пикселей = 1 метр).
 */
class PhysicsWorld {

    /** Ускорение свободного падения (пикселей в секунду за секунду). */
    var gravity = 1000f

    /** Сопротивление воздуха для всех тел сразу (прибавляется к drag каждого объекта). */
    var airDrag = 0f

    /** Мир Box2D. Нужен тем, кто хочет вызвать Box2D напрямую (например, для соединений). */
    val box2d = World(B2Vec(0f, gravity / PIXELS_PER_METER))

    /** Неподвижное «тело мира»: к нему крепятся соединения, у которых вторым телом указан мир. */
    internal val ground: B2Body by lazy { box2d.createBody(BodyDef(type = BodyType.STATIC)) }

    private val links = HashMap<GameObject, Link>()
    private val alive = HashSet<GameObject>()
    private val started = ArrayList<Pair<GameObject, GameObject>>()
    private val manifold = WorldManifold()

    // Особые трение и упругость для пар слоёв. Ключ хранится в обоих порядках, поэтому пара симметрична.
    private class Surface(val friction: Float?, val bounce: Float?)
    private val surfaces = HashMap<Pair<Any, Any>, Surface>()

    internal fun setSurface(layerA: Any, layerB: Any, friction: Float?, bounce: Float?) {
        val s = Surface(friction, bounce)
        surfaces[Pair(layerA, layerB)] = s
        surfaces[Pair(layerB, layerA)] = s
    }

    internal fun clearSurfaces() = surfaces.clear()

    init {
        box2d.setContactFilter(object : ContactFilter() {
            override fun shouldCollide(fixtureA: Fixture, fixtureB: Fixture): Boolean {
                val a = fixtureA.m_body?.userData as? GameObject ?: return false
                val b = fixtureB.m_body?.userData as? GameObject ?: return false
                return a.canCollideWith(b)
            }
        })
        box2d.setContactListener(object : ContactListener {
            override fun beginContact(contact: Contact) {
                if (passesThrough(contact)) return
                val a = contact.m_fixtureA?.m_body?.userData as? GameObject ?: return
                val b = contact.m_fixtureB?.m_body?.userData as? GameObject ?: return
                started.add(Pair(a, b))
            }
            override fun endContact(contact: Contact) {}
            override fun preSolve(contact: Contact, oldManifold: Manifold) {
                // Односторонние платформы: с «мягкой» стороны контакт отключаем.
                if (passesThrough(contact)) {
                    contact.isEnabled = false
                    return
                }
                if (surfaces.isNotEmpty()) {
                    val a = contact.m_fixtureA?.m_body?.userData as? GameObject ?: return
                    val b = contact.m_fixtureB?.m_body?.userData as? GameObject ?: return
                    val s = surfaces[Pair(a.layer, b.layer)] ?: return
                    if (s.friction != null) contact.m_friction = s.friction
                    if (s.bounce != null) contact.m_restitution = s.bounce
                }
            }
            override fun postSolve(contact: Contact, impulse: ContactImpulse) {}
        })
    }

    /** Нужно ли игнорировать касание из-за односторонней твёрдости одного из объектов. */
    private fun passesThrough(contact: Contact): Boolean {
        val bodyA = contact.m_fixtureA?.m_body ?: return false
        val bodyB = contact.m_fixtureB?.m_body ?: return false
        val a = bodyA.userData as? GameObject ?: return false
        val b = bodyB.userData as? GameObject ?: return false
        if (!a.directional && !b.directional) return false
        contact.getWorldManifold(manifold)
        val n = manifold.normal
        // Нормаль идёт от A к B.
        if (a.directional && softSide(a, bodyB, n.x, n.y)) return true
        if (b.directional && softSide(b, bodyA, -n.x, -n.y)) return true
        return false
    }

    /** true, если другое тело подошло к платформе с «мягкой» стороны или уходит сквозь неё. */
    private fun softSide(platform: GameObject, other: B2Body, nx: Float, ny: Float): Boolean {
        val angle = (platform.solidAngle + platform.hitRotation) * DEG_TO_RAD
        val dx = cos(angle)
        val dy = sin(angle)
        // Нормаль от платформы к телу должна смотреть в твёрдый сектор.
        val facing = nx * dx + ny * dy
        if (facing < cos(platform.solidArc / 2f * DEG_TO_RAD)) return true
        // Тело поднимается сквозь платформу (движется по направлению твёрдой стороны): не мешаем.
        val v = other.linearVelocity
        return v.x * dx + v.y * dy > LEAVING_SPEED
    }

    /** Тело Box2D объекта (создаётся сразу, если ещё нет). Нужно соединениям. */
    internal fun bodyOf(obj: GameObject): B2Body? {
        if (!obj.isAlive || obj.body == Body.NONE || !obj.collidable) return null
        val link = links.getOrPut(obj) { newLink(obj) }
        refresh(obj, link)
        return link.body
    }

    internal fun hasBody(obj: GameObject): Boolean = links.containsKey(obj)

    /** Связь объекта игры с телом Box2D и то, что мы запомнили о нём с прошлого шага. */
    private class Link(val body: B2Body) {
        var signature = 0
        var lastX = Float.NaN
        var lastY = Float.NaN
        var lastVx = 0f
        var lastVy = 0f
        // Положение центра картинки относительно (x, y) и смещение хитбокса от центра картинки.
        var anchorX = 0f
        var anchorY = 0f
        var offsetX = 0f
        var offsetY = 0f
        var lastRotation = 0f
        var lastSpin = 0f
    }

    internal fun step(objects: List<GameObject>, dt: Float) {
        if (dt <= 0f) return

        syncToBox2d(objects)
        box2d.gravity.set(0f, gravity / PIXELS_PER_METER)

        val steps = max(1, ceil(dt / MAX_STEP).toInt()).coerceAtMost(MAX_SUBSTEPS)
        val h = dt / steps
        started.clear()
        repeat(steps) {
            applyForces()
            box2d.step(h, VELOCITY_ITERATIONS, POSITION_ITERATIONS)
        }
        clearForces()

        syncFromBox2d()

        // События после расчёта: обработчики могут спокойно удалять объекты.
        if (started.isNotEmpty()) {
            val events = started.toList()
            started.clear()
            for ((a, b) in events) {
                if (a.isAlive) a.fireCollide(b)
                if (b.isAlive) b.fireCollide(a)
            }
        }
    }

    // Box2D обнуляет силы после каждого подшага, поэтому сила кадра прикладывается заново на каждом подшаге.
    private fun applyForces() {
        for ((obj, link) in links) {
            if (obj.body != Body.DYNAMIC) continue
            if (obj.forceX != 0f || obj.forceY != 0f) {
                link.body.applyForceToCenter(B2Vec(obj.forceX / PIXELS_PER_METER, obj.forceY / PIXELS_PER_METER))
            }
            if (obj.torqueValue != 0f) link.body.applyTorque(obj.torqueValue / (PIXELS_PER_METER * PIXELS_PER_METER))
        }
    }

    private fun clearForces() {
        for (obj in links.keys) {
            obj.forceX = 0f
            obj.forceY = 0f
            obj.torqueValue = 0f
        }
    }

    // ---------- Объекты игры -> Box2D ----------

    private fun syncToBox2d(objects: List<GameObject>) {
        alive.clear()
        for (obj in objects) {
            if (!obj.isAlive || obj.body == Body.NONE || !obj.collidable) continue
            alive.add(obj)
            val link = links.getOrPut(obj) { newLink(obj) }
            refresh(obj, link)
        }
        if (links.size > alive.size) {
            val gone = links.keys.filter { it !in alive }
            for (obj in gone) {
                box2d.destroyBody(links.getValue(obj).body)
                links.remove(obj)
                obj.onGround = false
            }
        }
        for (obj in alive) obj.onGround = false
    }

    private fun newLink(obj: GameObject): Link {
        val def = BodyDef(type = BodyType.STATIC, fixedRotation = true)
        val body = box2d.createBody(def)
        body.userData = obj
        return Link(body)
    }

    private fun refresh(obj: GameObject, link: Link) {
        val body = link.body

        // Форма и свойства. Пересоздаём фикстуру, только когда что-то из них изменилось.
        val signature = signatureOf(obj)
        if (signature != link.signature) {
            link.signature = signature
            rebuildFixture(obj, body)
            link.lastX = Float.NaN // положение пересчитаем ниже
        }
        body.gravityScale = obj.gravityScale
        body.m_linearDamping = obj.drag + airDrag
        body.m_angularDamping = obj.angularDrag

        link.anchorX = obj.centerX - obj.x
        link.anchorY = obj.centerY - obj.y
        link.offsetX = obj.hitOffsetX
        link.offsetY = obj.hitOffsetY

        // Игрок передвинул или повернул объект руками (телепорт): переносим тело на новое место.
        val turnedByHand = (obj.rotates || obj.body == Body.STATIC) && obj.rotation != link.lastRotation
        if (obj.x != link.lastX || obj.y != link.lastY || turnedByHand) {
            body.setTransformRadians(B2Vec(obj.hitCx / PIXELS_PER_METER, obj.hitCy / PIXELS_PER_METER), obj.hitRotation * DEG_TO_RAD)
            body.isAwake = true
        }
        if (obj.rotates && obj.angularVelocity != link.lastSpin) {
            body.angularVelocity = obj.angularVelocity * DEG_TO_RAD
            body.isAwake = true
        }
        // Удары применяем один раз, силы ниже на каждом подшаге.
        if (obj.body == Body.DYNAMIC) {
            if (obj.impulseX != 0f || obj.impulseY != 0f) {
                body.applyLinearImpulse(
                    B2Vec(obj.impulseX / PIXELS_PER_METER, obj.impulseY / PIXELS_PER_METER), body.worldCenter, true
                )
                obj.impulseX = 0f
                obj.impulseY = 0f
            }
            if (obj.spinImpulse != 0f) {
                body.applyAngularImpulse(obj.spinImpulse / (PIXELS_PER_METER * PIXELS_PER_METER))
                obj.spinImpulse = 0f
            }
        }
        // Игрок задал скорость руками.
        if (obj.body == Body.DYNAMIC) {
            if (obj.vx != link.lastVx || obj.vy != link.lastVy) {
                body.linearVelocity = B2Vec(obj.vx / PIXELS_PER_METER, obj.vy / PIXELS_PER_METER)
                body.isAwake = true
            }
        }
    }

    private fun signatureOf(obj: GameObject): Int {
        var s = obj.body.ordinal
        s = s * 31 + obj.hitW.hashCode()
        s = s * 31 + obj.hitH.hashCode()
        s = s * 31 + (if (obj.hitRound) 1 else 0)
        s = s * 31 + (if (obj.isTrigger) 1 else 0)
        s = s * 31 + obj.massValue.hashCode()
        s = s * 31 + obj.friction.hashCode()
        s = s * 31 + obj.bounce.hashCode()
        s = s * 31 + (if (obj.rotates) 1 else 0)
        for (poly in obj.hitPolygons) s = s * 31 + poly.contentHashCode()
        for (c in obj.hitCircles) s = s * 31 + c.contentHashCode()
        s = s * 31 + (if (obj.massCenterSet) obj.massCenterX.hashCode() * 17 + obj.massCenterY.hashCode() else 0)
        return s
    }

    private fun rebuildFixture(obj: GameObject, body: B2Body) {
        var f = body.m_fixtureList
        while (f != null) {
            val next = f.m_next
            body.destroyFixture(f)
            f = next
        }
        body.type = if (obj.body == Body.DYNAMIC) BodyType.DYNAMIC else BodyType.STATIC
        body.isFixedRotation = !obj.rotates

        val w = obj.hitW / PIXELS_PER_METER
        val h = obj.hitH / PIXELS_PER_METER
        if (obj.hasParts) {
            val areaM2 = obj.hitArea / (PIXELS_PER_METER * PIXELS_PER_METER)
            val density = if (obj.body == Body.DYNAMIC) obj.massValue / max(areaM2, 1e-4f) else 0f
            for (c in obj.hitCircles) {
                val circle = CircleShape()
                circle.radius = c[2] / PIXELS_PER_METER
                circle.p.set((c[0] - obj.hitOffsetX) / PIXELS_PER_METER, (c[1] - obj.hitOffsetY) / PIXELS_PER_METER)
                body.createFixture(
                    FixtureDef(
                        shape = circle, friction = obj.friction, restitution = obj.bounce,
                        density = density, isSensor = obj.isTrigger
                    )
                )
            }
            for (poly in obj.hitPolygons) {
                for (part in HitboxPolygons.convexParts(poly, 8)) {
                    val shape = PolygonShape()
                    val verts = Array(part.size / 2) {
                        B2Vec(
                            (part[it * 2] - obj.hitOffsetX) / PIXELS_PER_METER,
                            (part[it * 2 + 1] - obj.hitOffsetY) / PIXELS_PER_METER
                        )
                    }
                    shape.set(verts, verts.size)
                    body.createFixture(
                        FixtureDef(
                            shape = shape, friction = obj.friction, restitution = obj.bounce,
                            density = density, isSensor = obj.isTrigger
                        )
                    )
                }
            }
            applyMassCenter(obj, body)
            return
        }
        val shape: org.jbox2d.collision.shapes.Shape
        val areaM2: Float
        if (obj.hitRound) {
            val circle = CircleShape()
            circle.radius = w / 2f
            shape = circle
            areaM2 = 3.1415927f * circle.radius * circle.radius
        } else {
            val box = PolygonShape()
            box.setAsBox(max(w / 2f, MIN_HALF), max(h / 2f, MIN_HALF))
            shape = box
            areaM2 = w * h
        }
        val density = if (obj.body == Body.DYNAMIC) obj.massValue / max(areaM2, 1e-4f) else 0f
        body.createFixture(
            FixtureDef(
                shape = shape,
                friction = obj.friction,
                restitution = obj.bounce,
                density = density,
                isSensor = obj.isTrigger
            )
        )
        applyMassCenter(obj, body)
    }

    private fun applyMassCenter(obj: GameObject, body: B2Body) {
        if (obj.massCenterSet && obj.body == Body.DYNAMIC && body.m_mass > 0f) {
            val data = MassData()
            body.getMassData(data)
            val oldSq = data.center.x * data.center.x + data.center.y * data.center.y
            val cx = obj.massCenterX / PIXELS_PER_METER
            val cy = obj.massCenterY / PIXELS_PER_METER
            data.I = data.I - data.mass * oldSq + data.mass * (cx * cx + cy * cy)
            data.center.set(cx, cy)
            body.setMassData(data)
        }
    }

    // ---------- Box2D -> объекты игры ----------

    private fun syncFromBox2d() {
        for ((obj, link) in links) {
            val body = link.body
            if (obj.body == Body.DYNAMIC) {
                val p = body.position
                var cx = p.x * PIXELS_PER_METER
                var cy = p.y * PIXELS_PER_METER
                if (obj.rotates) {
                    val a = body.angleRadians
                    obj.rotation = a / DEG_TO_RAD
                    obj.angularVelocity = body.angularVelocity / DEG_TO_RAD
                    // Центр хитбокса -> центр картинки: смещение поворачивается вместе с телом.
                    val c = cos(a)
                    val s = sin(a)
                    cx -= link.offsetX * c - link.offsetY * s
                    cy -= link.offsetX * s + link.offsetY * c
                } else {
                    cx -= link.offsetX
                    cy -= link.offsetY
                }
                obj.x = cx - link.anchorX
                obj.y = cy - link.anchorY
                var v = body.linearVelocity
                if (obj.maxSpeed > 0f) {
                    val limit = obj.maxSpeed / PIXELS_PER_METER
                    val speed = v.length()
                    if (speed > limit) {
                        v = B2Vec(v.x * limit / speed, v.y * limit / speed)
                        body.linearVelocity = v
                    }
                }
                obj.vx = v.x * PIXELS_PER_METER
                obj.vy = v.y * PIXELS_PER_METER
                markGround(obj, body)
            }
            link.lastX = obj.x
            link.lastY = obj.y
            link.lastVx = obj.vx
            link.lastVy = obj.vy
            link.lastRotation = obj.rotation
            link.lastSpin = obj.angularVelocity
        }
    }

    /** Стоит ли тело на опоре: смотрим на нормали текущих касаний (ось Y смотрит вниз). */
    private fun markGround(obj: GameObject, body: B2Body) {
        var edge = body.m_contactList
        while (edge != null) {
            val contact = edge.contact
            if (contact != null && contact.isTouching && contact.isEnabled &&
                !contact.m_fixtureA!!.isSensor && !contact.m_fixtureB!!.isSensor
            ) {
                contact.getWorldManifold(manifold)
                val ny = manifold.normal.y
                val bodyIsA = contact.m_fixtureA!!.m_body === body
                if ((bodyIsA && ny > 0.7f) || (!bodyIsA && ny < -0.7f)) {
                    obj.onGround = true
                    return
                }
            }
            edge = edge.next
        }
    }

    private companion object {
        const val MAX_STEP = 1f / 60f
        const val MAX_SUBSTEPS = 8
        const val VELOCITY_ITERATIONS = 8
        const val POSITION_ITERATIONS = 3
        // Box2D не любит тела нулевой толщины.
        const val MIN_HALF = 0.01f
        // Скорость (м/с), выше которой тело считается проходящим сквозь платформу снизу вверх.
        const val LEAVING_SPEED = 0.5f
        const val DEG_TO_RAD = 0.017453292f
    }
}
