package com.safekids.parent.domain.model

// ── Domain Entities ────────────────────────────────────────────────────────────

data class User(
    val id: String,
    val phone: String
)

data class Family(
    val id: String,
    val ownerId: String?,
    val name: String
)

data class Child(
    val id: String,
    val familyId: String,
    val name: String,
    val deviceType: String,
    val deviceToken: String?
)

data class Rule(
    val id: String,
    val familyId: String,
    val childId: String?,
    val type: RuleType,
    val config: RuleConfig,
    val enabled: Boolean
)

sealed class RuleType {
    abstract val value: String
    object AppBlacklist : RuleType() { override val value = "app_blacklist" }
    object AppWhitelist : RuleType() { override val value = "app_whitelist" }
    object TimeWindow : RuleType() { override val value = "time_window" }
    object Pause : RuleType() { override val value = "pause" }
    data class Unknown(override val value: String) : RuleType()
}

sealed class RuleConfig {
    data class AppBlacklist(val apps: List<String>) : RuleConfig()
    data class AppWhitelist(val apps: List<String>) : RuleConfig()
    data class TimeWindow(val startHour: Int, val endHour: Int, val days: List<Int>) : RuleConfig()
    data class Pause(val paused: Boolean, val reason: String?) : RuleConfig()
    data class Unknown(val raw: Map<String, Any>) : RuleConfig()
}

data class DailyReport(
    val date: String,
    val childId: String,
    val totalDurationSeconds: Long,
    val appBreakdown: List<AppUsage>,
    val alerts: List<Alert>
)

data class AppUsage(
    val appBundle: String,
    val durationSeconds: Long,
    val category: String
)

data class Alert(
    val id: String,
    val childId: String,
    val type: AlertType,
    val message: String,
    val acknowledged: Boolean
)

sealed class AlertType {
    abstract val value: String
    object LateNight : AlertType() { override val value = "late_night" }
    object ExcessiveUsage : AlertType() { override val value = "excessive_usage" }
    object FrequentInstall : AlertType() { override val value = "frequent_install" }
    object UnusualCategory : AlertType() { override val value = "unusual_category" }
    data class Unknown(override val value: String) : AlertType()
}
