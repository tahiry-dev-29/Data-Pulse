package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [DailyTrafficEntity::class], version = 1, exportSchema = false)
abstract class DataPulseDatabase : RoomDatabase() {
    abstract fun trafficDao(): TrafficDao

    companion object {
        private const val DB_NAME = "datapulse.db"

        fun create(context: Context): DataPulseDatabase = Room.databaseBuilder(
            context.applicationContext,
            DataPulseDatabase::class.java,
            DB_NAME
        ).build()
    }
}
