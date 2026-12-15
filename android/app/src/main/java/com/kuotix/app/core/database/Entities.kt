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

@Entity(
    tableName = "categories",
    indices = [Index("uuid", unique = true), Index("updatedAt")]
)
data class CategoryEntity(
    @PrimaryKey val uuid: String,
    val name: String,
    val kind: String, // income | expense
    val updatedAt: String,
    val deletedAt: String? = null,
    val pendingSync: Boolean = true
)

@Entity(
    tableName = "transactions",
    indices = [Index("uuid", unique = true), Index("updatedAt"), Index("occurredAt"), Index("pendingSync")]
)
data class TransactionEntity(
    @PrimaryKey val uuid: String,
    val type: String, // income | expense
    val amount: String, // decimal string
    val currency: String,
    val rateUsed: String,
    val categoryUuid: String? = null,
    val note: String? = null,
    val occurredAt: String,
    val updatedAt: String,
    val deletedAt: String? = null,
    val pendingSync: Boolean = true
)