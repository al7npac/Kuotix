package com.kuotix.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class ProfileDto(
    @SerialName("user_id") val userId: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "user",
    @SerialName("main_currency") val mainCurrency: String = "USD",
    @SerialName("default_rate_source") val defaultRateSource: String = "bcv"
)

@Serializable
data class RateDto(
    val currency: String,
    val source: String,
    val name: String? = null,
    val buy: String? = null,
    val sell: String? = null,
    val average: String,
    @SerialName("source_updated_at") val sourceUpdatedAt: String? = null,
    @SerialName("fetched_at") val fetchedAt: String? = null
)

@Serializable
data class TransactionDto(
    val uuid: String,
    val type: String,
    val amount: String,
    val currency: String,
    @SerialName("rate_used") val rateUsed: String,
    @SerialName("category_uuid") val categoryUuid: String? = null,
    val note: String? = null,
    @SerialName("occurred_at") val occurredAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class DebtInstallmentDto(
    val uuid: String,
    val number: Int,
    @SerialName("due_date") val dueDate: String? = null,
    val amount: String,
    @SerialName("principal_component") val principalComponent: String? = null,
    @SerialName("interest_component") val interestComponent: String? = null,
    @SerialName("balance_after") val balanceAfter: String? = null,
    val status: String,
    @SerialName("paid_at") val paidAt: String? = null,
    @SerialName("late_fee_amount") val lateFeeAmount: String? = null
)

@Serializable
data class DebtPaymentDto(
    val uuid: String,
    @SerialName("installment_uuid") val installmentUuid: String? = null,
    val amount: String,
    val currency: String,
    @SerialName("rate_used") val rateUsed: String? = null,
    @SerialName("paid_at") val paidAt: String? = null,
    val notes: String? = null
)

@Serializable
data class DebtDto(
    val uuid: String,
    val kind: String = "loan",
    val platform: String? = null,
    val direction: String,
    @SerialName("person_name") val personName: String,
    val currency: String,
    @SerialName("installment_amount") val installmentAmount: String? = null,
    @SerialName("interest_rate_percent") val interestRatePercent: String? = null,
    @SerialName("remaining_amount") val remainingAmount: String? = null,
    @SerialName("current_installment_number") val currentInstallmentNumber: Int? = null,
    @SerialName("installments_count") val installmentsCount: Int = 0,
    @SerialName("progress_paid") val progressPaid: Int = 0,
    @SerialName("status_label") val statusLabel: String? = null,
    @SerialName("next_due_date") val nextDueDate: String? = null,
    @SerialName("principal_amount") val principalAmount: String? = null,
    @SerialName("down_payment") val downPayment: String? = null,
    @SerialName("rate_base") val rateBase: String? = null,
    @SerialName("interest_type") val interestType: String? = null,
    val periodicity: String? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("late_fee_percent") val lateFeePercent: String? = null,
    val notes: String? = null,
    @SerialName("total_payable") val totalPayable: String? = null,
    @SerialName("total_interest") val totalInterest: String? = null,
    val installments: List<DebtInstallmentDto> = emptyList(),
    val payments: List<DebtPaymentDto> = emptyList()
)

@Serializable
data class FixedSalaryDto(
    val uuid: String,
    val name: String,
    val amount: String,
    val currency: String,
    val frequency: String,
    @SerialName("pay_day") val payDay: Int,
    val account: String? = null,
    val active: Boolean = true,
    @SerialName("last_collected_at") val lastCollectedAt: String? = null
)

@Serializable
data class UpcomingDto(
    @SerialName("debt_uuid") val debtUuid: String,
    @SerialName("installment_uuid") val installmentUuid: String,
    val title: String,
    val kind: String,
    val platform: String? = null,
    val direction: String,
    val number: Int,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("days_left") val daysLeft: Int = 0,
    val amount: String,
    val currency: String,
    @SerialName("amount_usd") val amountUsd: String
)

@Serializable
data class SummaryDto(
    @SerialName("balance_usd") val balanceUsd: String = "0.00",
    @SerialName("month_income_usd") val monthIncomeUsd: String = "0.00",
    @SerialName("month_expense_usd") val monthExpenseUsd: String = "0.00",
    @SerialName("monthly_debt_usd") val monthlyDebtUsd: String = "0.00",
    @SerialName("bcv_rate") val bcvRate: String = "1",
    @SerialName("server_time") val serverTime: String? = null
)

@Serializable
data class DashboardDto(
    val profile: ProfileDto,
    val rates: List<RateDto> = emptyList(),
    val transactions: List<TransactionDto> = emptyList(),
    val debts: List<DebtDto> = emptyList(),
    val salaries: List<FixedSalaryDto> = emptyList(),
    val upcoming: List<UpcomingDto> = emptyList(),
    val summary: SummaryDto = SummaryDto()
)

@Serializable
data class RateInputDto(
    val moneda: String,
    val fuente: String,
    val nombre: String? = null,
    val compra: String? = null,
    val venta: String? = null,
    val promedio: String,
    @SerialName("fechaActualizacion") val fechaActualizacion: String? = null
)

@Serializable
data class RpcPayloadArg(
    @SerialName("p_payload") val pPayload: JsonElement
)

@Serializable
data class UuidArg(@SerialName("p_uuid") val pUuid: String)

@Serializable
data class CollectSalaryArg(
    @SerialName("p_uuid") val pUuid: String,
    @SerialName("p_rate_used") val pRateUsed: String? = null
)

@Serializable
data class PayInstallmentArgs(
    @SerialName("p_debt_uuid") val pDebtUuid: String,
    @SerialName("p_installment_uuid") val pInstallmentUuid: String,
    @SerialName("p_payload") val pPayload: JsonElement
)

@Serializable
data class OkResponse(val ok: Boolean = false)

@Serializable
data class UpsertRatesResponse(
    val updated: Int = 0,
    val rates: List<RateDto> = emptyList()
)

@Serializable
data class PayInstallmentResponse(
    val debt: DebtDto,
    val payment: DebtPaymentDto? = null,
    val transaction: TransactionDto? = null
)

@Serializable
data class DebtMutationResponse(
    val debt: DebtDto,
    val transaction: TransactionDto? = null
)

@Serializable
data class CollectSalaryResponse(
    val salary: List<FixedSalaryDto> = emptyList(),
    val transaction: TransactionDto? = null
)
