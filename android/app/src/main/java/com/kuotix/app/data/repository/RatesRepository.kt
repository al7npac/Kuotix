package com.kuotix.app.data.repository

import com.kuotix.app.core.database.ExchangeRateDao
import com.kuotix.app.core.database.ExchangeRateEntity
import com.kuotix.app.core.network.SupabaseRestApi
import com.kuotix.app.core.network.apiErrorMessage
import com.kuotix.app.core.security.SessionStore
import kotlinx.coroutines.flow.Flow
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class RatesSyncResult(
    val success: Boolean,
    val fromCache: Boolean = false,
    val message: String? = null
)

@Singleton
class RatesRepository @Inject constructor(
    private val api: SupabaseRestApi,
    private val dao: ExchangeRateDao,
    private val sessionStore: SessionStore
) {
    fun observeRates(): Flow<List<ExchangeRateEntity>> = dao.observeAll()

    suspend fun getRates(): List<ExchangeRateEntity> = dao.getAll()

    suspend fun refreshRates(): RatesSyncResult {
        return try {
            val response = api.getExchangeRates()
            if (response.isSuccessful) {
                val items = response.body().orEmpty().map {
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
                val latest = items.groupBy { it.currency + "|" + it.source }
                    .values.mapNotNull { g -> g.firstOrNull() }
                if (latest.isNotEmpty()) {
                    dao.replaceAll(latest)
                }
                RatesSyncResult(success = true)
            } else {
                if (response.code() == 401) {
                    sessionStore.clearSession()
                    return RatesSyncResult(success = false, message = "Sesión expirada. Inicia sesión nuevamente.")
                }
                val cached = dao.getAll()
                if (cached.isNotEmpty()) {
                    RatesSyncResult(success = false, fromCache = true, message = "No se pudo actualizar (${response.code()}). Mostrando última tasa guardada.")
                } else {
                    RatesSyncResult(success = false, message = response.apiErrorMessage("No se pudieron cargar las tasas"))
                }
            }
        } catch (e: Exception) {
            val cached = dao.getAll()
            if (cached.isNotEmpty()) {
                RatesSyncResult(success = false, fromCache = true, message = "Sin conexión. Mostrando última tasa guardada.")
            } else {
                val msg = if (e is IOException) "Sin conexión y no hay tasas guardadas." else "Error al cargar tasas: ${e.message ?: "desconocido"}"
                RatesSyncResult(success = false, message = msg)
            }
        }
    }
}
