package vector2d

import org.jbox2d.common.Vec2 as B2Vec
import org.jbox2d.dynamics.Body as B2Body
import org.jbox2d.dynamics.joints.DistanceJointDef
import org.jbox2d.dynamics.joints.FrictionJointDef
import org.jbox2d.dynamics.joints.FrictionJoint as B2Friction
import org.jbox2d.dynamics.joints.MouseJointDef
import org.jbox2d.dynamics.joints.PrismaticJointDef
import org.jbox2d.dynamics.joints.PulleyJointDef
import org.jbox2d.dynamics.joints.RevoluteJointDef
import org.jbox2d.dynamics.joints.RopeJointDef
import org.jbox2d.dynamics.joints.WeldJointDef
import org.jbox2d.dynamics.joints.WheelJointDef
import org.jbox2d.dynamics.joints.DistanceJoint as B2Distance
import org.jbox2d.dynamics.joints.Joint as B2Joint
import org.jbox2d.dynamics.joints.MouseJoint as B2Mouse
import org.jbox2d.dynamics.joints.PrismaticJoint as B2Prismatic
import org.jbox2d.dynamics.joints.RevoluteJoint as B2Revolute
import org.jbox2d.dynamics.joints.RopeJoint as B2Rope
import org.jbox2d.dynamics.joints.WheelJoint as B2Wheel

private const val DEG = 0.017453292f
private const val PPM = PIXELS_PER_METER

private fun meters(p: Vec2) = B2Vec(p.x / PPM, p.y / PPM)

/**
 * Соединение двух объектов. Создаётся функциями игры: hinge, piston, spring, rod, rope, weld, wheel, pulley.
 * Объекты должны иметь физику (physics() или solid()).
 *
 *     val joint = hinge(arm, base, 400, 300)
 *     joint.motor(speed = 90, torque = 500)
 *     joint.destroy()
 */
open class Joint internal constructor(
    private val world: PhysicsWorld,
    internal val raw: B2Joint,
    /** Первый объект. */
    val a: GameObject,
    /** Второй объект. null — соединение с миром (неподвижная точка). */
    val b: GameObject?
) {
    private var destroyed = false

    /** Жив ли шарнир: он исчезает, если удалён один из объектов или вызван destroy(). */
    val isAlive: Boolean
        get() = !destroyed && world.hasBody(a) && (b == null || world.hasBody(b))

    /** Разрывает соединение. Объекты остаются. */
    fun destroy() {
        if (isAlive) world.box2d.destroyJoint(raw)
        destroyed = true
    }
}

/** Шарнир: объекты вращаются друг относительно друга вокруг общей точки. Дверь, маятник, рука, колесо. */
class HingeJoint internal constructor(world: PhysicsWorld, private val j: B2Revolute, a: GameObject, b: GameObject?) :
    Joint(world, j, a, b) {

    /** Текущий угол между объектами в градусах. */
    val angle: Float get() = j.jointAngleRadians / DEG

    /** Текущая скорость вращения в градусах в секунду. */
    val speed: Float get() = j.jointSpeed / DEG

    /** Мотор: крутит шарнир с заданной скоростью (градусы/с); torque — сила мотора (по умолчанию 1000, для лёгких объектов хватает с запасом). */
    fun motor(speed: Number, torque: Number = 1000) {
        j.motorSpeed = speed.toFloat() * DEG
        j.maxMotorTorque = torque.toFloat()
        j.enableMotor(true)
    }

    fun noMotor() { j.enableMotor(false) }

    /** Ограничивает поворот в градусах: limits(-45, 45). */
    fun limits(minAngle: Number, maxAngle: Number) {
        j.setLimits(minAngle.toFloat() * DEG, maxAngle.toFloat() * DEG)
        j.enableLimit(true)
    }

    fun noLimits() { j.enableLimit(false) }
}

/** Поршень: объект скользит вдоль оси относительно второго, без вращения. Лифт, дверь-купе, амортизатор. */
class PistonJoint internal constructor(world: PhysicsWorld, private val j: B2Prismatic, a: GameObject, b: GameObject?) :
    Joint(world, j, a, b) {

    /** Насколько сдвинулись вдоль оси, в пикселях. */
    val offset: Float get() = j.jointTranslation * PPM

    /** Мотор: толкает с заданной скоростью (пикселей/с). force — сила. */
    fun motor(speed: Number, force: Number = 1000) {
        j.motorSpeed = speed.toFloat() / PPM
        j.maxMotorForce = force.toFloat()
        j.enableMotor(true)
    }

    fun noMotor() { j.enableMotor(false) }

    /** Ограничивает ход в пикселях: limits(0, 200). */
    fun limits(min: Number, max: Number) {
        j.setLimits(min.toFloat() / PPM, max.toFloat() / PPM)
        j.enableLimit(true)
    }

    fun noLimits() { j.enableLimit(false) }
}

