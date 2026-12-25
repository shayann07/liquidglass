package com.wexpa.liquidglass.sample.desktop

import androidx.compose.ui.graphics.toComposeImageBitmap
import com.wexpa.liquidglass.sample.CachedPlanetPictures
import com.wexpa.liquidglass.sample.PlanetPictures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image

private object Anchor

/** The planet pictures on the class path: the Android sample's assets are a resource folder of this app. */
fun resourcePlanetPictures(): PlanetPictures = CachedPlanetPictures { name ->
    withContext(Dispatchers.IO) {
        val file = checkNotNull(Anchor.javaClass.getResourceAsStream("/planets/$name.webp")) { "$name.webp is not on the class path" }
        Image.makeFromEncoded(file.use { it.readBytes() }).use { it.toComposeImageBitmap() }
    }
}
