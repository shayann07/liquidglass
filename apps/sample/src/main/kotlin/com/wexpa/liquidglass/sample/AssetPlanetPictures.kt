package com.wexpa.liquidglass.sample

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private var shared: PlanetPictures? = null

/**
 * The planet pictures in this app's assets. One cache for the process, not for the activity: a rotation
 * rebuilds the activity, and its first frame then still has the picture.
 */
fun planetPictures(context: Context): PlanetPictures = shared ?: run {
    val assets = context.applicationContext.assets
    CachedPlanetPictures { name ->
        withContext(Dispatchers.IO) {
            val bitmap = checkNotNull(assets.open("planets/$name.webp").use(BitmapFactory::decodeStream)) { "$name.webp cannot be decoded" }
            // Starts the upload to the GPU now, so the first frame of a swipe does not wait for it.
            bitmap.prepareToDraw()
            bitmap.asImageBitmap()
        }
    }.also { shared = it }
}
