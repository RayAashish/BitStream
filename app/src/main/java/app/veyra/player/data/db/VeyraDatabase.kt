package app.veyra.player.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlaybackRecordEntity::class,
        NetworkStreamEntity::class,
        ChannelEntity::class,
        CustomPlaylistEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class VeyraDatabase : RoomDatabase() {
    abstract fun playbackDao(): PlaybackDao
    abstract fun networkStreamDao(): NetworkStreamDao
    abstract fun channelDao(): ChannelDao
    abstract fun customPlaylistDao(): CustomPlaylistDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `channels` (
                        `url` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `logoUrl` TEXT NOT NULL,
                        `groupTitle` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `sourceId` TEXT NOT NULL,
                        `fetchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`url`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_playlists` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `channelCount` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
