package com.safekids.parent.data.api

import com.safekids.parent.data.model.*
import retrofit2.Response
import retrofit2.http.*

interface SafeKidsApi {

    // ── Auth ──────────────────────────────────────────────────────────────────

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    // ── Family ─────────────────────────────────────────────────────────────────

    @GET("family")
    suspend fun listFamilies(): Response<FamiliesResponse>

    @POST("family")
    suspend fun createFamily(@Body request: CreateFamilyRequest): Response<FamilyDetailResponse>

    @GET("family/{id}")
    suspend fun getFamily(@Path("id") familyId: String): Response<FamilyDetailResponse>

    @POST("family/{id}/children")
    suspend fun addChild(
        @Path("id") familyId: String,
        @Body request: AddChildRequest
    ): Response<ChildResponse>

    @DELETE("family/{familyId}/children/{childId}")
    suspend fun removeChild(
        @Path("familyId") familyId: String,
        @Path("childId") childId: String
    ): Response<OkResponse>

    // ── Rules ──────────────────────────────────────────────────────────────────

    @PUT("family/{id}/rules")
    suspend fun updateRules(
        @Path("id") familyId: String,
        @Body request: UpdateRulesRequest
    ): Response<RuleResponse>

    @POST("rules/apply")
    suspend fun applyRules(@Body request: ApplyRulesRequest): Response<ApplyRulesResponse>

    // ── Usage / Report ─────────────────────────────────────────────────────────

    @GET("report/daily/{childId}")
    suspend fun getDailyReport(
        @Path("childId") childId: String,
        @Query("date") date: String
    ): Response<DailyReportDto>

    @GET("report/alerts/{childId}")
    suspend fun getAlerts(@Path("childId") childId: String): Response<AlertsResponse>

    // ── Unlock Requests ─────────────────────────────────────────────────────────

    @GET("request/list")
    suspend fun listRequests(@Query("child_id") childId: String?): Response<RequestsResponse>

    @PUT("request/{id}/approve")
    suspend fun approveRequest(
        @Path("id") requestId: String,
        @Body request: ApproveRequestRequest
    ): Response<ApproveResponse>

    @PUT("request/{id}/reject")
    suspend fun rejectRequest(@Path("id") requestId: String): Response<RejectResponse>

    // ── Request DTOs ───────────────────────────────────────────────────────────

    data class CreateFamilyRequest(val name: String)
    data class AddChildRequest(val name: String, @com.google.gson.annotations.SerializedName("device_type") val deviceType: String, @com.google.gson.annotations.SerializedName("device_token") val deviceToken: String? = null)
    data class UpdateRulesRequest(val child_id: String?, val type: String, val config: Map<String, Any>, val enabled: Boolean)
    data class ApplyRulesRequest(val child_id: String)
    data class ApproveRequestRequest(@com.google.gson.annotations.SerializedName("approved_minutes") val approvedMinutes: Int)

    // ── Additional DTOs for requests ────────────────────────────────────────────

    data class RequestsResponse(val requests: List<UnlockRequestDto>)
    data class ApproveResponse(val request: ApprovedRequestDto)
    data class RejectResponse(val request: RejectedRequestDto)
}
