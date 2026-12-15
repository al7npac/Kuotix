package com.kuotix.app.data.repository

import com.kuotix.app.core.network.CreateDebtRequest
import com.kuotix.app.core.network.DebtDto
import com.kuotix.app.core.network.KuotixApi
import com.kuotix.app.core.network.PayInstallmentRequest
import com.kuotix.app.core.network.apiErrorMessage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DebtsRepository @Inject constructor(
    private val api: KuotixApi
) {
    suspend fun listDebts(): Result<List<DebtDto>> = runCatching {
        val resp = api.getDebts()
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudieron cargar las deudas"))
        resp.body()?.debts ?: emptyList()
    }

    suspend fun getDebt(uuid: String): Result<DebtDto> = runCatching {
        val resp = api.getDebt(uuid)
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo cargar la deuda"))
        resp.body()?.debt ?: error("Respuesta inválida")
    }

    suspend fun createDebt(request: CreateDebtRequest): Result<DebtDto> = runCatching {
        val resp = api.createDebt(request)
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo crear la deuda"))
        resp.body()?.debt ?: error("Respuesta inválida")
    }

    suspend fun payInstallment(
        debtUuid: String,
        installmentUuid: String,
        amount: String? = null,
        currency: String? = null,
        rateUsed: String? = null
    ): Result<DebtDto> = runCatching {
        val resp = api.payDebtInstallment(
            debtUuid,
            installmentUuid,
            PayInstallmentRequest(amount = amount, currency = currency, rateUsed = rateUsed)
        )
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo registrar el pago"))
        resp.body()?.debt ?: error("Respuesta inválida")
    }
}