package com.wexpa.liquidglass

import java.io.DataInputStream
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The tab bar stays in methods the platforms can compile (#249). Its body was once a single method of 16261 bytes
 * and 273 locals: D8 (AGP 9.5.1) reused one register as a float and as a boolean in it, and Android refused the class,
 * so release builds crashed where a tab bar was shown. HotSpot also never compiles a method over 8000 bytes.
 */
class GlassTabBarMethodSizeTest {
    private class Method(val owner: String, val name: String, val bytes: Int, val locals: Int)

    /** Every method with code in a class file, read straight from the format (JVMS chapter 4). */
    private fun methodsOf(file: File): List<Method> = DataInputStream(file.inputStream().buffered()).use { input ->
        input.skipBytes(8)
        val names = arrayOfNulls<String>(input.readUnsignedShort())
        var i = 1
        while (i < names.size) {
            when (val tag = input.readUnsignedByte()) {
                1 -> names[i] = input.readUTF()
                5, 6 -> { input.skipBytes(8); i++ }
                7, 8, 16, 19, 20 -> input.skipBytes(2)
                15 -> input.skipBytes(3)
                3, 4, 9, 10, 11, 12, 17, 18 -> input.skipBytes(4)
                else -> error("Unknown constant $tag in ${file.name}")
            }
            i++
        }
        input.skipBytes(6)
        repeat(input.readUnsignedShort()) { input.skipBytes(2) }
        val methods = mutableListOf<Method>()
        for (members in listOf("fields", "methods")) repeat(input.readUnsignedShort()) {
            input.skipBytes(2)
            val name = names[input.readUnsignedShort()]!!
            input.skipBytes(2)
            repeat(input.readUnsignedShort()) {
                val attribute = names[input.readUnsignedShort()]
                val body = ByteArray(input.readInt()).also(input::readFully)
                if (members == "methods" && attribute == "Code") {
                    val code = java.nio.ByteBuffer.wrap(body)
                    methods += Method(file.name, name, bytes = code.getInt(4), locals = code.getShort(2).toInt() and 0xffff)
                }
            }
        }
        methods
    }

    @Test fun everyTabBarMethodStaysCompilable() {
        val bar = File(GlassTabBarStyle::class.java.getResource("GlassTabBarKt.class")!!.toURI())
        val methods = bar.parentFile.listFiles { f -> f.name.startsWith("GlassTabBar") && f.name.endsWith(".class") }!!.flatMap(::methodsOf)
        assertTrue(methods.any { it.name == "ItemCell" && it.bytes > 1000 }, "the reader did not find the bar's own methods")
        val tooBig = methods.filter { it.bytes > 8000 || it.locals > 200 }
        assertTrue(tooBig.isEmpty(), "split these: " + tooBig.joinToString { "${it.owner} ${it.name}: ${it.bytes} bytes, ${it.locals} locals" })
    }
}
