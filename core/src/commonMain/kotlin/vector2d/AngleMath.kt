package vector2d

import kotlin.math.PI

// В общем коде (веб, iOS) нет java.lang.Math, поэтому перевод углов написан здесь.
internal fun degToRad(degrees: Double): Double = degrees * PI / 180.0

internal fun radToDeg(radians: Double): Double = radians * 180.0 / PI
