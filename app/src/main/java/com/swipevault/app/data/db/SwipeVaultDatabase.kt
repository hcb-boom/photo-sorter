package com.swipevault.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MediaDecisionEntity::class,
        MediaAnalysisEntity::class,
        CleanupHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SwipeVaultDatabase : RoomDatabase() {
    abstract fun mediaDecisionDao(): MediaDecisionDao
    abstract fun mediaAnalysisDao(): MediaAnalysisDao
    abstract fun cleanupHistoryDao(): CleanupHistoryDao

    companion object {
        fun build(context: Context): SwipeVaultDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                SwipeVaultDatabase::class.java,
                "swipevault_offline.db"
            ).fallbackToDestructiveMigration().build()
        }
    }
}
