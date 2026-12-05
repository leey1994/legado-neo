package io.legado.neo.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [BookEntity::class, ChapterEntity::class, SourceEntity::class],
    version = 3,
    exportSchema = false
)
abstract class NeoDatabase : RoomDatabase() {

    abstract fun bookDao(): BookDao
    abstract fun chapterDao(): ChapterDao
    abstract fun sourceDao(): SourceDao

    companion object {
        @Volatile
        private var instance: NeoDatabase? = null

        fun get(context: Context): NeoDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                NeoDatabase::class.java,
                "neo.db"
            ).fallbackToDestructiveMigration().build().also { instance = it }
        }
    }
}
