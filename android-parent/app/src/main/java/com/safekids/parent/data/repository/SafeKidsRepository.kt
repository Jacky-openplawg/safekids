package com.safekids.parent.data.repository

import com.safekids.parent.data.api.SafeKidsApi
import com.safekids.parent.data.model.*
import com.safekids.parent.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class Result<out T> {
    data class Success<T>(val data: T) : Result<T>()
    data class Error(val message: String) : Result<Nothing>()
}

class SafeKidsRepository(private val api: SafeKidsApi, private val tokenRepo: TokenRepository) {

    // ── Auth ──────────────────────────────────────────────────────────────────

    suspend fun login(phone: String, password: String): Result<User> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.login(LoginRequest(phone, password))
                if (res.isSuccessful) {
                    val body = res.body()!!
                    // 保存token
                    tokenRepo.saveToken(body.token, body.user.id, body.user.phone)
                    Result.Success(User(body.user.id, body.user.phone))
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    suspend fun register(phone: String, password: String): Result<User> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.register(RegisterRequest(phone, password))
                if (res.isSuccessful) {
                    val body = res.body()!!
                    Result.Success(User(body.user.id, body.user.phone))
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    // ── Family ─────────────────────────────────────────────────────────────────

    suspend fun createFamily(name: String): Result<Family> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.createFamily(SafeKidsApi.CreateFamilyRequest(name))
                if (res.isSuccessful) {
                    Result.Success(res.body()!!.family.toDomain())
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    suspend fun listFamilies(): Result<List<Family>> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.listFamilies()
                if (res.isSuccessful) {
                    Result.Success(res.body()!!.families.map { it.toDomain() })
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    suspend fun getFamilyDetail(familyId: String): Result<Triple<Family, List<Child>, List<Rule>>> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.getFamily(familyId)
                if (res.isSuccessful) {
                    val body = res.body()!!
                    Result.Success(
                        Triple(
                            body.family.toDomain(),
                            body.children.map { it.toDomain() },
                            body.rules.map { it.toDomain() }
                        )
                    )
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    suspend fun addChild(familyId: String, name: String, deviceType: String): Result<Child> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.addChild(familyId, SafeKidsApi.AddChildRequest(name, deviceType))
                if (res.isSuccessful) {
                    Result.Success(res.body()!!.child.toDomain())
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    // ── Rules ─────────────────────────────────────────────────────────────────

    suspend fun updateRules(
        familyId: String,
        childId: String?,
        ruleType: String,
        config: Map<String, Any>,
        enabled: Boolean
    ): Result<Rule> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.updateRules(
                    familyId,
                    SafeKidsApi.UpdateRulesRequest(childId, ruleType, config, enabled)
                )
                if (res.isSuccessful) {
                    Result.Success(res.body()!!.rule.toDomain())
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    suspend fun applyRules(childId: String): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.applyRules(SafeKidsApi.ApplyRulesRequest(childId))
                if (res.isSuccessful) {
                    Result.Success(res.body()!!.pushSent)
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    // ── Usage ─────────────────────────────────────────────────────────────────

    suspend fun getDailyReport(childId: String, date: String): Result<DailyReport> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.getDailyReport(childId, date)
                if (res.isSuccessful) {
                    Result.Success(res.body()!!.toDomain())
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    suspend fun getAlerts(childId: String): Result<List<Alert>> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.getAlerts(childId)
                if (res.isSuccessful) {
                    Result.Success(res.body()!!.alerts.map { it.toDomain() })
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    // ── Unlock Requests ─────────────────────────────────────────────────────────

    suspend fun listRequests(childId: String?): Result<List<UnlockRequestDto>> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.listRequests(childId)
                if (res.isSuccessful) {
                    Result.Success(res.body()!!.requests)
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    suspend fun approveRequest(requestId: String, minutes: Int): Result<ApprovedRequestDto> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.approveRequest(requestId, SafeKidsApi.ApproveRequestRequest(minutes))
                if (res.isSuccessful) {
                    Result.Success(res.body()!!.request)
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    suspend fun rejectRequest(requestId: String): Result<RejectedRequestDto> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val res = api.rejectRequest(requestId)
                if (res.isSuccessful) {
                    Result.Success(res.body()!!.request)
                } else {
                    Result.Error(parseError(res.errorBody()?.string()))
                }
            }.getOrElse { Result.Error(it.message ?: "Network error") }
        }
    }

    // ── Mappers ───────────────────────────────────────────────────────────────

    private fun parseError(body: String?): String {
        return body?.let {
            runCatching {
                com.google.gson.Gson().fromJson(it, ApiError::class.java).error
            }.getOrNull() ?: it
        } ?: "Unknown error"
    }

    private fun FamilyDto.toDomain() = Family(id, ownerId, name)
    private fun ChildDto.toDomain() = Child(id, familyId, name, deviceType, deviceToken)

    private fun RuleDto.toDomain(): Rule {
        val type = when (type) {
            "app_blacklist" -> RuleType.AppBlacklist
            "app_whitelist" -> RuleType.AppWhitelist
            "time_window" -> RuleType.TimeWindow
            "pause" -> RuleType.Pause
            else -> RuleType.Unknown(type)
        }
        val config = when (type.value) {
            "app_blacklist" -> RuleConfig.AppBlacklist((config["apps"] as? List<*>)?.filterIsInstance<String>() ?: emptyList())
            "app_whitelist" -> RuleConfig.AppWhitelist((config["apps"] as? List<*>)?.filterIsInstance<String>() ?: emptyList())
            "time_window" -> RuleConfig.TimeWindow(
                (config["start_hour"] as? Number)?.toInt() ?: 0,
                (config["end_hour"] as? Number)?.toInt() ?: 0,
                (config["days"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList()
            )
            "pause" -> RuleConfig.Pause(
                (config["paused"] as? Boolean) ?: false,
                config["reason"] as? String
            )
            else -> RuleConfig.Unknown(config)
        }
        return Rule(id, familyId, childId, type, config, enabled)
    }

    private fun DailyReportDto.toDomain() = DailyReport(
        date, childId, totalDurationSeconds,
        appBreakdown.map { AppUsage(it.appBundle, it.durationSeconds, it.category) },
        alerts.map { it.toDomain() }
    )

    private fun AlertDto.toDomain(): Alert {
        val alertType = when (type) {
            "late_night" -> AlertType.LateNight
            "excessive_usage" -> AlertType.ExcessiveUsage
            "frequent_install" -> AlertType.FrequentInstall
            "unusual_category" -> AlertType.UnusualCategory
            else -> AlertType.Unknown(type)
        }
        return Alert(id, childId, alertType, message, acknowledged)
    }
}
