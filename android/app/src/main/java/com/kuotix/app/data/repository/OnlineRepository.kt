package com.kuotix.app.data.repository

import com.kuotix.app.core.network.AdminListDevicesArgs
import com.kuotix.app.core.network.AdminSetDeviceStatusArgs
import com.kuotix.app.core.network.AdminUserDto
import com.kuotix.app.core.network.CollectSalaryArg
import com.kuotix.app.core.network.DashboardDto
import com.kuotix.app.core.network.DolarApi
import com.kuotix.app.core.network.DeviceDto
import com.kuotix.app.core.network.DebtMutationResponse
import com.kuotix.app.core.network.DebtPaymentDto
import com.kuotix.app.core.network.FixedSalaryDto
import com.kuotix.app.core.network.PayInstallmentArgs
import com.kuotix.app.core.network.PayInstallmentResponse
import com.kuotix.app.core.network.ProfileDto
import com.kuotix.app.core.network.RateDto
import com.kuotix.app.core.network.RateInputDto
import com.kuotix.app.core.network.RpcPayloadArg
import com.kuotix.app.core.network.SupabaseRestApi
import com.kuotix.app.core.network.TransactionDto
import com.kuotix.app.core.network.UpsertRatesArg
import com.kuotix.app.core.network.UuidArg
import com.kuotix.app.core.network.apiErrorMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OnlineRepository @Inject constructor(
    private val api: SupabaseRestApi,
    private val dolarApi: DolarApi,
    private val json: Json
) {
    suspend fun getDashboard(): Result<DashboardDto> = runCatching {
        val resp = api.getDashboard()
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudieron cargar tus datos"))
        resp.body() ?: error("Respuesta vacía del servidor")
    }

    /** Reads live rates from https://ve.dolarapi.com and persists them in Supabase (no manual editing). */
    suspend fun refreshRates(): Result<List<RateDto>> = runCatching {
        val dolares = dolarApi.getDolares()
        if (!dolares.isSuccessful) error("No se pudieron obtener las tasas de ve.dolarapi.com (${dolares.code()})")
        val cotizaciones = dolarApi.getCotizaciones()
        val items = mutableMapOf<String, RateInputDto>()
        listOfNotNull(
            dolares.body()?.string(),
            if (cotizaciones.isSuccessful) cotizaciones.body()?.string() else null
        ).flatMap { parseRateArray(it) }
            .forEach { item ->
                val key = "${item.moneda.uppercase()}|${item.fuente.lowercase()}"
                if (!items.containsKey(key)) items[key] = item
            }
        if (items.isEmpty()) error("ve.dolarapi.com no devolvió cotizaciones válidas")
        val upsert = api.upsertRates(UpsertRatesArg(items.values.toList()))
        if (!upsert.isSuccessful) error(upsert.apiErrorMessage("No se pudieron guardar las tasas"))
        upsert.body()?.rates ?: error("Respuesta inválida al guardar tasas")
    }

    private fun parseRateArray(body: String): List<RateInputDto> = runCatching {
        val element = json.parseToJsonElement(body)
        if (element !is kotlinx.serialization.json.JsonArray) return emptyList()
        element.mapNotNull { item ->
            if (item !is JsonObject) return@mapNotNull null
            val promedio = text(item, "promedio") ?: return@mapNotNull null
            val moneda = text(item, "moneda") ?: return@mapNotNull null
            val fuente = text(item, "fuente") ?: return@mapNotNull null
            RateInputDto(
                moneda = moneda.uppercase(),
                fuente = fuente.lowercase(),
                nombre = text(item, "nombre"),
                compra = text(item, "compra"),
                venta = text(item, "venta"),
                promedio = promedio,
                fechaActualizacion = text(item, "fechaActualizacion")
            )
        }
    }.getOrDefault(emptyList())

    private fun text(obj: JsonObject, key: String): String? =
        (obj[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.takeIf { it.isNotBlank() }

    suspend fun createTransaction(
        type: String,
        amount: BigDecimal,
        currency: String,
        rateUsed: BigDecimal,
        note: String?,
        occurredAt: String? = null
    ): Result<TransactionDto> = runCatching {
        val payload = buildJsonObject {
            put("type", type)
            put("amount", amount.toPlainString())
            put("currency", currency)
            put("rate_used", rateUsed.toPlainString())
            if (!note.isNullOrBlank()) put("note", note.trim())
            if (!occurredAt.isNullOrBlank()) put("occurred_at", occurredAt)
        }
        val resp = api.createTransaction(RpcPayloadArg(payload))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo registrar el movimiento"))
        resp.body() ?: error("Respuesta inválida")
    }

    suspend fun deleteTransaction(uuid: String): Result<Unit> = runCatching {
        val resp = api.deleteTransaction(UuidArg(uuid))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo eliminar el movimiento"))
    }

    suspend fun updateProfile(
        name: String? = null,
        mainCurrency: String? = null,
        defaultRateSource: String? = null
    ): Result<ProfileDto> = runCatching {
        val payload = buildJsonObject {
            if (!name.isNullOrBlank()) put("name", name.trim())
            if (!mainCurrency.isNullOrBlank()) put("main_currency", mainCurrency)
            if (!defaultRateSource.isNullOrBlank()) put("default_rate_source", defaultRateSource)
        }
        val resp = api.updateProfile(RpcPayloadArg(payload))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo actualizar el perfil"))
        resp.body() ?: error("Respuesta inválida")
    }

    suspend fun saveFixedSalary(
        uuid: String? = null,
        name: String,
        amount: BigDecimal,
        currency: String,
        frequency: String,
        payDay: Int,
        account: String?,
        active: Boolean
    ): Result<FixedSalaryDto> = runCatching {
        val payload = buildJsonObject {
            if (!uuid.isNullOrBlank()) put("uuid", uuid)
            put("name", name.trim())
            put("amount", amount.toPlainString())
            put("currency", currency)
            put("frequency", frequency)
            put("pay_day", payDay)
            if (!account.isNullOrBlank()) put("account", account.trim())
            put("active", active)
        }
        val resp = api.saveFixedSalary(RpcPayloadArg(payload))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo guardar el sueldo fijo"))
        resp.body() ?: error("Respuesta inválida")
    }

    suspend fun deleteFixedSalary(uuid: String): Result<Unit> = runCatching {
        val resp = api.deleteFixedSalary(UuidArg(uuid))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo eliminar el sueldo fijo"))
    }

    suspend fun collectSalary(uuid: String, rateUsed: BigDecimal): Result<TransactionDto?> = runCatching {
        val resp = api.collectSalary(CollectSalaryArg(uuid, rateUsed.toPlainString()))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo cobrar el sueldo"))
        resp.body()?.transaction
    }

    suspend fun createBnplPurchase(
        platform: String,
        itemName: String,
        totalAmount: BigDecimal,
        downPayment: BigDecimal,
        installmentsCount: Int,
        periodicity: String,
        startDate: String?,
        currency: String,
        rateUsed: BigDecimal
    ): Result<DebtMutationResponse> = runCatching {
        val payload = buildJsonObject {
            put("platform", platform)
            put("item_name", itemName.trim())
            put("total_amount", totalAmount.toPlainString())
            put("down_payment", downPayment.toPlainString())
            put("installments_count", installmentsCount)
            put("periodicity", periodicity)
            if (!startDate.isNullOrBlank()) put("start_date", startDate)
            put("currency", currency)
            put("rate_used", rateUsed.toPlainString())
        }
        val resp = api.createBnplPurchase(RpcPayloadArg(payload))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo crear la compra a cuotas"))
        resp.body() ?: error("Respuesta inválida")
    }

    suspend fun createLoan(
        direction: String,
        personName: String,
        amount: BigDecimal,
        currency: String,
        dueDate: String?,
        notes: String?,
        rateUsed: BigDecimal
    ): Result<DebtMutationResponse> = runCatching {
        val payload = buildJsonObject {
            put("direction", direction)
            put("person_name", personName.trim())
            put("amount", amount.toPlainString())
            put("currency", currency)
            if (!dueDate.isNullOrBlank()) put("due_date", dueDate)
            if (!notes.isNullOrBlank()) put("notes", notes.trim())
            put("rate_used", rateUsed.toPlainString())
        }
        val resp = api.createLoan(RpcPayloadArg(payload))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo registrar el préstamo"))
        resp.body() ?: error("Respuesta inválida")
    }

    suspend fun payInstallment(
        debtUuid: String,
        installmentUuid: String,
        amount: BigDecimal,
        currency: String,
        rateUsed: BigDecimal
    ): Result<PayInstallmentResponse> = runCatching {
        val payload: JsonElement = buildJsonObject {
            put("amount", amount.toPlainString())
            put("currency", currency)
            put("rate_used", rateUsed.toPlainString())
        }
        val resp = api.payInstallment(PayInstallmentArgs(debtUuid, installmentUuid, payload))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo registrar el pago"))
        resp.body() ?: error("Respuesta inválida")
    }

    suspend fun listUsers(): Result<List<AdminUserDto>> = runCatching {
        val resp = api.adminListUsers()
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudieron cargar los usuarios"))
        resp.body() ?: emptyList()
    }

    suspend fun listDevices(userId: String): Result<List<DeviceDto>> = runCatching {
        val resp = api.adminListDevices(AdminListDevicesArgs(userId))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudieron cargar los dispositivos"))
        resp.body() ?: emptyList()
    }

    suspend fun setDeviceStatus(deviceUuid: String, status: String, reason: String? = null): Result<DeviceDto> = runCatching {
        val resp = api.adminSetDeviceStatus(AdminSetDeviceStatusArgs(deviceUuid, status, reason))
        if (!resp.isSuccessful) error(resp.apiErrorMessage("No se pudo actualizar el dispositivo"))
        resp.body() ?: error("Respuesta inválida")
    }
}
