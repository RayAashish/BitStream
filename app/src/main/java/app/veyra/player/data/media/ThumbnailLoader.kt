package app.veyra.player.data.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight, zero-bloat LRU thumbnail loader using ContentResolver.loadThumbnail (API 29+)
 * with MediaMetadataRetriever fallback on IO dispatcher.
 */
class ThumbnailLoader(private val context: Context) {
    private val cacheSizeKb: Int = (Runtime.getRuntime().maxMemory() / 1024 / 16).toInt().coerceIn(8 * 1024, 32 * 1024)

    private val cache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun load(uriString: String, widthPx: Int = 360, heightPx: Int = 202): Bitmap? {
        cache.get(uriString)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(uriString)?.let { return@withContext it }
            val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@withContext null
            val bitmap: Bitmap? = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.scheme == "content") {
                    context.contentResolver.loadThumbnail(uri, Size(widthPx, heightPx), null)
                } else {
                    val mmr = MediaMetadataRetriever()
                    try {
                        if (uri.scheme == "content") {
                            mmr.setDataSource(context, uri)
                        } else {
                            mmr.setDataSource(uriString)
                        }
                        mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: mmr.getFrameAtTime(-1L)
                    } finally {
                        mmr.release()
                    }
                }
            }.getOrNull()
            if (bitmap != null) {
                cache.put(uriString, bitmap)
            }
            bitmap
        }
    }

    fun clear() {
        cache.evictAll()
    }
}
