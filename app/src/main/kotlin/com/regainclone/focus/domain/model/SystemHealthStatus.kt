package com.regainclone.focus.domain.model

data class HealthPillStatus(
    val type: PermissionIssueType,
    val label: String,
    val isHealthy: Boolean,
    val detail: String
)

data class SystemHealthStatus(
    val accessibilityEnabled: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val overlayGranted: Boolean = false,
    val notificationListenerGranted: Boolean = false,
    val dndPolicyGranted: Boolean = false,
    val deviceAdminActive: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val exactAlarmGranted: Boolean = true,
    val protectionRevokedAlert: Boolean = false
) {
    val dndAndNotificationsHealthy: Boolean
        get() = notificationListenerGranted && dndPolicyGranted

    val step7ExactAlarmAndAdminHealthy: Boolean
        get() = exactAlarmGranted && deviceAdminActive

    val corePermissionsReady: Boolean
        get() = postNotificationsGranted &&
            usageAccessGranted &&
            overlayGranted &&
            accessibilityEnabled &&
            batteryUnrestricted

    val allSevenPermissionsReady: Boolean
        get() = corePermissionsReady &&
            dndAndNotificationsHealthy &&
            step7ExactAlarmAndAdminHealthy

    val grantedStepCount: Int
        get() = listOf(
            postNotificationsGranted,
            usageAccessGranted,
            overlayGranted,
            accessibilityEnabled,
            batteryUnrestricted,
            dndAndNotificationsHealthy,
            step7ExactAlarmAndAdminHealthy
        ).count { it }

    fun toPills(): List<HealthPillStatus> = listOf(
        HealthPillStatus(
            type = PermissionIssueType.ACCESSIBILITY,
            label = "Accessibility",
            isHealthy = accessibilityEnabled,
            detail = if (accessibilityEnabled) "Shield active" else "Service off"
        ),
        HealthPillStatus(
            type = PermissionIssueType.USAGE_ACCESS,
            label = "Usage Access",
            isHealthy = usageAccessGranted,
            detail = if (usageAccessGranted) "Tracking ready" else "Permission needed"
        ),
        HealthPillStatus(
            type = PermissionIssueType.OVERLAY,
            label = "Overlay",
            isHealthy = overlayGranted,
            detail = if (overlayGranted) "Prompts ready" else "Draw over apps off"
        ),
        HealthPillStatus(
            type = PermissionIssueType.NOTIFICATION_DND,
            label = "DND/Notifications",
            isHealthy = dndAndNotificationsHealthy && postNotificationsGranted,
            detail = if (dndAndNotificationsHealthy && postNotificationsGranted) "Silent focus ready" else "Access needed"
        ),
        HealthPillStatus(
            type = PermissionIssueType.DEVICE_ADMIN,
            label = "Device Admin",
            isHealthy = deviceAdminActive,
            detail = if (deviceAdminActive) "Uninstall guard on" else "Guard inactive"
        ),
        HealthPillStatus(
            type = PermissionIssueType.BATTERY_OPTIMIZATION,
            label = "Battery Unrestricted",
            isHealthy = batteryUnrestricted,
            detail = if (batteryUnrestricted) "Unrestricted" else "May be killed"
        )
    )
}
