package com.downtify.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter
    fun fromPlaylistSource(source: PlaylistSource): String = source.name

    @TypeConverter
    fun toPlaylistSource(value: String): PlaylistSource = PlaylistSource.valueOf(value)
}

@Database(
    entities = [
        SongEntity::class,
        ArtistEntity::class,
        SongArtistEntity::class,
        PlaylistEntity::class,
        PlaylistEntryEntity::class,
        LikeEntity::class,
        PlayEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class DowntifyDatabase : RoomDatabase() {
    abstract fun dao(): DowntifyDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE plays ADD COLUMN durationPlayedMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var instance: DowntifyDatabase? = null

        fun getInstance(context: Context): DowntifyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DowntifyDatabase::class.java,
                    "downtify.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