/** Пружина или жёсткий стержень между центрами объектов. */
class SpringJoint internal constructor(world: PhysicsWorld, private val j: B2Distance, a: GameObject, b: GameObject?) :
    Joint(world, j, a, b) {

    /** Длина покоя в пикселях. */
    var length: Float
        get() = j.length * PPM
        set(value) { j.length = value / PPM }

    /** Жёсткость пружины (колебаний в секунду). 0 — жёсткий стержень. */
    var frequency: Float
        get() = j.frequency
        set(value) { j.frequency = value }

    /** Затухание: 0 — качается долго, 1 — быстро успокаивается. */
    var damping: Float
        get() = j.dampingRatio
        set(value) { j.dampingRatio = value }
}

/** Верёвка: объекты не могут разойтись дальше заданной длины, но могут сближаться. */
class RopeJoint internal constructor(world: PhysicsWorld, private val j: B2Rope, a: GameObject, b: GameObject?) :
    Joint(world, j, a, b) {

    /** Максимальная длина в пикселях. */
    var maxLength: Float
        get() = j.maxLength * PPM
        set(value) { j.maxLength = value / PPM }
}

/** Колесо с подвеской: колесо крутится и пружинит по оси относительно кузова. */
class WheelJoint internal constructor(world: PhysicsWorld, private val j: B2Wheel, a: GameObject, b: GameObject?) :
    Joint(world, j, a, b) {

    /** Мотор колеса: скорость в градусах/с (положительная — вправо), torque — сила. */
    fun motor(speed: Number, torque: Number = 1000) {
        j.motorSpeed = speed.toFloat() * DEG
        j.maxMotorTorque = torque.toFloat()
        j.enableMotor(true)
    }

    fun noMotor() { j.enableMotor(false) }

    /** Скорость вращения колеса в градусах в секунду. */
    val speed: Float get() = j.jointSpeed / DEG
}

/** Тянет объект к точке (обычно к мыши): перетаскивание. Меняй target, когда мышь двигается. */
class MouseJoint internal constructor(world: PhysicsWorld, private val j: B2Mouse, a: GameObject) :
    Joint(world, j, a, null) {

    /** Куда тянуть, в координатах мира. */
    var target: Vec2
        get() = Vec2(j.target.x * PPM, j.target.y * PPM)
        set(value) { j.target = B2Vec(value.x / PPM, value.y / PPM) }
}

/**
 * Трение между двумя телами или телом и миром: тормозит движение и вращение. Нужно в играх с видом сверху
 * (машинка на столе, шайба на льду), где гравитации вниз нет и пол сам не тормозит.
 */
class FrictionJoint internal constructor(world: PhysicsWorld, private val j: B2Friction, a: GameObject, b: GameObject?) :
    Joint(world, j, a, b) {

    /** Максимальная сила торможения движения. */
    var maxForce: Float
        get() = j.maxForce
        set(value) { j.maxForce = value }

    /** Максимальная сила торможения вращения. */
    var maxTorque: Float
        get() = j.maxTorque
        set(value) { j.maxTorque = value }
}

// ---------- Создание соединений (вызывается из Game) ----------

private fun PhysicsWorld.need(obj: GameObject, call: String): B2Body =
    bodyOf(obj) ?: error(
        "[Vector2D] $call: у объекта нет физики. Вызови physics() или solid() у rectangle или circle до соединения."
    )

private fun PhysicsWorld.bodyOrGround(obj: GameObject?, call: String): B2Body =
    if (obj == null) ground else need(obj, call)

/** Шарнир, мосты и подобное должны вращаться: включаем rotates у подвижных тел. */
private fun allowRotation(vararg objects: GameObject?) {
    for (o in objects) if (o != null && o.body == Body.DYNAMIC) o.rotates = true
}

internal fun PhysicsWorld.makeHinge(a: GameObject, b: GameObject?, x: Float, y: Float): HingeJoint {
    allowRotation(a, b)
    val def = RevoluteJointDef()
    // Тело A у Box2D — «опора», B — «движущееся»: так угол и мотор считаются как «a относительно b».
    def.initialize(bodyOrGround(b, "hinge"), need(a, "hinge"), B2Vec(x / PPM, y / PPM))
    return HingeJoint(this, box2d.createJoint(def) as B2Revolute, a, b)
}

