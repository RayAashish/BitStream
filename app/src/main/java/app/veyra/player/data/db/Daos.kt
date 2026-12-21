package app.veyra.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaybackDao {
    @Query("SELECT * FROM playback_records ORDER BY lastPlayedAt DESC")
    fun observeAll(): Flow<List<PlaybackRecordEntity>>

    @Query("SELECT * FROM playback_records WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 10")
    fun observeRecent(): Flow<List<PlaybackRecordEntity>>

    @Query("SELECT * FROM playback_records WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): PlaybackRecordEntity?

    @Upsert
    suspend fun upsert(record: PlaybackRecordEntity)

    @Query("UPDATE playback_records SET positionMs = 0, isCompleted = 0 WHERE uri = :uri")
    suspend fun resetProgress(uri: String)

    @Query("UPDATE playback_records SET isCompleted = :completed, positionMs = CASE WHEN :completed THEN durationMs ELSE 0 END WHERE uri = :uri")
    suspend fun setCompleted(uri: String, completed: Boolean)

    @Query("DELETE FROM playback_records WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("DELETE FROM playback_records")
    suspend fun clearAll()
}

@Dao
interface NetworkStreamDao {
    @Query("SELECT * FROM network_streams ORDER BY lastPlayedAt DESC, addedAt DESC")
    fun observeAll(): Flow<List<NetworkStreamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(stream: NetworkStreamEntity): Long

    @Query("UPDATE network_streams SET lastPlayedAt = :timestamp WHERE id = :id")
    suspend fun touchPlayed(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM network_streams WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ChannelDao {
    @Query("SELECT * FROM channels ORDER BY name ASC")
    fun observeAll(): Flow<List<ChannelEntity>>

    @Query("SELECT COUNT(*) FROM channels")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(channels: List<ChannelEntity>)

    @Query("DELETE FROM channels WHERE sourceId = :sourceId")
    suspend fun deleteBySource(sourceId: String)

    @Query("DELETE FROM channels")
    suspend fun clearAll()
}

@Dao
interface CustomPlaylistDao {
    @Query("SELECT * FROM custom_playlists ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<CustomPlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playlist: CustomPlaylistEntity): Long

    @Query("UPDATE custom_playlists SET channelCount = :count WHERE id = :id")
    suspend fun updateCount(id: Long, count: Int)

    @Query("DELETE FROM custom_playlists WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface RadioStationDao {
    @Query("SELECT * FROM radio_stations ORDER BY votes DESC, name ASC")
    fun observeAll(): Flow<List<RadioStationEntity>>

    @Query("SELECT COUNT(*) FROM radio_stations")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(stations: List<RadioStationEntity>)

    @Query("DELETE FROM radio_stations")
    suspend fun clearAll()
}

@Dao
interface RecycleBinDao {
    @Query("SELECT * FROM recycle_bin ORDER BY deletedAt DESC")
    fun observeAll(): Flow<List<RecycleBinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: RecycleBinEntity): Long

    @Query("DELETE FROM recycle_bin WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recycle_bin")
    suspend fun clearAll()
}
