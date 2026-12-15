package com.kuotix.app.core.network

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

interface KuotixApi {
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    @POST("auth/logout")
    suspend fun logout(): Response<Map<String, String>>

    @GET("rates")
    suspend fun getRates(): Response<RatesResponse>

    @POST("devices/register")
    suspend fun registerDevice(@Body request: Map<String, String?>): Response<AuthResponse>

    @POST("devices/heartbeat")
    suspend fun heartbeat(@Body request: Map<String, String?>): Response<AuthResponse>

    @POST("sync/push")
    suspend fun syncPush(@Body request: SyncPushRequest): Response<SyncPushResponse>

    @GET("sync/pull")
    suspend fun syncPull(@Query("since") since: String? = null): Response<SyncPullResponse>

    @GET("debts")
    suspend fun getDebts(): Response<DebtsResponse>

    @POST("debts")
    suspend fun createDebt(@Body request: CreateDebtRequest): Response<DebtResponse>

    @GET("debts/{uuid}")
    suspend fun getDebt(@Path("uuid") uuid: String): Response<DebtResponse>

    @POST("debts/{uuid}/installments/{installmentUuid}/pay")
    suspend fun payDebtInstallment(
        @Path("uuid") uuid: String,
        @Path("installmentUuid") installmentUuid: String,
        @Body request: PayInstallmentRequest = PayInstallmentRequest()
    ): Response<PayInstallmentResponse>

    @GET("admin/users")
    suspend fun getAdminUsers(): Response<AdminUsersResponse>

    @GET("admin/users/{id}/devices")
    suspend fun getAdminUserDevices(@Path("id") userId: Long): Response<AdminDevicesResponse>

    @POST("admin/devices/{uuid}/approve")
    suspend fun approveDevice(@Path("uuid") uuid: String): Response<AdminDeviceResponse>

    @POST("admin/devices/{uuid}/block")
    suspend fun blockDevice(@Path("uuid") uuid: String, @Body request: BlockDeviceRequest = BlockDeviceRequest()): Response<AdminDeviceResponse>

    @POST("admin/devices/{uuid}/unblock")
    suspend fun unblockDevice(@Path("uuid") uuid: String): Response<AdminDeviceResponse>

    @GET("app/version")
    suspend fun getAppVersion(): Response<AppVersionDto>

    @Streaming
    @GET
    @Headers("X-Kuotix-No-Auth: true")
    suspend fun downloadApk(@Url url: String): Response<ResponseBody>
}