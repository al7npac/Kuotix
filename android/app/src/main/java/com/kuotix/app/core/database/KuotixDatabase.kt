package com.kuotix.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ExchangeRateEntity::class, SessionStateEntity::class],
    version = 1,
    exportSchema = false
)
abstract class KuotixDatabase : RoomDatabase() {
    abstract fun exchangeRateDao(): ExchangeRateDao
}