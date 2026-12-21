package app.veyra.player.data.media

import app.veyra.player.engine.TrackInfo
import java.util.Locale
import java.util.TimeZone

/**
 * VLC-style automatic preferred audio language resolver using device TimeZone & Locale,
 * with manual override support from Settings.
 */
object AudioLanguageResolver {
    val languageOptions: List<Pair<String, String>> = listOf(
        "auto" to "Auto (Device locale / timezone)",
        "hi" to "Hindi (hi / hin)",
        "ne" to "Nepali (ne / nep)",
        "en" to "English (en / eng)",
        "ta" to "Tamil (ta / tam)",
        "te" to "Telugu (te / tel)",
        "bn" to "Bengali (bn / ben)",
        "mr" to "Marathi (mr / mar)",
        "ur" to "Urdu (ur / urd)",
        "es" to "Spanish (es / spa)",
        "fr" to "French (fr / fra)",
        "de" to "German (de / deu)",
        "ja" to "Japanese (ja / jpn)",
        "ko" to "Korean (ko / kor)",
        "ar" to "Arabic (ar / ara)",
    )

    private val isoAliases: Map<String, List<String>> = mapOf(
        "hi" to listOf("hi", "hin", "hindi"),
        "ne" to listOf("ne", "nep", "nepali"),
        "en" to listOf("en", "eng", "english"),
        "ta" to listOf("ta", "tam", "tamil"),
        "te" to listOf("te", "tel", "telugu"),
        "bn" to listOf("bn", "ben", "bengali", "bangla"),
        "mr" to listOf("mr", "mar", "marathi"),
        "ur" to listOf("ur", "urd", "urdu"),
        "es" to listOf("es", "spa", "spanish"),
        "fr" to listOf("fr", "fra", "fre", "french"),
        "de" to listOf("de", "deu", "ger", "german"),
        "ja" to listOf("ja", "jpn", "japanese"),
        "ko" to listOf("ko", "kor", "korean"),
        "ar" to listOf("ar", "ara", "arabic"),
        "pt" to listOf("pt", "por", "portuguese"),
        "ru" to listOf("ru", "rus", "russian"),
        "zh" to listOf("zh", "zho", "chi", "mandarin", "chinese"),
    )

    fun preferredCodes(preference: String): List<String> {
        if (preference != "auto" && preference.isNotBlank()) {
            return listOf(preference.lowercase()) + if (preference != "en") listOf("en") else emptyList()
        }
        val tz = TimeZone.getDefault().id.lowercase()
        val sysLang = Locale.getDefault().language.lowercase()
        val regionCodes = when {
            tz.contains("kolkata") || tz.contains("calcutta") -> listOf("hi", "ta", "te", "bn", "mr", "en")
            tz.contains("kathmandu") || tz.contains("katmandu") -> listOf("ne", "hi", "en")
            tz.contains("dhaka") -> listOf("bn", "hi", "en")
            tz.contains("karachi") -> listOf("ur", "hi", "en")
            tz.contains("tokyo") -> listOf("ja", "en")
            tz.contains("seoul") -> listOf("ko", "en")
            tz.contains("madrid") || tz.contains("mexico") || tz.contains("bogota") -> listOf("es", "en")
            tz.contains("paris") -> listOf("fr", "en")
            tz.contains("berlin") -> listOf("de", "en")
            tz.contains("dubai") || tz.contains("riyadh") || tz.contains("cairo") -> listOf("ar", "en")
            tz.contains("shanghai") || tz.contains("taipei") -> listOf("zh", "en")
            tz.contains("moscow") -> listOf("ru", "en")
            tz.contains("sao_paulo") || tz.contains("lisbon") -> listOf("pt", "en")
            else -> emptyList()
        }
        return buildList {
            if (sysLang.isNotBlank()) add(sysLang)
            regionCodes.forEach { if (it !in this) add(it) }
            if ("en" !in this) add("en")
        }
    }

    fun pickBestTrack(tracks: List<TrackInfo>, preference: String): TrackInfo? {
        if (tracks.size < 2) return null
        val priority = preferredCodes(preference)
        for (code in priority) {
            val aliases = isoAliases[code] ?: listOf(code)
            val match = tracks.firstOrNull { tr ->
                val lang = tr.language.lowercase()
                val title = tr.title.lowercase()
                aliases.any { alias -> lang == alias || lang.startsWith(alias) || title.contains(alias) }
            }
            if (match != null) return match
        }
        return null
    }
}
