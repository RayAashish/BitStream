package app.veyra.player.data.sports

import app.veyra.player.data.iptv.M3uParser
import app.veyra.player.data.model.LiveMatchScore
import app.veyra.player.data.model.SportStreamItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Legal, zero-API-key Live Sports Hub (Cricket, Football, Basketball, Tennis, Motorsport, Combat):
 * - Live scoreboards via public ESPN JSON scoreboard feeds
 * - Free public live sports IPTV channels via iptv-org categories/sports.m3u
 */
class SportsRepository(
    private val httpClient: OkHttpClient,
) {
    private val _scores = MutableStateFlow<List<LiveMatchScore>>(emptyList())
    val scores: StateFlow<List<LiveMatchScore>> = _scores.asStateFlow()

    private val _streams = MutableStateFlow<List<SportStreamItem>>(emptyList())
    val streams: StateFlow<List<SportStreamItem>> = _streams.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var loadedOnce = false

    suspend fun ensureLoaded() {
        if (!loadedOnce || (_scores.value.isEmpty() && _streams.value.isEmpty())) {
            refreshAll()
        }
    }

    suspend fun refreshAll() = withContext(Dispatchers.IO) {
        _isLoading.value = true
        _errorMessage.value = null
        try {
            val fetchedScores = mutableListOf<LiveMatchScore>()
            for ((sport, league, url) in SCOREBOARD_FEEDS) {
                runCatching {
                    val body = fetchText(url)
                    fetchedScores += parseEspnScoreboard(body, sport, league)
                }
            }
            _scores.value = fetchedScores.sortedByDescending { it.isLive }

            val sportsM3u = runCatching { fetchText(SPORTS_M3U_URL) }.getOrNull()
            if (!sportsM3u.isNullOrBlank()) {
                val parsed = M3uParser.parse(sportsM3u, "Sports", "iptv-sports", maxChannels = 220)
                _streams.value = parsed.map { ch ->
                    SportStreamItem(
                        url = ch.url,
                        name = ch.name,
                        logoUrl = ch.logoUrl,
                        sportTag = classifySport(ch.name, ch.groupTitle),
                    )
                }
                loadedOnce = true
            } else if (fetchedScores.isEmpty()) {
                _errorMessage.value = "Could not load sports feeds. Check your connection."
            }
        } catch (e: Throwable) {
            _errorMessage.value = e.message ?: "Failed to refresh sports"
        } finally {
            _isLoading.value = false
        }
    }

    fun addCustomSportsStream(name: String, url: String, sportTag: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        val item = SportStreamItem(
            url = cleanUrl,
            name = name.trim().ifBlank { cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Sports Stream" } },
            logoUrl = "",
            sportTag = sportTag,
        )
        _streams.value = listOf(item) + _streams.value.filterNot { it.url == cleanUrl }
    }

    private fun parseEspnScoreboard(jsonText: String, sport: String, league: String): List<LiveMatchScore> {
        val root = JSONObject(jsonText)
        val events = root.optJSONArray("events") ?: return emptyList()
        val out = ArrayList<LiveMatchScore>(minOf(events.length(), 10))
        for (i in 0 until minOf(events.length(), 10)) {
            val ev = events.optJSONObject(i) ?: continue
            val comps = ev.optJSONArray("competitions") ?: continue
            val comp = comps.optJSONObject(0) ?: continue
            val competitors = comp.optJSONArray("competitors") ?: continue
            if (competitors.length() < 2) continue

            val c0 = competitors.optJSONObject(0) ?: continue
            val c1 = competitors.optJSONObject(1) ?: continue
            val home = c0.optJSONObject("team")
            val away = c1.optJSONObject("team")
            val statusObj = ev.optJSONObject("status")
            val statusType = statusObj?.optJSONObject("type")
            val state = statusType?.optString("state").orEmpty()
            val detail = statusType?.optString("shortDetail").orEmpty()
                .ifBlank { statusType?.optString("description").orEmpty() }

            out.add(
                LiveMatchScore(
                    id = "${sport}_${ev.optString("id")}",
                    sport = sport,
                    league = league,
                    title = ev.optString("shortName").ifBlank { ev.optString("name") },
                    homeName = home?.optString("shortDisplayName").orEmpty().ifBlank { home?.optString("name").orEmpty() },
                    homeScore = c0.optString("score"),
                    awayName = away?.optString("shortDisplayName").orEmpty().ifBlank { away?.optString("name").orEmpty() },
                    awayScore = c1.optString("score"),
                    statusText = detail.ifBlank { if (state == "in") "LIVE" else "Upcoming" },
                    isLive = state.equals("in", ignoreCase = true),
                )
            )
        }
        return out
    }

    private fun classifySport(name: String, group: String): String {
        val text = "$name $group".lowercase()
        return when {
            text.contains("cricket") || text.contains("ipl") || text.contains("psl") || text.contains("ptv sport") || text.contains("willow") -> "Cricket"
            text.contains("football") || text.contains("soccer") || text.contains("liga") || text.contains("uefa") || text.contains("fifa") || text.contains("bein") -> "Football"
            text.contains("nba") || text.contains("basket") -> "Basketball"
            text.contains("tennis") || text.contains("atp") || text.contains("wta") -> "Tennis"
            text.contains("f1") || text.contains("formula") || text.contains("moto") || text.contains("racing") || text.contains("auto") -> "Motorsport"
            text.contains("ufc") || text.contains("mma") || text.contains("box") || text.contains("wwe") || text.contains("fight") -> "Combat"
            else -> "Football"
        }
    }

    private fun fetchText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "BitStream/1.3.0 Android")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    companion object {
        private const val SPORTS_M3U_URL = "https://iptv-org.github.io/iptv/categories/sports.m3u"
        private val SCOREBOARD_FEEDS = listOf(
            Triple("Football", "Premier League", "https://site.api.espn.com/apis/site/v2/sports/soccer/eng.1/scoreboard"),
            Triple("Football", "UCL", "https://site.api.espn.com/apis/site/v2/sports/soccer/uefa.champions/scoreboard"),
            Triple("Football", "La Liga", "https://site.api.espn.com/apis/site/v2/sports/soccer/esp.1/scoreboard"),
            Triple("Basketball", "NBA", "https://site.api.espn.com/apis/site/v2/sports/basketball/nba/scoreboard"),
            Triple("Cricket", "International", "https://site.api.espn.com/apis/site/v2/sports/cricket/8676/scoreboard"),
        )
    }
}
