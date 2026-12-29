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
        RadioStationEntity::class,
        RecycleBinEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class VeyraDatabase : RoomDatabase() {
    abstract fun playbackDao(): PlaybackDao
    abstract fun networkStreamDao(): NetworkStreamDao
    abstract fun channelDao(): ChannelDao
    abstract fun customPlaylistDao(): CustomPlaylistDao
    abstract fun radioStationDao(): RadioStationDao
    abstract fun recycleBinDao(): RecycleBinDao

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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `playback_records` ADD COLUMN `mediaType` TEXT NOT NULL DEFAULT 'VIDEO'")
                db.execSQL("ALTER TABLE `playback_records` ADD COLUMN `subtitle` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `playback_records` ADD COLUMN `isLive` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `radio_stations` (
                        `uuid` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `favicon` TEXT NOT NULL,
                        `country` TEXT NOT NULL,
                        `countryCode` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `filterBucket` TEXT NOT NULL,
                        `votes` INTEGER NOT NULL,
                        `fetchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`uuid`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recycle_bin` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `originalPath` TEXT NOT NULL,
                        `trashPath` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `sizeBytes` INTEGER NOT NULL,
                        `deletedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `playback_records` ADD COLUMN `decoderModeManual` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }
    }
}
