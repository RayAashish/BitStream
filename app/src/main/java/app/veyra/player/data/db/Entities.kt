package app.veyra.player.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playback_records")
data class PlaybackRecordEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val folderPath: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val playCount: Int = 0,
    val decoderMode: String = "HW",
    val decoderModeManual: Boolean = false,
    val audioTrackId: Int = -1,
    val subtitleTrackId: Int = -1,
    val secondarySubtitleTrackId: Int = -1,
    val externalSubtitleUri: String? = null,
    val audioDelayMs: Long = 0L,
    val subtitleDelayMs: Long = 0L,
    val subtitleScale: Float = 1.0f,
    val subtitlePosY: Int = 95,
    val playbackSpeed: Float = 1.0f,
    val aspectMode: String = "FIT",
    val zoomScale: Float = 1.0f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val isCompleted: Boolean = false,
    val mediaType: String = "VIDEO",
    val subtitle: String = "",
    val isLive: Boolean = false,
)

@Entity(tableName = "network_streams")
data class NetworkStreamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val url: String,
    val protocol: String,
    val username: String = "",
    val password: String = "",
    val lastPlayedAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "channels")
data class ChannelEntity(
    @PrimaryKey val url: String,
    val name: String,
    val logoUrl: String = "",
    val groupTitle: String = "",
    val category: String = "Live",
    val sourceId: String = "iptv-org",
    val fetchedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "custom_playlists")
data class CustomPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val url: String,
    val channelCount: Int = 0,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "radio_stations")
data class RadioStationEntity(
    @PrimaryKey val uuid: String,
    val name: String,
    val streamUrl: String,
    val favicon: String = "",
    val country: String = "",
    val countryCode: String = "",
    val tags: String = "",
    val filterBucket: String = "All",
    val votes: Int = 0,
    val fetchedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "recycle_bin")
data class RecycleBinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val originalPath: String,
    val trashPath: String,
    val displayName: String,
    val mimeType: String = "*/*",
    val sizeBytes: Long = 0L,
    val deletedAt: Long = System.currentTimeMillis(),
)
