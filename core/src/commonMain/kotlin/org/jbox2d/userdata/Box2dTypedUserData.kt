@file:Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE", "UNCHECKED_CAST", "NOTHING_TO_INLINE", "USELESS_IS_CHECK", "SENSELESS_COMPARISON", "UNUSED_PARAMETER", "UNUSED_VARIABLE", "NAME_SHADOWING", "DEPRECATION", "VARIABLE_WITH_REDUNDANT_INITIALIZER", "UNUSED_VALUE", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE", "UNNECESSARY_NOT_NULL_ASSERTION", "USELESS_ELVIS", "CAST_NEVER_SUCCEEDS", "UNREACHABLE_CODE", "REDUNDANT_ELSE_IN_WHEN", "CONDITION_ALWAYS_TRUE", "USELESS_CAST", "UNUSED_EXPRESSION")
package org.jbox2d.userdata

interface Box2dTypedUserData {
    @kotlin.Suppress("unused")
    open class Key<T>

    operator fun <T> contains(key: Key<T>): Boolean
    operator fun <T> get(key: Key<T>): T?
    operator fun <T : Any> set(key: Key<T>, value: T?)

    class Mixin : Box2dTypedUserData {
        private var typedUserData: LinkedHashMap<Key<*>, Any>? = null
        override operator fun <T> contains(key: Key<T>): Boolean = typedUserData?.containsKey(key) == true
        override operator fun <T> get(key: Key<T>): T? = typedUserData?.get(key) as T?
        override operator fun <T : Any> set(key: Key<T>, value: T?) {
            if (value != null) {
                if (typedUserData == null) typedUserData = LinkedHashMap()
                typedUserData?.set(key, value)
            } else {
                typedUserData?.remove(key)
            }
        }
    }
}
