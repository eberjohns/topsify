package com.downtify.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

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
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class DowntifyDatabase : RoomDatabase() {
    abstract fun dao(): DowntifyDao

    companion object {
        @Volatile
        private var instance: DowntifyDatabase? = null

        fun getInstance(context: Context): DowntifyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DowntifyDatabase::class.java,
                    "downtify.db"
                ).build().also { instance = it }
            }
        }
    }
}
