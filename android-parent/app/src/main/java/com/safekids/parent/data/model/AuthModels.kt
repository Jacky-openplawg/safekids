package com.safekids.parent.data.model

import com.google.gson.annotations.SerializedName

// ── Auth ──────────────────────────────────────────────────────────────────────

data class LoginRequest(
    val phone: String,
    val password: String
)

data class RegisterRequest(
    val phone: String,
    val password: String
)

data class AuthResponse(
    val token: String,
    val user: UserDto
)

data class UserDto(
    val id: String,
    val phone: String
)

// ── Family ────────────────────────────────────────────────────────────────────

data class FamilyDto(
    val id: String,
    @SerializedName("owner_id") val ownerId: String? = null,
    val name: String,
    @SerializedName("created_at") val createdAt: String
)

data class ChildDto(
    val id: String,
    @SerializedName("family_id") val familyId: String,
    @SerializedName("device_token") val deviceToken: String?,
    @SerializedName("device_type") val deviceType: String,
    val name: String,
    @SerializedName("created_at") val createdAt: String
)

data class RuleDto(
    val id: String,
    @SerializedName("family_id") val familyId: String,
    @SerializedName("child_id") val childId: String?,
    val type: String,
    val config: Map<String, Any>,
    val enabled: Boolean,
    @SerializedName("created_at") val createdAt: String
)

// ── Usage / Report ─────────────────────────────────────────────────────────────

data class DailyReportDto(
    val date: String,
    @SerializedName("child_id") val childId: String,
    @SerializedName("total_duration_seconds") val totalDurationSeconds: Long,
    @SerializedName("app_breakdown") val appBreakdown: List<AppUsageDto>,
    val alerts: List<AlertDto>
)

data class AppUsageDto(
    @SerializedName("app_bundle") val appBundle: String,
    @SerializedName("duration_seconds") val durationSeconds: Long,
    val category: String
)

data class AlertDto(
    val id: String,
    @SerializedName("child_id") val childId: String,
    val type: String,
    val message: String,
    val acknowledged: Boolean,
    @SerializedName("created_at") val createdAt: String
)

// ── API Response Wrappers ──────────────────────────────────────────────────────

data class FamiliesResponse(val families: List<FamilyDto>)
data class FamilyDetailResponse(val family: FamilyDto, val children: List<ChildDto>, val rules: List<RuleDto>)
data class ChildResponse(val child: ChildDto)
data class RuleResponse(val rule: RuleDto)
data class ApplyRulesResponse(
    @SerializedName("child_id") val childId: String,
    val rules: List<RuleDto>,
    @SerializedName("push_sent") val pushSent: Boolean
)
data class AlertsResponse(val alerts: List<AlertDto>)
data class OkResponse(val ok: Boolean)

data class ApiError(val error: String)

// ── Unlock Requests ────────────────────────────────────────────────────────────

data class UnlockRequestDto(
    val id: String,
    @SerializedName("child_id") val childId: String,
    @SerializedName("child_name") val childName: String,
    val reason: String,
    @SerializedName("requested_minutes") val requestedMinutes: Int,
    val status: String,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("approved_minutes") val approvedMinutes: Int?,
    @SerializedName("approved_at") val approvedAt: String?,
    @SerializedName("expires_at") val expiresAt: String?
)

data class ApprovedRequestDto(
    val id: String,
    val status: String,
    @SerializedName("approved_minutes") val approvedMinutes: Int,
    @SerializedName("expires_at") val expiresAt: String
)

data class RejectedRequestDto(
    val id: String,
    val status: String
)
