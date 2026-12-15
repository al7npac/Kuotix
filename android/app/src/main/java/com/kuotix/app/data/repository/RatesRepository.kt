package com.kuotix.app.data.repository

import com.kuotix.app.core.database.ExchangeRateDao
import com.kuotix.app.core.database.ExchangeRateEntity
import com.kuotix.app.core.network.KuotixApi
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

data class RatesSyncResult(
    val success: Boolean,
    val fromCache: Boolean = false,
    val message: String? = null
)

@Singleton
class RatesRepository @Inject constructor(
    private val api: KuotixApi,
    private val dao: ExchangeRateDao
) {
    fun observeRates(): Flow<List<ExchangeRateEntity>> = dao.observeAll()

    suspend fun getRates(): List<ExchangeRateEntity> = dao.getAll()

    suspend fun refreshRates(): RatesSyncResult {
        return try {
            val response = api.getRates()
            if (response.isSuccessful) {
                val body = response.body()
                val items = body?.rates.orEmpty().map {
                    ExchangeRateEntity(
                        currency = it.currency,
                        source = it.source,
                        name = it.name,
                        buy = it.buy,
                        sell = it.sell,
                        average = it.average,
                        sourceUpdatedAt = it.sourceUpdatedAt,
                        fetchedAt = it.fetchedAt
                    )
                }
                // Keep latest per currency/source (API already does, but be safe)
                val latest = items.groupBy { it.currency + "|" + it.source }
                    .values.mapNotNull { g -> g.firstOrNull() }
                if (latest.isNotEmpty()) {
                    dao.replaceAll(latest)
                }
                RatesSyncResult(success = true)
            } else {
                val cached = dao.getAll()
                if (cached.isNotEmpty()) {
                    RatesSyncResult(success = false, fromCache = true, message = "No se pudo actualizar. Mostrando última tasa guardada.")
                } else {
                    RatesSyncResult(success = false, message = "No se pudieron cargar las tasas.")
                }
            }
        } catch (e: Exception) {
            val cached = dao.getAll()
            if (cached.isNotEmpty()) {
                RatesSyncResult(success = false, fromCache = true, message = "Sin conexión. Mostrando última tasa guardada.")
            } else {
                RatesSyncResult(success = false, message = "Sin conexión y no hay tasas guardadas.")
            }
        }
    }
}