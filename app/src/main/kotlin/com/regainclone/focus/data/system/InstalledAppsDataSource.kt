package com.regainclone.focus.data.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.AlarmClock
import android.telecom.TelecomManager

data class RawInstalledApp(
    val packageName: String,
    val appName: String,
    val isSystemProtected: Boolean,
    val isProductiveCategory: Boolean
)

class InstalledAppsDataSource(private val context: Context) {

    private val protectedPackagesHardcoded = setOf(
        "com.android.systemui",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock",
        "com.miui.clock",
        "com.android.emergency",
        context.packageName
    )

    private val productiveHints = listOf(
        "docs", "sheets", "slides", "notion", "obsidian", "anki", "kindle",
        "coursera", "udemy", "khan", "duolingo", "github", "termux", "slack",
        "teams", "zoom", "meet", "calendar", "notes", "keep", "drive", "pdf",
        "reader", "classroom", "study", "code", "editor", "outlook", "gmail"
    )

    fun loadLaunchableApps(): List<RawInstalledApp> {
        val pm = context.packageManager
        val protectedSet = resolveProtectedPackages(pm)

        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        }

        val seen = HashSet<String>()
        val result = ArrayList<RawInstalledApp>(resolved.size)

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (!seen.add(pkg)) continue
            val label = runCatching { info.loadLabel(pm).toString() }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: pkg
            val isProtected = protectedSet.contains(pkg) || isProtectedNameOrPackage(pkg, label)
            val isProductive = isPackageProductive(pkg, label)
            result.add(
                RawInstalledApp(
                    packageName = pkg,
                    appName = label,
                    isSystemProtected = isProtected,
                    isProductiveCategory = isProductive
                )
            )
        }

        return result.sortedWith(compareBy<RawInstalledApp> { it.isSystemProtected }.thenBy { it.appName.lowercase() })
    }

    @Volatile private var cachedProtectedSet: Set<String>? = null
    @Volatile private var cachedProtectedAtMs: Long = 0L

    fun resolveProtectedPackages(pm: PackageManager = context.packageManager): Set<String> {
        val now = System.currentTimeMillis()
        val existing = cachedProtectedSet
        if (existing != null && (now - cachedProtectedAtMs) < 600_000L) {
            return existing
        }

        val protected = HashSet(protectedPackagesHardcoded)

        runCatching {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.defaultDialerPackage?.let { protected.add(it) }
        }

        val protectedIntents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent(AlarmClock.ACTION_SET_ALARM)
        )

        for (intent in protectedIntents) {
            runCatching {
                val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                }
                matches.forEach { it.activityInfo?.packageName?.let(protected::add) }
            }
        }

        cachedProtectedSet = protected
        cachedProtectedAtMs = now
        return protected
    }

    fun isProtectedApp(packageName: String): Boolean {
        if (protectedPackagesHardcoded.contains(packageName)) return true
        return resolveProtectedPackages().contains(packageName) ||
            isProtectedNameOrPackage(packageName, "")
    }

    private fun isProtectedNameOrPackage(pkg: String, label: String): Boolean {
        val lowerPkg = pkg.lowercase()
        val lowerLabel = label.lowercase()
        return lowerPkg == "com.android.systemui" ||
            lowerPkg.contains(".dialer") ||
            lowerPkg.contains("deskclock") ||
            lowerPkg.contains("clockpackage") ||
            lowerPkg == context.packageName ||
            (lowerPkg.startsWith("com.android.") && (lowerLabel == "phone" || lowerLabel == "clock"))
    }

    fun isPackageProductive(pkg: String, label: String = ""): Boolean {
        val combined = "${pkg.lowercase()} ${label.lowercase()}"
        return productiveHints.any { combined.contains(it) }
    }
}

