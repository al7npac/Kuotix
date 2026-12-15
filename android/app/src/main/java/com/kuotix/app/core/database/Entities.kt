package com.kuotix.app.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "exchange_rates")
data class ExchangeRateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val currency: String,
    val source: String,
    val name: String?,
    val buy: Double?,
    val sell: Double?,
    val average: Double,
    val sourceUpdatedAt: String?,
    val fetchedAt: String?
)

@Entity(tableName = "session_state")
data class SessionStateEntity(
    @PrimaryKey val id: Int = 1,
    val userId: Long?,
    val name: String?,
    val email: String?,
    val role: String?,
    val deviceStatus: String?
)