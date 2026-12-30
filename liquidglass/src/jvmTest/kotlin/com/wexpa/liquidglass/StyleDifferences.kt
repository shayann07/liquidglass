package com.wexpa.liquidglass

import kotlin.test.assertEquals

/** The fields in which two styles differ, one line each. The glass, the touch response and the selector inside a style are opened. */
private fun styleDifferences(wanted: Any, got: Any, path: String = ""): List<String> =
    wanted.javaClass.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.flatMap { field ->
        field.isAccessible = true
        val a: Any? = field.get(wanted)
        val b: Any? = field.get(got)
        when {
            a == b -> emptyList()
            a != null && b != null && a.javaClass == b.javaClass && (a is GlassStyle || a is GlassInteraction || a is GlassSelectorSpec) ->
                styleDifferences(a, b, "$path${field.name}.")
            else -> listOf("$path${field.name}: wanted $a, got $b")
        }
    }

/** Both are the same in every field; a failure names the fields and not two whole styles. */
internal fun assertSameStyle(wanted: GlassTabBarStyle, got: GlassTabBarStyle, message: String) {
    assertEquals(emptyList<String>(), styleDifferences(wanted, got), message)
    assertEquals(wanted, got, message)
}

internal fun assertSameStyle(wanted: GlassStyle, got: GlassStyle, message: String) {
    assertEquals(emptyList<String>(), styleDifferences(wanted, got), message)
    assertEquals(wanted, got, message)
}
