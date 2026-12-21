package app.veyra.player.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [PlaybackRecordEntity::class, NetworkStreamEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class VeyraDatabase : RoomDatabase() {
    abstract fun playbackDao(): PlaybackDao
    abstract fun networkStreamDao(): NetworkStreamDao
}
