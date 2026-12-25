package eu.kanade.presentation.util

import android.content.res.Resources
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap

/**
 * Create a BitmapPainter from a drawable resource.
 * Use this only if [androidx.compose.ui.res.painterResource] doesn't work.
 *
 * @param id the resource identifier
 *
 * @return the bitmap associated with the resource
 */
@Composable
fun rememberResourceBitmapPainter(@DrawableRes id: Int): BitmapPainter {
    val context = LocalContext.current
    return remember(id) {
        // Lists ask for the same picture in every row, so it is decoded once.
        val configuration = context.resources.configuration
        val key = Triple(id, configuration.densityDpi, configuration.uiMode)
        val bitmap = resourceBitmaps[key] ?: run {
            val drawable = ContextCompat.getDrawable(context, id)
                ?: throw Resources.NotFoundException()
            drawable.toBitmap().asImageBitmap().also { resourceBitmaps.put(key, it) }
        }
        BitmapPainter(bitmap)
    }
}

private val resourceBitmaps = LruCache<Triple<Int, Int, Int>, ImageBitmap>(8)
