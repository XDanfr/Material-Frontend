package cc.xdan.frontend.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.ui.theme.LocalArtworkSeed
import cc.xdan.frontend.ui.theme.enlivenArtworkSeed
import com.materialkolor.ktx.themeColorOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.io.File

/** Decodes local artwork off the UI thread, downscaled, with bounded LRU caches for bitmaps & seeds. */
object ImageCache {
    private const val MAX_BITMAP_ENTRIES = 320
    private const val MAX_SEED_ENTRIES = 512

    private class SeedEntry(val color: Color?)

    private val cache = object : LinkedHashMap<String, ImageBitmap>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > MAX_BITMAP_ENTRIES
    }

    private val seeds = object : LinkedHashMap<String, SeedEntry>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SeedEntry>?) = size > MAX_SEED_ENTRIES
    }

    suspend fun load(path: String, maxDim: Int): ImageBitmap? {
        val key = "$path@$maxDim"
        synchronized(cache) { cache[key] }?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val f = File(path)
                if (!f.isFile) return@runCatching null
                Image.makeFromEncoded(f.readBytes()).use { img ->
                    val scale = minOf(1f, maxDim.toFloat() / maxOf(img.width, img.height))
                    val bmp = if (scale >= 1f) {
                        img.toComposeImageBitmap()
                    } else {
                        val w = (img.width * scale).toInt().coerceAtLeast(1)
                        val h = (img.height * scale).toInt().coerceAtLeast(1)
                        Surface.makeRasterN32Premul(w, h).use { surface ->
                            Paint().use { paint ->
                                surface.canvas.drawImageRect(
                                    img,
                                    Rect.makeWH(img.width.toFloat(), img.height.toFloat()),
                                    Rect.makeWH(w.toFloat(), h.toFloat()),
                                    FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR),
                                    paint,
                                    true,
                                )
                            }
                            surface.makeImageSnapshot().use { snap -> snap.toComposeImageBitmap() }
                        }
                    }
                    synchronized(cache) { cache[key] = bmp }
                    bmp
                }
            }.getOrNull()
        }
    }

    /** Extract and cache a lively dominant theme colour from artwork off the UI thread. */
    suspend fun seed(path: String): Color? {
        synchronized(seeds) { seeds[path] }?.let { return it.color }
        val bmp = load(path, 128) ?: return null
        val extracted = withContext(Dispatchers.Default) {
            runCatching { bmp.themeColorOrNull()?.let(::enlivenArtworkSeed) }.getOrNull()
        }
        synchronized(seeds) { seeds[path] = SeedEntry(extracted) }
        return extracted
    }
}

@Composable
fun rememberImage(path: String?, maxDim: Int = 512): State<ImageBitmap?> =
    produceState<ImageBitmap?>(null, path, maxDim) { value = path?.let { ImageCache.load(it, maxDim) } }

/** Publishes the artwork's dominant theme colour so the whole UI re-tints to the focused game. */
@Composable
fun ArtworkSeedEffect(path: String?) {
    val seed = LocalArtworkSeed.current
    LaunchedEffect(path) { seed.value = path?.let { ImageCache.seed(it) } }
}

/** Convenience overload that falls back cleanly across cover → hero → screenshot. */
@Composable
fun ArtworkSeedEffect(game: Game?) {
    val path = game?.assets?.let { it.cover ?: it.hero ?: it.screenshot }
    ArtworkSeedEffect(path)
}
