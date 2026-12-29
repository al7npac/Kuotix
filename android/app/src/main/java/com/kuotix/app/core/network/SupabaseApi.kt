package com.kuotix.app.core.network

import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

interface SupabaseAuthApi {
    @POST("token?grant_type=password")
    suspend fun signIn(@Body body: SupabaseAuthRequest): Response<SupabaseAuthResponse>

    @POST("signup")
    suspend fun signUp(@Body body: SupabaseAuthRequest): Response<SupabaseAuthResponse>

    @POST("logout")
    suspend fun logout(): Response<Unit>
}

interface SupabaseRestApi {
    @GET("profiles")
    suspend fun getProfile(
        @Query("select") select: String = "user_id,name,email,role,main_currency,default_rate_source",
        @Query("user_id") userIdEq: String,
        @Query("limit") limit: Int = 1
    ): Response<List<ProfileDto>>

    @GET("exchange_rates")
    suspend fun getExchangeRates(
        @Query("select") select: String = "currency,source,name,buy,sell,average,source_updated_at,fetched_at",
        @Query("order") order: String = "fetched_at.desc",
        @Query("limit") limit: Int = 100
    ): Response<List<RateDto>>

    @GET("app_configs")
    suspend fun getAppConfigs(
        @Query("select") select: String = "key,value"
    ): Response<List<AppConfigRow>>

    @POST("rpc/register_device")
    suspend fun registerDevice(@Body args: RegisterDeviceRpcArgs): Response<DeviceRowDto>

    @POST("rpc/get_dashboard")
    suspend fun getDashboard(@Body args: Map<String, String> = emptyMap()): Response<DashboardDto>

    @POST("rpc/upsert_rates_from_dolarapi")
    suspend fun upsertRates(@Body args: UpsertRatesArg): Response<UpsertRatesResponse>

    @POST("rpc/update_profile")
    suspend fun updateProfile(@Body args: RpcPayloadArg): Response<ProfileDto>

    @POST("rpc/create_transaction")
    suspend fun createTransaction(@Body args: RpcPayloadArg): Response<TransactionDto>

    @POST("rpc/delete_transaction")
    suspend fun deleteTransaction(@Body args: UuidArg): Response<OkResponse>

    @POST("rpc/save_fixed_salary")
    suspend fun saveFixedSalary(@Body args: RpcPayloadArg): Response<FixedSalaryDto>

    @POST("rpc/delete_fixed_salary")
    suspend fun deleteFixedSalary(@Body args: UuidArg): Response<OkResponse>

    @POST("rpc/collect_salary")
    suspend fun collectSalary(@Body args: CollectSalaryArg): Response<CollectSalaryResponse>

    @POST("rpc/create_bnpl_purchase")
    suspend fun createBnplPurchase(@Body args: RpcPayloadArg): Response<DebtMutationResponse>

    @POST("rpc/create_loan")
    suspend fun createLoan(@Body args: RpcPayloadArg): Response<DebtMutationResponse>

    @POST("rpc/list_debts")
    suspend fun listDebts(@Body args: Map<String, String> = emptyMap()): Response<List<DebtDto>>

    @POST("rpc/pay_installment")
    suspend fun payInstallment(@Body args: PayInstallmentArgs): Response<PayInstallmentResponse>

    @POST("rpc/admin_list_users")
    suspend fun adminListUsers(@Body args: Map<String, String> = emptyMap()): Response<List<AdminUserDto>>

    @POST("rpc/admin_list_devices")
    suspend fun adminListDevices(@Body args: AdminListDevicesArgs): Response<List<DeviceDto>>

    @POST("rpc/admin_set_device_status")
    suspend fun adminSetDeviceStatus(@Body args: AdminSetDeviceStatusArgs): Response<DeviceDto>

    @Streaming
    @GET
    @Headers("X-Kuotix-No-Auth: true")
    suspend fun downloadApk(@Url url: String): Response<ResponseBody>
}

interface DolarApi {
    @Headers("X-Kuotix-No-Auth: true")
    @GET("v1/dolares")
    suspend fun getDolares(): Response<ResponseBody>

    @Headers("X-Kuotix-No-Auth: true")
    @GET("v1/cotizaciones")
    suspend fun getCotizaciones(): Response<ResponseBody>
}

@kotlinx.serialization.Serializable
data class UpsertRatesArg(
    @kotlinx.serialization.SerialName("p_rates") val pRates: List<RateInputDto>
)
