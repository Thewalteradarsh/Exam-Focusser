package com.regainclone.focus.domain.model

enum class AppRuleType(val label: String) {
    NONE("Allowed"),
    HARD_BLOCK("Hard Block"),
    DAILY_LIMIT("Daily Limit"),
    MINDFUL_PAUSE("Mindful Pause")
}

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isSystemProtected: Boolean,
    val isProductiveCategory: Boolean,
    val todayUsageMinutes: Int,
    val rule: AppRule?
)

data class AppRule(
    val packageName: String,
    val appName: String,
    val ruleType: AppRuleType,
    val dailyLimitMinutes: Int = 30,
    val temporaryUnlockUntilMs: Long = 0L,
    val mindfulOpenCountToday: Int = 0
)

data class WhitelistedChannel(
    val channelName: String,
    val addedAtMs: Long
)

data class WebsiteRule(
    val pattern: String,
    val isStudyWhitelist: Boolean,
    val addedAtMs: Long
)

enum class BlockingAction {
    ALLOW,
    BLOCK_HARD,
    BLOCK_DAILY_LIMIT,
    SHOW_MINDFUL_PAUSE
}

data class BlockingDecision(
    val action: BlockingAction,
    val reason: String,
    val appName: String
)

