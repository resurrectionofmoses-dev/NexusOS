package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.AuditLogRecord
import com.example.model.CustomIsoRecord
import com.example.model.IsoRecord
import com.example.model.SnapshotRecord
import com.example.model.SystemHealthMetricEntity

@Database(
    entities = [
        IsoRecord::class,
        SnapshotRecord::class,
        AuditLogRecord::class,
        CustomIsoRecord::class,
        SystemHealthMetricEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun isoDao(): IsoDao
    abstract fun snapshotDao(): SnapshotDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun customIsoDao(): CustomIsoDao
    abstract fun systemHealthMetricDao(): SystemHealthMetricDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "nexus_os.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
