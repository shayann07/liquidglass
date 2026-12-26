package com.wexpa.liquidglass.sample.web

import androidx.compose.ui.graphics.toComposeImageBitmap
import com.wexpa.liquidglass.sample.CachedPlanetPictures
import com.wexpa.liquidglass.sample.PlanetPictures
import kotlin.js.ExperimentalWasmJsInterop
import kotlinx.browser.window
import kotlinx.coroutines.await
import org.jetbrains.skia.Image
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.get
import org.w3c.fetch.Response

/** The planet pictures beside the page, in `planets/`; the build copies them there from the Android sample's assets. */
@OptIn(ExperimentalWasmJsInterop::class)
fun fetchedPlanetPictures(): PlanetPictures = CachedPlanetPictures { name ->
    val response = window.fetch("planets/$name.webp").await<Response>()
    check(response.ok) { "HTTP ${response.status}" }
    val bytes = Int8Array(response.arrayBuffer().await<ArrayBuffer>())
    Image.makeFromEncoded(ByteArray(bytes.length) { bytes[it] }).toComposeImageBitmap()
}
