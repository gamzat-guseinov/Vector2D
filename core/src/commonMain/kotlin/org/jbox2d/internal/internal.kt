@file:Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE", "UNCHECKED_CAST", "NOTHING_TO_INLINE", "USELESS_IS_CHECK", "SENSELESS_COMPARISON", "UNUSED_PARAMETER", "UNUSED_VARIABLE", "NAME_SHADOWING", "DEPRECATION", "VARIABLE_WITH_REDUNDANT_INITIALIZER", "UNUSED_VALUE", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE", "UNNECESSARY_NOT_NULL_ASSERTION", "USELESS_ELVIS", "CAST_NEVER_SUCCEEDS", "UNREACHABLE_CODE", "REDUNDANT_ELSE_IN_WHEN", "CONDITION_ALWAYS_TRUE", "USELESS_CAST", "UNUSED_EXPRESSION")
package org.jbox2d.internal

internal inline fun <T> arraycopy(src: Array<T>, srcPos: Int, dst: Array<T>, dstPos: Int, size: Int): Unit =
    run { src.copyInto(dst, dstPos, srcPos, srcPos + size) }

internal inline fun arraycopy(src: BooleanArray, srcPos: Int, dst: BooleanArray, dstPos: Int, size: Int): Unit =
    run { src.copyInto(dst, dstPos, srcPos, srcPos + size) }

internal inline fun arraycopy(src: LongArray, srcPos: Int, dst: LongArray, dstPos: Int, size: Int): Unit =
    run { src.copyInto(dst, dstPos, srcPos, srcPos + size) }

internal inline fun arraycopy(src: ByteArray, srcPos: Int, dst: ByteArray, dstPos: Int, size: Int): Unit =
    run { src.copyInto(dst, dstPos, srcPos, srcPos + size) }

internal inline fun arraycopy(src: ShortArray, srcPos: Int, dst: ShortArray, dstPos: Int, size: Int): Unit =
    run { src.copyInto(dst, dstPos, srcPos, srcPos + size) }

internal inline fun arraycopy(src: IntArray, srcPos: Int, dst: IntArray, dstPos: Int, size: Int): Unit =
    run { src.copyInto(dst, dstPos, srcPos, srcPos + size) }

internal inline fun arraycopy(src: FloatArray, srcPos: Int, dst: FloatArray, dstPos: Int, size: Int): Unit =
    run { src.copyInto(dst, dstPos, srcPos, srcPos + size) }

internal inline fun arraycopy(src: DoubleArray, srcPos: Int, dst: DoubleArray, dstPos: Int, size: Int): Unit =
    run { src.copyInto(dst, dstPos, srcPos, srcPos + size) }

internal inline fun assert(boolean: Boolean) = check(boolean)
internal inline fun assert(boolean: Boolean, message: () -> String) = check(boolean)

internal fun <T : Comparable<T>> Arrays_sort(array: Array<T>, fromIndex: Int, toIndex: Int) {
    val sorted = array.copyOfRange(fromIndex, toIndex).sortedArray()
    arraycopy(sorted, 0, array, fromIndex, toIndex - fromIndex)
}

internal fun Arrays_sort(array: LongArray, fromIndex: Int, toIndex: Int) {
    val sorted = array.copyOfRange(fromIndex, toIndex).sortedArray()
    arraycopy(sorted, 0, array, fromIndex, toIndex - fromIndex)
}

// Время нужно только для необязательной статистики Box2D. Чистая замена без платформенного кода:
// возвращает растущий счётчик, поэтому статистика в наносекундах не точна.
private var fakeClock = 0L
fun System_nanoTime(): Long = ++fakeClock
