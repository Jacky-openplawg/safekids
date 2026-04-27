package com.safekids.child

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

data class SyncUsageRequest(
    val child_id: String,
    val date: String,
    val usage: List<AppUsageEntry>
)

data class AppUsageEntry(
    val app_bundle: String,
    val duration_seconds: Long,
    val category: String
)

data class RegisterDeviceRequest(
    val child_id: String,
    val device_token: String
)

data class RegisterDeviceResponse(
    val ok: Boolean
)

data class UnlockRequestRequest(
    val child_id: String,
    val reason: String,
    val requested_minutes: Int
)

data class UnlockRequestResponse(
    val id: String,
    val status: String
)

data class RulesResponse(
    val rules: List<RuleInfo>
)

data class RuleInfo(
    val id: String,
    val type: String,
    val config: Map<String, Any>,
    val enabled: Boolean
)

interface ChildApi {
    @POST("usage/sync")
    suspend fun syncUsage(@Body request: SyncUsageRequest): Response<OkResponse>

    // 上报使用数据（与 syncUsage 相同，使用统一路径）
    @POST("usage/sync")
    suspend fun reportUsage(@Body request: SyncUsageRequest): Response<OkResponse>

    @POST("device/register")
    suspend fun registerDevice(@Body request: RegisterDeviceRequest): Response<RegisterDeviceResponse>

    @POST("request/unlock")
    suspend fun requestUnlock(@Body request: UnlockRequestRequest): Response<UnlockRequestResponse>

    @GET("rules/{childId}")
    suspend fun getRules(@Path("childId") childId: String): Response<RulesResponse>
}

data class OkResponse(val ok: Boolean)