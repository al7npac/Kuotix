package com.kuotix.app.data.repository

import android.content.Context
import com.kuotix.app.core.database.CategoryDao
import com.kuotix.app.core.database.CategoryEntity
import com.kuotix.app.core.database.TransactionDao
import com.kuotix.app.core.database.TransactionEntity
import com.kuotix.app.core.network.SupabaseRestApi
import com.kuotix.app.core.network.SyncCategoryDto
import com.kuotix.app.core.network.SyncPullRpcArgs
import com.kuotix.app.core.network.SyncPushRpcArgs
import com.kuotix.app.core.network.SyncTransactionDto
import com.kuotix.app.core.network.apiErrorMessage
import com.kuotix.app.core.security.SessionStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionsRepository @Inject constructor(
    private val api: SupabaseRestApi,
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao,
    private val sessionStore: SessionStore,
    @ApplicationContext private val context: Context
) {
    fun observeCategories(): Flow<List<CategoryEntity>> = categoryDao.observeActive()
    fun observeTransactions(type: String? = null): Flow<List<TransactionEntity>> = transactionDao.observeFiltered(type)
    fun observeRecentTransactions(limit: Int = 10): Flow<List<TransactionEntity>> = transactionDao.observeRecent(limit)

    suspend fun saveCategory(name: String, kind: String, existingUuid: String? = null) {
        val now = Instant.now().toString()
        val existing = existingUuid?.let { categoryDao.getByUuid(it) }
        val entity = CategoryEntity(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            name = name.trim(),
            kind = kind,
            updatedAt = now,
            deletedAt = existing?.deletedAt,
            pendingSync = true
        )
        categoryDao.upsert(entity)
    }

    suspend fun saveTransaction(
        uuid: String? = null,
        type: String,
        amount: String,
        currency: String,
        rateUsed: String,
        categoryUuid: String?,
        note: String?,
        occurredAtIso: String
    ) {
        val now = Instant.now().toString()
        val existing = uuid?.let { transactionDao.getByUuid(it) }
        val entity = TransactionEntity(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            type = type,
            amount = amount,
            currency = currency,
            rateUsed = rateUsed,
            categoryUuid = categoryUuid,
            note = note?.takeIf { it.isNotBlank() },
            occurredAt = occurredAtIso,
            updatedAt = now,
            deletedAt = existing?.deletedAt,
            pendingSync = true
        )
        transactionDao.upsert(entity)
    }

    suspend fun deleteTransaction(uuid: String) {
        val existing = transactionDao.getByUuid(uuid) ?: return
        transactionDao.upsert(existing.copy(deletedAt = Instant.now().toString(), updatedAt = Instant.now().toString(), pendingSync = true))
    }

    suspend fun syncPending(): Result<Unit> {
        return try {
            val pendingCategories = categoryDao.getPendingSync()
            val pendingTx = transactionDao.getPendingSync()

            if (pendingCategories.isNotEmpty() || pendingTx.isNotEmpty()) {
                val req = SyncPushRpcArgs(
                    pCategories = pendingCategories.map {
                        SyncCategoryDto(it.uuid, it.name, it.kind, it.updatedAt, it.deletedAt)
                    },
                    pTransactions = pendingTx.map {
                        SyncTransactionDto(it.uuid, it.type, it.amount, it.currency, it.rateUsed, it.categoryUuid, it.note, it.occurredAt, it.updatedAt, it.deletedAt)
                    }
                )
                val pushResp = api.syncPush(req)
                if (pushResp.isSuccessful) {
                    if (pendingCategories.isNotEmpty()) categoryDao.markSynced(pendingCategories.map { it.uuid })
                    if (pendingTx.isNotEmpty()) transactionDao.markSynced(pendingTx.map { it.uuid })
                } else {
                    if (pushResp.code() == 401) sessionStore.clearSession()
                    return Result.failure(RuntimeException(pushResp.apiErrorMessage("No se pudo enviar la sincronización")))
                }
            }

            val since = getLastSyncAt()
            val pullResp = api.syncPull(SyncPullRpcArgs(pSince = since))
            if (pullResp.isSuccessful) {
                val body = pullResp.body()
                if (body != null) {
                    val cats = body.categories.map {
                        CategoryEntity(it.uuid, it.name, it.kind, it.updatedAt, it.deletedAt, pendingSync = false)
                    }
                    val txs = body.transactions.map {
                        TransactionEntity(it.uuid, it.type, it.amount, it.currency, it.rateUsed, it.categoryUuid, it.note, it.occurredAt, it.updatedAt, it.deletedAt, pendingSync = false)
                    }
                    cats.forEach { remote ->
                        val local = categoryDao.getByUuid(remote.uuid)
                        if (local == null || (!local.pendingSync && (local.updatedAt <= remote.updatedAt))) {
                            categoryDao.upsert(remote)
                        }
                    }
                    txs.forEach { remote ->
                        val local = transactionDao.getByUuid(remote.uuid)
                        if (local == null || (!local.pendingSync && (local.updatedAt <= remote.updatedAt))) {
                            transactionDao.upsert(remote)
                        }
                    }
                    body.serverTime?.let { saveLastSyncAt(it) }
                }
                Result.success(Unit)
            } else {
                Result.failure(RuntimeException(pullResp.apiErrorMessage("No se pudo obtener cambios del servidor")))
            }
        } catch (e: IOException) {
            Result.failure(RuntimeException("Sin conexión", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun prefs() = context.getSharedPreferences("kuotix_sync", Context.MODE_PRIVATE)
    private fun getLastSyncAt(): String? = prefs().getString("last_sync_at", null)
    private fun saveLastSyncAt(value: String) { prefs().edit().putString("last_sync_at", value).apply() }

    companion object {
        fun nowIso(): String = Instant.now().toString()
        fun todayIso(): String = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toString()
    }
}
