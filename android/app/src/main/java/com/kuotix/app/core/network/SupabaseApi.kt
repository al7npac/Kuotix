package com.kuotix.app.core.network

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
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
        @Query("select") select: String = "user_id,name,email,role",
        @Query("user_id") userIdEq: String,
        @Query("limit") limit: Int = 1
    ): Response<List<ProfileDto>>

    @GET("exchange_rates")
    suspend fun getExchangeRates(
        @Query("select") select: String = "currency,source,name,buy,sell,average,source_updated_at,fetched_at",
        @Query("order") order: String = "fetched_at.desc",
        @Query("limit") limit: Int = 100
    ): Response<List<RateRowDto>>

    @GET("app_configs")
    suspend fun getAppConfigs(
        @Query("select") select: String = "key,value"
    ): Response<List<AppConfigRow>>

    @POST("rpc/register_device")
    suspend fun registerDevice(@Body args: RegisterDeviceRpcArgs): Response<DeviceRowDto>

    @POST("rpc/sync_push")
    suspend fun syncPush(@Body args: SyncPushRpcArgs): Response<SyncPushRpcResponse>

    @POST("rpc/sync_pull")
    suspend fun syncPull(@Body args: SyncPullRpcArgs): Response<SyncPullRpcResponse>

    @POST("rpc/list_debts")
    suspend fun listDebts(): Response<List<DebtDto>>

    @POST("rpc/get_debt_detail")
    suspend fun getDebtDetail(@Body args: GetDebtRpcArgs): Response<DebtDto>

    @POST("rpc/create_debt")
    suspend fun createDebt(@Body args: CreateDebtRpcArgs): Response<DebtDto>

    @POST("rpc/pay_installment")
    suspend fun payInstallment(@Body args: PayInstallmentRpcArgs): Response<PayInstallmentResponse>

    @POST("rpc/admin_list_users")
    suspend fun adminListUsers(): Response<List<AdminUserDto>>

    @POST("rpc/admin_list_devices")
    suspend fun adminListDevices(@Body args: AdminListDevicesArgs): Response<List<DeviceDto>>

    @POST("rpc/admin_set_device_status")
    suspend fun adminSetDeviceStatus(@Body args: AdminSetDeviceStatusArgs): Response<DeviceDto>

    @Streaming
    @GET
    @retrofit2.http.Headers("X-Kuotix-No-Auth: true")
    suspend fun downloadApk(@Url url: String): Response<ResponseBody>
}
