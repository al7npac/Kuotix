package com.kuotix.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorResponse(
    val message: String? = null,
    val code: String? = null
)

@Serializable
data class AuthRequestDevice(
    @SerialName("device_uuid") val deviceUuid: String,
    @SerialName("device_name") val deviceName: String? = null,
    @SerialName("device_model") val deviceModel: String? = null,
    @SerialName("android_version") val androidVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null
)

@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    @SerialName("password_confirmation") val passwordConfirmation: String,
    @SerialName("device_uuid") val deviceUuid: String,
    @SerialName("device_name") val deviceName: String? = null,
    @SerialName("device_model") val deviceModel: String? = null,
    @SerialName("android_version") val androidVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
    @SerialName("device_uuid") val deviceUuid: String,
    @SerialName("device_name") val deviceName: String? = null,
    @SerialName("device_model") val deviceModel: String? = null,
    @SerialName("android_version") val androidVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null
)

@Serializable
data class UserDto(
    val id: Long,
    val name: String,
    val email: String,
    val role: String
)

@Serializable
data class DeviceDto(
    val id: Long? = null,
    val uuid: String? = null,
    @SerialName("device_uuid") val deviceUuid: String? = null,
    @SerialName("user_id") val userId: Long? = null,
    val name: String? = null,
    val model: String? = null,
    @SerialName("android_version") val androidVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
    val status: String = "pending",
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
    @SerialName("blocked_reason") val blockedReason: String? = null
)

@Serializable
data class AdminUserDto(
    val id: Long,
    val name: String,
    val email: String,
    val role: String
)

@Serializable
data class AdminUsersResponse(val users: List<AdminUserDto> = emptyList())

@Serializable
data class AdminDevicesResponse(val devices: List<DeviceDto> = emptyList())

@Serializable
data class BlockDeviceRequest(val reason: String? = null)

@Serializable
data class AdminDeviceResponse(val device: DeviceDto)

@Serializable
data class AppVersionDto(
    @SerialName("latest_version_name") val latestVersionName: String,
    @SerialName("latest_version_code") val latestVersionCode: Int,
    @SerialName("min_version_code") val minVersionCode: Int,
    @SerialName("release_url") val releaseUrl: String? = null,
    @SerialName("apk_url") val apkUrl: String? = null,
    @SerialName("apk_sha256") val apkSha256: String? = null,
    val notes: String? = null
)

@Serializable
data class AuthResponse(
    val token: String? = null,
    val user: UserDto? = null,
    val device: DeviceDto? = null,
    val message: String? = null,
    val code: String? = null
)

@Serializable
data class RateDto(
    val currency: String,
    val source: String,
    val name: String? = null,
    val buy: Double? = null,
    val sell: Double? = null,
    val average: Double,
    @SerialName("source_updated_at") val sourceUpdatedAt: String? = null,
    @SerialName("fetched_at") val fetchedAt: String? = null
)

@Serializable
data class RatesResponse(
    val rates: List<RateDto> = emptyList()
)
@Serializable
data class SyncCategoryDto(
    val uuid: String,
    val name: String,
    val kind: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null
)

@Serializable
data class SyncTransactionDto(
    val uuid: String,
    val type: String,
    val amount: String,
    val currency: String,
    @SerialName("rate_used") val rateUsed: String,
    @SerialName("category_uuid") val categoryUuid: String? = null,
    val note: String? = null,
    @SerialName("occurred_at") val occurredAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null
)

@Serializable
data class SyncPushRequest(
    val categories: List<SyncCategoryDto> = emptyList(),
    val transactions: List<SyncTransactionDto> = emptyList()
)

@Serializable
data class SyncPushResponse(
    val ok: Boolean = false,
    @SerialName("server_time") val serverTime: String? = null
)

@Serializable
data class SyncPullResponse(
    @SerialName("server_time") val serverTime: String? = null,
    val categories: List<SyncCategoryDto> = emptyList(),
    val transactions: List<SyncTransactionDto> = emptyList()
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
data class DebtsResponse(val debts: List<DebtDto> = emptyList())

@Serializable
data class DebtResponse(val debt: DebtDto)

@Serializable
data class CreateDebtRequest(
    val direction: String,
    @SerialName("person_name") val personName: String,
    @SerialName("principal_amount") val principalAmount: String,
    val currency: String,
    @SerialName("interest_rate_percent") val interestRatePercent: String,
    @SerialName("rate_base") val rateBase: String,
    @SerialName("interest_type") val interestType: String,
    @SerialName("installments_count") val installmentsCount: Int,
    val periodicity: String,
    @SerialName("start_date") val startDate: String,
    @SerialName("late_fee_percent") val lateFeePercent: String? = null,
    val notes: String? = null
)

@Serializable
data class PayInstallmentRequest(
    val amount: String? = null,
    val currency: String? = null,
    @SerialName("rate_used") val rateUsed: String? = null,
    @SerialName("paid_at") val paidAt: String? = null,
    val notes: String? = null
)

@Serializable
data class PayInstallmentResponse(
    val payment: DebtPaymentDto? = null,
    val debt: DebtDto
)