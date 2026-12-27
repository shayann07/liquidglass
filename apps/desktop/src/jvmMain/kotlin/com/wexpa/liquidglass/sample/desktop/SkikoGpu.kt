package com.wexpa.liquidglass.sample.desktop

import org.jetbrains.skia.DirectContext
import org.jetbrains.skiko.SkiaLayer

/**
 * The DirectContext behind [layer], for the capture tools that draw into render targets of their own. Skiko does not
 * expose it. The path below is Skiko 0.156's (Compose 1.13): the layer's frame driver, its frame producer, that one's
 * renderer. Null before the first frame.
 */
internal fun gpuContext(layer: SkiaLayer): DirectContext? {
    val driver = checkNotNull(layer.javaClass.methods.firstOrNull { it.name.startsWith("getFrameDriver\$") && it.parameterCount == 0 }?.invoke(layer)) {
        "Skiko's SkiaLayer has no frame driver"
    }
    val renderer = field(field(driver, "producer"), "renderer")
    val context = fields(renderer.javaClass).firstOrNull { it.type == DirectContext::class.java }
        ?: error("No DirectContext on ${renderer.javaClass.name}")
    return context.apply { isAccessible = true }.get(renderer) as DirectContext?
}

private fun field(owner: Any, name: String): Any =
    checkNotNull(fields(owner.javaClass).first { it.name == name }.apply { isAccessible = true }.get(owner)) { "$name on ${owner.javaClass.name}" }

private fun fields(type: Class<*>) = generateSequence(type) { it.superclass }.flatMap { it.declaredFields.asSequence() }
