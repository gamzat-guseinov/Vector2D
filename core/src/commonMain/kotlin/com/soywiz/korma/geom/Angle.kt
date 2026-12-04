@file:Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE", "UNCHECKED_CAST", "NOTHING_TO_INLINE", "USELESS_IS_CHECK", "SENSELESS_COMPARISON", "UNUSED_PARAMETER", "UNUSED_VARIABLE", "NAME_SHADOWING", "DEPRECATION", "VARIABLE_WITH_REDUNDANT_INITIALIZER", "UNUSED_VALUE", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE", "UNNECESSARY_NOT_NULL_ASSERTION", "USELESS_ELVIS", "CAST_NEVER_SUCCEEDS", "UNREACHABLE_CODE", "REDUNDANT_ELSE_IN_WHEN", "CONDITION_ALWAYS_TRUE", "USELESS_CAST", "UNUSED_EXPRESSION")
package com.soywiz.korma.geom

import kotlin.math.PI

/**
 * Минимальная замена угла из библиотеки korma, которой пользовался исходный порт Box2D.
 * Хранит угол в радианах. Нужна только внутри Box2D; в играх проще брать радианы и градусы как числа.
 */
@kotlin.jvm.JvmInline
value class Angle(val radians: Double) {
    val degrees: Double get() = radians * 180.0 / PI
}

val Number.radians: Angle get() = Angle(this.toDouble())
val Number.degrees: Angle get() = Angle(this.toDouble() * PI / 180.0)
