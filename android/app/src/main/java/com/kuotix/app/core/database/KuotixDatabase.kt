package com.kuotix.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ExchangeRateEntity::class, SessionStateEntity::class, CategoryEntity::class, TransactionEntity::class],
    version = 2,
    exportSchema = false
)
abstract class KuotixDatabase : RoomDatabase() {
    abstract fun exchangeRateDao(): ExchangeRateDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
}