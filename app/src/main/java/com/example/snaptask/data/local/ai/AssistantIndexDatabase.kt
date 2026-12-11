package com.example.snaptask.data.local.ai

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Dedicated local Room database holding OCR & multimodal vector index records for
 * SnapTask's on-device AI Photo Assistant (`snaptask_assistant_index.db`).
 *
 * Kept separate from [com.example.snaptask.data.local.AppDatabase] (`snaptask_local.db`)
 * so existing screenshot library and gamification tables remain completely untouched.
 */
@Database(
    entities = [IndexedPhotoEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AssistantIndexDatabase : RoomDatabase() {

    abstract fun indexedPhotoDao(): IndexedPhotoDao

    companion object {
        const val DATABASE_NAME = "snaptask_assistant_index.db"

        /**
         * Additive migration scaffold for future schema extensions without data loss.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_indexed_photos_capturedAtMs ON indexed_photos(capturedAtMs)")
            }
        }

        @Volatile
        private var INSTANCE: AssistantIndexDatabase? = null

        fun getInstance(context: Context): AssistantIndexDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AssistantIndexDatabase::class.java,
                    DATABASE_NAME,
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
