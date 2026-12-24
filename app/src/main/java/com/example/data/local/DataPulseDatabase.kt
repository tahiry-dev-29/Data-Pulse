package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [DailyTrafficEntity::class], version = 2, exportSchema = false)
abstract class DataPulseDatabase : RoomDatabase() {
    abstract fun trafficDao(): TrafficDao

    companion object {
        private const val DB_NAME = "datapulse.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE daily_traffic ADD COLUMN hotspotRxBytes INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE daily_traffic ADD COLUMN hotspotTxBytes INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun create(context: Context): DataPulseDatabase = Room.databaseBuilder(
            context.applicationContext,
            DataPulseDatabase::class.java,
            DB_NAME
        )
            .addMigrations(MIGRATION_1_2)
            .build()
    }
}
