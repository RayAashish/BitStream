package app.veyra.player.data.youtube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request as OkRequest
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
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
        val headers: Map<String, String> = mapOf(
            "User-Agent" to YouTubeStreamExtractor.CHROME_UA,
            "Referer" to "https://www.youtube.com/",
        ),
    ) : YouTubeExtractionResult()

    data class Error(val message: String) : YouTubeExtractionResult()
}

/**
 * Multi-tier YouTube stream resolver:
 * 1) Primary: NewPipeExtractor v0.27.1 preferring adaptive HLS master playlist (H.264 + AAC muxed,
 *    zero audio-add race!), then muxed MP4/WebM, then <=1080p videoOnly + audioOnly with Chrome UA/Referer.
 * 2) Secondary fallback: Piped public API instances if NewPipeExtractor ever hits a JS/bot challenge.
 */
class YouTubeStreamExtractor(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    private val initialized = AtomicBoolean(false)

    fun warmup() {
        ensureInit()
    }

    private fun ensureInit() {
        if (initialized.compareAndSet(false, true)) {
            NewPipe.init(OkHttpNewPipeDownloader(httpClient), Localization.DEFAULT)
        }
    }

    suspend fun extract(rawUrl: String): YouTubeExtractionResult = withContext(Dispatchers.IO) {
        val url = normalizeYouTubeUrl(rawUrl)
        val primaryError = try {
            ensureInit()
            val info = StreamInfo.getInfo(ServiceList.YouTube, url)
            val title = info.name.orEmpty().ifBlank { "YouTube Video" }
            val thumb = info.thumbnails.maxByOrNull { it.width * it.height }?.url
            val isLive = info.streamType == StreamType.LIVE_STREAM || info.streamType == StreamType.AUDIO_LIVE_STREAM

            // 1. Prefer adaptive HLS master manifest — contains BOTH H.264 video + AAC audio natively
            val hls = info.hlsUrl
            if (!hls.isNullOrBlank()) {
                return@withContext YouTubeExtractionResult.Success(
                    videoUrl = hls,
                    separateAudioUrl = null,
                    title = title,
                    thumbnailUrl = thumb,
                    isLive = isLive,
                    resolutionLabel = if (isLive) "LIVE" else "HLS HD",
                )
            }

            // 2. Next best: muxed progressive stream (single URL, zero audio sync race)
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

            // 3. DASH pair: prefer <=1080p MP4/H.264 + highest-bitrate M4A/Opus
            val bestVideoOnly = info.videoOnlyStreams
                .filter { it.isUrl && it.content.isNotBlank() }
                .sortedWith(
                    compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> {
                        if (it.height in 480..1080) it.height else if (it.height > 1080) 1079 else it.height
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
            "No playable stream found for this YouTube video."
        } catch (_: AgeRestrictedContentException) {
            return@withContext YouTubeExtractionResult.Error("Age-restricted video cannot be streamed without sign-in.")
        } catch (_: GeographicRestrictionException) {
            return@withContext YouTubeExtractionResult.Error("This video is geo-blocked in your region.")
        } catch (_: PrivateContentException) {
            return@withContext YouTubeExtractionResult.Error("This video is private or requires membership.")
        } catch (_: ContentNotAvailableException) {
            return@withContext YouTubeExtractionResult.Error("Video unavailable, deleted, or restricted by YouTube.")
        } catch (_: ReCaptchaException) {
            "YouTube requested verification (rate limit)."
        } catch (e: IOException) {
            "Network error: ${e.message ?: "timeout"}"
        } catch (e: Throwable) {
            "${e.javaClass.simpleName}: ${e.message ?: "extraction failed"}"
        }

        // Secondary fallback via public Piped API
        val videoId = extractVideoId(url)
        if (!videoId.isNullOrBlank()) {
            tryPipedFallback(videoId)?.let { return@withContext it }
        }

        YouTubeExtractionResult.Error("Failed to resolve YouTube stream ($primaryError)")
    }

    private fun tryPipedFallback(videoId: String): YouTubeExtractionResult.Success? {
        for (base in PIPED_INSTANCES) {
            val result = runCatching {
                val req = OkRequest.Builder()
                    .url("$base/streams/$videoId")
                    .header("User-Agent", CHROME_UA)
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    val title = obj.optString("title").ifBlank { "YouTube Video" }
                    val thumb = obj.optString("thumbnailUrl").takeIf { it.isNotBlank() }
                    val hls = obj.optString("hls")
                    if (hls.isNotBlank()) {
                        return@use YouTubeExtractionResult.Success(
                            videoUrl = hls,
                            separateAudioUrl = null,
                            title = title,
                            thumbnailUrl = thumb,
                            isLive = obj.optBoolean("livestream", false),
                            resolutionLabel = "HLS",
                        )
                    }
                    val streams = obj.optJSONArray("videoStreams") ?: return@use null
                    for (i in 0 until streams.length()) {
                        val s = streams.optJSONObject(i) ?: continue
                        if (!s.optBoolean("videoOnly", true)) {
                            val u = s.optString("url")
                            if (u.isNotBlank()) {
                                return@use YouTubeExtractionResult.Success(
                                    videoUrl = u,
                                    separateAudioUrl = null,
                                    title = title,
                                    thumbnailUrl = thumb,
                                    isLive = false,
                                    resolutionLabel = s.optString("quality").ifBlank { "HD" },
                                )
                            }
                        }
                    }
                    null
                }
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    companion object {
        const val CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        private val YOUTUBE_URL_EXTRACT_REGEX = Regex(
            """https?://(?:www\.|m\.|music\.)?(?:youtube\.com/(?:watch\?[^\s]*v=|shorts/|live/|embed/)|youtu\.be/)[A-Za-z0-9_\-]{6,}[^\s]*""",
            RegexOption.IGNORE_CASE,
        )
        private val VIDEO_ID_REGEX = Regex("""(?:v=|youtu\.be/|shorts/|live/|embed/)([A-Za-z0-9_\-]{11})""")

        private val PIPED_INSTANCES = listOf(
            "https://pipedapi.kavin.rocks",
            "https://pipedapi.adminforge.de",
        )

        fun isYouTubeUrl(url: String): Boolean = YOUTUBE_URL_EXTRACT_REGEX.containsMatchIn(url.trim())

        fun normalizeYouTubeUrl(raw: String): String {
            val found = YOUTUBE_URL_EXTRACT_REGEX.find(raw.trim())?.value ?: raw.trim()
            val id = extractVideoId(found)
            return if (!id.isNullOrBlank()) "https://www.youtube.com/watch?v=$id" else found
        }

        fun extractVideoId(url: String): String? = VIDEO_ID_REGEX.find(url)?.groupValues?.getOrNull(1)
    }
}

private class OkHttpNewPipeDownloader(
    private val client: OkHttpClient,
) : Downloader() {
    override fun execute(request: Request): Response {
        val builder = OkRequest.Builder()
            .url(request.url())
            .header("User-Agent", YouTubeStreamExtractor.CHROME_UA)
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
            return Response(
                resp.code,
                resp.message,
                resp.headers.toMultimap(),
                resp.body?.string(),
                resp.request.url.toString(),
            )
        }
    }
}