internal fun PhysicsWorld.makePiston(
    a: GameObject, b: GameObject?, x: Float, y: Float, axisX: Float, axisY: Float
): PistonJoint {
    allowRotation(a, b)
    val def = PrismaticJointDef()
    val len = kotlin.math.sqrt(axisX * axisX + axisY * axisY).let { if (it == 0f) 1f else it }
    // Опора (b) — тело A, движется a: сдвиг и мотор считаются как «a относительно b».
    def.initialize(bodyOrGround(b, "piston"), need(a, "piston"), B2Vec(x / PPM, y / PPM), B2Vec(axisX / len, axisY / len))
    return PistonJoint(this, box2d.createJoint(def) as B2Prismatic, a, b)
}

internal fun PhysicsWorld.makeSpring(a: GameObject, b: GameObject, frequency: Float, damping: Float): SpringJoint {
    val ba = need(a, "spring")
    val bb = need(b, "spring")
    val def = DistanceJointDef()
    def.initialize(ba, bb, ba.worldCenter, bb.worldCenter)
    def.frequencyHz = frequency
    def.dampingRatio = damping
    return SpringJoint(this, box2d.createJoint(def) as B2Distance, a, b)
}

internal fun PhysicsWorld.makeRope(a: GameObject, b: GameObject, maxLength: Float?): RopeJoint {
    val ba = need(a, "rope")
    val bb = need(b, "rope")
    val def = RopeJointDef()
    def.bodyA = ba
    def.bodyB = bb
    def.localAnchorA.set(0f, 0f)
    def.localAnchorB.set(0f, 0f)
    val current = ba.worldCenter.sub(bb.worldCenter).length()
    def.maxLength = maxLength?.let { it / PPM } ?: current
    return RopeJoint(this, box2d.createJoint(def) as B2Rope, a, b)
}

internal fun PhysicsWorld.makeWeld(a: GameObject, b: GameObject, x: Float, y: Float): Joint {
    allowRotation(a, b)
    val def = WeldJointDef()
    def.initialize(need(a, "weld"), need(b, "weld"), B2Vec(x / PPM, y / PPM))
    return Joint(this, box2d.createJoint(def)!!, a, b)
}

internal fun PhysicsWorld.makeWheel(
    car: GameObject, wheel: GameObject, axisX: Float, axisY: Float, frequency: Float, damping: Float
): WheelJoint {
    allowRotation(car, wheel)
    val bw = need(wheel, "wheel")
    val def = WheelJointDef()
    def.initialize(need(car, "wheel"), bw, bw.worldCenter, B2Vec(axisX, axisY))
    def.frequencyHz = frequency
    def.dampingRatio = damping
    return WheelJoint(this, box2d.createJoint(def) as B2Wheel, car, wheel)
}

internal fun PhysicsWorld.makePulley(
    a: GameObject, b: GameObject, ax: Float, ay: Float, bx: Float, by: Float, ratio: Float
): Joint {
    val ba = need(a, "pulley")
    val bb = need(b, "pulley")
    val def = PulleyJointDef()
    def.initialize(ba, bb, B2Vec(ax / PPM, ay / PPM), B2Vec(bx / PPM, by / PPM), ba.worldCenter, bb.worldCenter, ratio)
    return Joint(this, box2d.createJoint(def)!!, a, b)
}

internal fun PhysicsWorld.makeMouse(obj: GameObject, target: Vec2, force: Float, frequency: Float): MouseJoint {
    val body = need(obj, "mouseJoint")
    val def = MouseJointDef()
    def.bodyA = ground
    def.bodyB = body
    def.target.set(target.x / PPM, target.y / PPM)
    def.maxForce = force * body.m_mass
    def.frequencyHz = frequency
    def.dampingRatio = 0.7f
    return MouseJoint(this, box2d.createJoint(def) as B2Mouse, obj)
}

internal fun PhysicsWorld.makeFriction(a: GameObject, b: GameObject?, force: Float, torque: Float): FrictionJoint {
    allowRotation(a, b)
    val body = need(a, "friction")
    val def = FrictionJointDef()
    def.initialize(body, bodyOrGround(b, "friction"), body.worldCenter)
    def.maxForce = force
    def.maxTorque = torque
    return FrictionJoint(this, box2d.createJoint(def) as B2Friction, a, b)
}
