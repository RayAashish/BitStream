package app.veyra.player.data.youtube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request as OkRequest
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

sealed class YouTubeExtractionResult {
    data class Success(
        val videoUrl: String,
        val separateAudioUrl: String?,
        val title: String,
        val thumbnailUrl: String?,
        val isLive: Boolean,
        val resolutionLabel: String,
    ) : YouTubeExtractionResult()

    data class Error(val message: String) : YouTubeExtractionResult()
}

/**
 * Pure Java/Kotlin YouTube stream extractor powered by NewPipeExtractor (v0.27.1).
 * Resolves watch, youtu.be, shorts, live, and music.youtube.com URLs into direct
 * HLS / DASH / progressive streams playable natively by libmpv.
 */
class YouTubeStreamExtractor(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    private val initialized = AtomicBoolean(false)

    private fun ensureInit() {
        if (initialized.compareAndSet(false, true)) {
            NewPipe.init(OkHttpNewPipeDownloader(httpClient), Localization.DEFAULT)
        }
    }

    suspend fun extract(rawUrl: String): YouTubeExtractionResult = withContext(Dispatchers.IO) {
        ensureInit()
        val url = rawUrl.trim()
        try {
            val info = StreamInfo.getInfo(ServiceList.YouTube, url)
            val title = info.name.orEmpty().ifBlank { "YouTube Video" }
            val thumb = info.thumbnails.maxByOrNull { it.width * it.height }?.url

            // Live streams expose HLS playlists natively
            if (info.streamType == StreamType.LIVE_STREAM || info.streamType == StreamType.AUDIO_LIVE_STREAM) {
                val hls = info.hlsUrl
                if (!hls.isNullOrBlank()) {
                    return@withContext YouTubeExtractionResult.Success(
                        videoUrl = hls,
                        separateAudioUrl = null,
                        title = title,
                        thumbnailUrl = thumb,
                        isLive = true,
                        resolutionLabel = "LIVE",
                    )
                }
            }

            // Prefer best DASH video-only (up to 1440p/1080p) + highest-bitrate audio-only pair
            val bestVideoOnly = info.videoOnlyStreams
                .filter { it.isUrl && it.content.isNotBlank() }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> {
                        if (it.height in 480..1440) it.height else if (it.height > 1440) 1441 else it.height
                    }.thenByDescending {
                        val fmt = it.format?.name?.lowercase().orEmpty()
                        if (fmt.contains("mpeg") || fmt.contains("mp4")) 1 else 0
                    }.thenByDescending { it.fps }
                )
                .firstOrNull()

            val bestAudio = info.audioStreams
                .filter { it.isUrl && it.content.isNotBlank() }
                .maxByOrNull { it.averageBitrate }

            if (bestVideoOnly != null && bestAudio != null) {
                return@withContext YouTubeExtractionResult.Success(
                    videoUrl = bestVideoOnly.content,
                    separateAudioUrl = bestAudio.content,
                    title = title,
                    thumbnailUrl = thumb,
                    isLive = false,
                    resolutionLabel = "${bestVideoOnly.height}p",
                )
            }

            // Fallback: muxed progressive stream (usually 360p/720p)
            val bestMuxed = info.videoStreams
                .filter { it.isUrl && it.content.isNotBlank() }
                .maxByOrNull { it.height }

            if (bestMuxed != null) {
                return@withContext YouTubeExtractionResult.Success(
                    videoUrl = bestMuxed.content,
                    separateAudioUrl = null,
                    title = title,
                    thumbnailUrl = thumb,
                    isLive = false,
                    resolutionLabel = "${bestMuxed.height}p",
                )
            }

            // Fallback: HLS manifest if available (e.g. recently ended live stream)
            val hlsFallback = info.hlsUrl
            if (!hlsFallback.isNullOrBlank()) {
                return@withContext YouTubeExtractionResult.Success(
                    videoUrl = hlsFallback,
                    separateAudioUrl = null,
                    title = title,
                    thumbnailUrl = thumb,
                    isLive = false,
                    resolutionLabel = "HLS",
                )
            }

            // Audio-only fallback
            if (bestAudio != null) {
                return@withContext YouTubeExtractionResult.Success(
                    videoUrl = bestAudio.content,
                    separateAudioUrl = null,
                    title = title,
                    thumbnailUrl = thumb,
                    isLive = false,
                    resolutionLabel = "AUDIO",
                )
            }

            YouTubeExtractionResult.Error("No playable stream found for this YouTube link.")
        } catch (_: AgeRestrictedContentException) {
            YouTubeExtractionResult.Error("Age-restricted video cannot be streamed without sign-in.")
        } catch (_: GeographicRestrictionException) {
            YouTubeExtractionResult.Error("This video is geo-blocked in your region.")
        } catch (_: PrivateContentException) {
            YouTubeExtractionResult.Error("This video is private or requires membership.")
        } catch (_: ContentNotAvailableException) {
            YouTubeExtractionResult.Error("Video unavailable, deleted, or restricted by YouTube.")
        } catch (_: ReCaptchaException) {
            YouTubeExtractionResult.Error("YouTube requested verification (rate limit). Try again later.")
        } catch (e: IOException) {
            YouTubeExtractionResult.Error("Network error resolving YouTube stream: ${e.message ?: "timeout"}")
        } catch (e: Throwable) {
            YouTubeExtractionResult.Error("Failed to resolve YouTube stream: ${e.message ?: "unknown error"}")
        }
    }

    companion object {
        private val YOUTUBE_REGEX = Regex(
            """^https?://(www\.|m\.|music\.)?(youtube\.com/(watch\?.*v=|shorts/|live/|embed/)|youtu\.be/)[A-Za-z0-9_\-]{6,}""",
            RegexOption.IGNORE_CASE,
        )

        fun isYouTubeUrl(url: String): Boolean = YOUTUBE_REGEX.containsMatchIn(url.trim())
    }
}

private class OkHttpNewPipeDownloader(
    private val client: OkHttpClient,
) : Downloader() {
    override fun execute(request: Request): Response {
        val builder = OkRequest.Builder()
            .url(request.url())
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")

        request.headers().forEach { (key, values) ->
            builder.removeHeader(key)
            values.forEach { value -> builder.addHeader(key, value) }
        }

        val dataToSend = request.dataToSend()
        when (request.httpMethod().uppercase()) {
            "POST" -> builder.post((dataToSend ?: ByteArray(0)).toRequestBody("application/json; charset=utf-8".toMediaType()))
            "HEAD" -> builder.head()
            else -> builder.get()
        }

        client.newCall(builder.build()).execute().use { resp ->
            if (resp.code == 429) {
                throw ReCaptchaException("reCaptcha Challenge requested", request.url())
            }
            val bodyString = resp.body?.string()
            val responseHeaders = resp.headers.toMultimap()
            return Response(
                resp.code,
                resp.message,
                responseHeaders,
                bodyString,
                resp.request.url.toString(),
            )
        }
    }

    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
