@file:Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE", "UNCHECKED_CAST", "NOTHING_TO_INLINE", "USELESS_IS_CHECK", "SENSELESS_COMPARISON", "UNUSED_PARAMETER", "UNUSED_VARIABLE", "NAME_SHADOWING", "DEPRECATION", "VARIABLE_WITH_REDUNDANT_INITIALIZER", "UNUSED_VALUE", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE", "UNNECESSARY_NOT_NULL_ASSERTION", "USELESS_ELVIS", "CAST_NEVER_SUCCEEDS", "UNREACHABLE_CODE", "REDUNDANT_ELSE_IN_WHEN", "CONDITION_ALWAYS_TRUE", "USELESS_CAST", "UNUSED_EXPRESSION")
package org.jbox2d.dynamics

import org.jbox2d.dynamics.joints.Joint

inline fun WorldRef.forEachBody(callback: (body: Body) -> Unit) {
    var node = world.bodyList
    while (node != null) {
        callback(node)
        node = node.m_next
    }
}

inline fun WorldRef.forEachJoint(callback: (joint: Joint) -> Unit) {
    var node = world.jointList
    while (node != null) {
        callback(node)
        node = node.next
    }
}
