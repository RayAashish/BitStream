package app.veyra.player.data.radio

import app.veyra.player.data.db.RadioStationDao
import app.veyra.player.data.db.RadioStationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

/**
 * Free, zero-API-key live radio directory powered by Radio Browser API
 * (de1 mirror with automatic fallback to nl1 mirror), cached in Room.
 */
class RadioRepository(
    private val radioDao: RadioStationDao,
    private val httpClient: OkHttpClient,
) {
    val stations: Flow<List<RadioStationEntity>> = radioDao.observeAll()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    suspend fun ensureLoaded() {
        val count = withContext(Dispatchers.IO) { radioDao.count() }
        if (count == 0) refreshStations()
    }

    suspend fun refreshStations(): Int = withContext(Dispatchers.IO) {
        _isLoading.value = true
        _errorMessage.value = null
        try {
            val queries = listOf(
                "India" to "bycountrycodeexact/IN?limit=50&order=clickcount&reverse=true&hidebroken=true",
                "Nepal" to "bycountrycodeexact/NP?limit=40&order=clickcount&reverse=true&hidebroken=true",
                "News" to "bytag/news?limit=40&order=clickcount&reverse=true&hidebroken=true",
                "Music" to "bytag/pop?limit=40&order=clickcount&reverse=true&hidebroken=true",
                "Lo-fi" to "bytag/lofi?limit=35&order=clickcount&reverse=true&hidebroken=true",
                "Sports" to "bytag/sports?limit=30&order=clickcount&reverse=true&hidebroken=true",
            )
            val collected = LinkedHashMap<String, RadioStationEntity>()
            var anyOk = false

            for ((bucket, path) in queries) {
                val json = fetchWithFallback(path)
                if (json != null) {
                    anyOk = true
                    parseStations(json, bucket).forEach { station ->
                        collected.putIfAbsent(station.uuid, station)
                    }
                }
            }

            if (anyOk && collected.isNotEmpty()) {
                radioDao.clearAll()
                radioDao.upsertAll(collected.values.toList())
            } else if (!anyOk) {
                _errorMessage.value = "Could not reach Radio Browser directory. Check internet connection."
            }
            collected.size
        } catch (e: Throwable) {
            _errorMessage.value = e.message ?: "Failed to load radio stations"
            0
        } finally {
            _isLoading.value = false
        }
    }

    private fun fetchWithFallback(endpoint: String): String? {
        for (base in MIRRORS) {
            val res = runCatching {
                val req = Request.Builder()
                    .url("$base/json/stations/$endpoint")
                    .header("User-Agent", "BitStream/1.2.0 Android")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.string() else null
                }
            }.getOrNull()
            if (!res.isNullOrBlank()) return res
        }
        return null
    }

    private fun parseStations(jsonText: String, bucket: String): List<RadioStationEntity> {
        val arr = runCatching { JSONArray(jsonText) }.getOrNull() ?: return emptyList()
        val out = ArrayList<RadioStationEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val url = obj.optString("url_resolved").ifBlank { obj.optString("url") }.trim()
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) continue
            val uuid = obj.optString("stationuuid").ifBlank { url }
            val name = obj.optString("name").trim().ifBlank { continue }
            out.add(
                RadioStationEntity(
                    uuid = uuid,
                    name = name,
                    streamUrl = url,
                    favicon = obj.optString("favicon").trim(),
                    country = obj.optString("country").trim(),
                    countryCode = obj.optString("countrycode").trim(),
                    tags = obj.optString("tags").trim(),
                    filterBucket = bucket,
                    votes = obj.optInt("votes", 0),
                    fetchedAt = System.currentTimeMillis(),
                )
            )
        }
        return out
    }

    companion object {
        private val MIRRORS = listOf(
            "https://de1.api.radio-browser.info",
            "https://nl1.api.radio-browser.info",
            "https://fr1.api.radio-browser.info",
        )
    }
}
