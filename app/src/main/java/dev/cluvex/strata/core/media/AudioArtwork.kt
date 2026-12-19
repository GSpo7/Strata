package dev.cluvex.strata.core.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options

/**
 * Embedded cover art of an audio file, used as the list thumbnail.
 *
 * [path] is a path this process can already read; callers resolve restricted
 * locations through [MediaFiles.readable] first. [modified] participates in the
 * cache key so a rewritten file is decoded again.
 */
data class AudioArt(val path: String, val modified: Long)

object AudioArtwork {

    const val SIZE = 256

    fun load(path: String, size: Int = SIZE): Bitmap? {
        val retriever = MediaMetadataRetriever()
        val bytes = try {
            retriever.setDataSource(path)
            retriever.embeddedPicture
        } catch (_: RuntimeException) {
            null
        } catch (_: java.io.IOException) {
            null
        } finally {
            runCatching { retriever.release() }
        } ?: return null
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val longest = maxOf(bounds.outWidth, bounds.outHeight)
        val options = BitmapFactory.Options().apply {
            inSampleSize = if (longest > size * 2) longest / size else 1
        }
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }.getOrNull()
    }
}

class AudioArtFetcher(private val data: AudioArt, private val options: Options) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val bitmap = AudioArtwork.load(data.path) ?: return null
        return ImageFetchResult(image = bitmap.asImage(), isSampled = false, dataSource = DataSource.DISK)
    }

    class Factory : Fetcher.Factory<AudioArt> {
        override fun create(data: AudioArt, options: Options, imageLoader: ImageLoader): Fetcher =
            AudioArtFetcher(data, options)
    }
}

class AudioArtKeyer : Keyer<AudioArt> {
    override fun key(data: AudioArt, options: Options): String = "audio-art:${data.path}:${data.modified}"
}
