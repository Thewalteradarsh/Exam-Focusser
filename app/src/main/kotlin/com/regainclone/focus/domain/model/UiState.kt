package com.regainclone.focus.domain.model

enum class PermissionIssueType {
    ACCESSIBILITY,
    USAGE_ACCESS,
    OVERLAY,
    NOTIFICATION_DND,
    DEVICE_ADMIN,
    BATTERY_OPTIMIZATION
}

enum class EmptyStateType {
    NO_BLOCKED_APPS,
    NO_SCHEDULES,
    NO_FOCUS_HISTORY
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Empty(
        val type: EmptyStateType,
        val title: String,
        val description: String,
        val ctaLabel: String
    ) : UiState<Nothing>
    data object NoInternet : UiState<Nothing>
    data class PermissionError(
        val permissionType: PermissionIssueType,
        val isRevokedDuringProtection: Boolean = false
    ) : UiState<Nothing>
    data class GenericError(
        val title: String,
        val message: String,
        val diagnosticLog: String
    ) : UiState<Nothing>
}

