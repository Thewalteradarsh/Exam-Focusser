package com.regainclone.focus

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.content.edit
import com.regainclone.focus.data.local.datastore.FocusPreferencesDataStore
import com.regainclone.focus.data.local.db.RegainDatabase
import com.regainclone.focus.data.repository.AppBlockerRepositoryImpl
import com.regainclone.focus.data.repository.FocusRoomRepositoryImpl
import com.regainclone.focus.data.repository.FocusSessionRepositoryImpl
import com.regainclone.focus.data.repository.InsightsRepositoryImpl
import com.regainclone.focus.data.repository.ScheduleRepositoryImpl
import com.regainclone.focus.data.system.AmbientAudioEngine
import com.regainclone.focus.data.system.InstalledAppsDataSource
import com.regainclone.focus.data.system.NetworkMonitor
import com.regainclone.focus.data.system.OverlayPromptManager
import com.regainclone.focus.data.system.PermissionHealthChecker
import com.regainclone.focus.data.system.ScheduleAlarmManager
import com.regainclone.focus.data.system.UsageStatsDataSource
import com.regainclone.focus.domain.repository.AppBlockerRepository
import com.regainclone.focus.domain.repository.FocusRoomRepository
import com.regainclone.focus.domain.repository.FocusSessionRepository
import com.regainclone.focus.domain.repository.InsightsRepository
import com.regainclone.focus.domain.repository.PreferencesRepository
import com.regainclone.focus.domain.repository.ScheduleRepository
import com.regainclone.focus.domain.usecase.BuildCompanionStateUseCase
import com.regainclone.focus.domain.usecase.CalculateStreakUseCase
import com.regainclone.focus.domain.usecase.EvaluateBlockingDecisionUseCase
import com.regainclone.focus.engine.algorithms.AdaptiveFrictionEngine
import com.regainclone.focus.engine.algorithms.FocusAnalyticsEngine
import com.regainclone.focus.engine.algorithms.FocusStateMachine
import com.regainclone.focus.engine.algorithms.ScheduleIntervalEngine
import com.regainclone.focus.engine.algorithms.TamperHeuristicEngine
import java.io.PrintWriter
import java.io.StringWriter

class AppContainer(context: Context) {
    val database: RegainDatabase = RegainDatabase.getInstance(context)
    val preferencesDataStore: FocusPreferencesDataStore = FocusPreferencesDataStore(context)
    val preferencesRepository: PreferencesRepository = preferencesDataStore

    val permissionHealthChecker: PermissionHealthChecker = PermissionHealthChecker(context)
    val networkMonitor: NetworkMonitor = NetworkMonitor(context)
    val installedAppsDataSource: InstalledAppsDataSource = InstalledAppsDataSource(context)
    val usageStatsDataSource: UsageStatsDataSource = UsageStatsDataSource(context, installedAppsDataSource)
    val ambientAudioEngine: AmbientAudioEngine = AmbientAudioEngine(context)
    val overlayPromptManager: OverlayPromptManager = OverlayPromptManager(context)

    val focusStateMachine: FocusStateMachine = FocusStateMachine()
    val scheduleIntervalEngine: ScheduleIntervalEngine = ScheduleIntervalEngine()
    val adaptiveFrictionEngine: AdaptiveFrictionEngine = AdaptiveFrictionEngine()
    val focusAnalyticsEngine: FocusAnalyticsEngine = FocusAnalyticsEngine()
    val tamperHeuristicEngine: TamperHeuristicEngine = TamperHeuristicEngine()

    val scheduleAlarmManager: ScheduleAlarmManager = ScheduleAlarmManager(context, scheduleIntervalEngine)

    val calculateStreakUseCase: CalculateStreakUseCase = CalculateStreakUseCase()
    val evaluateBlockingDecisionUseCase: EvaluateBlockingDecisionUseCase = EvaluateBlockingDecisionUseCase()
    val buildCompanionStateUseCase: BuildCompanionStateUseCase = BuildCompanionStateUseCase()

    val focusSessionRepository: FocusSessionRepository = FocusSessionRepositoryImpl(
        activeSessionDao = database.activeSessionDao(),
        recordDao = database.focusSessionRecordDao()
    )

    val appBlockerRepository: AppBlockerRepository = AppBlockerRepositoryImpl(
        appRuleDao = database.appRuleDao(),
        channelDao = database.whitelistedChannelDao(),
        websiteRuleDao = database.websiteRuleDao(),
        installedAppsDataSource = installedAppsDataSource,
        usageStatsDataSource = usageStatsDataSource
    )

    val scheduleRepository: ScheduleRepository = ScheduleRepositoryImpl(
        scheduleDao = database.focusScheduleDao(),
        heldNotificationDao = database.heldNotificationDao(),
        scheduleAlarmManager = scheduleAlarmManager
    )

    val insightsRepository: InsightsRepository = InsightsRepositoryImpl(
        usageStatsDataSource = usageStatsDataSource,
        calculateStreakUseCase = calculateStreakUseCase,
        focusAnalyticsEngine = focusAnalyticsEngine,
        adaptiveFrictionEngine = adaptiveFrictionEngine
    )

    val focusRoomRepository: FocusRoomRepository = FocusRoomRepositoryImpl(
        networkMonitor = networkMonitor
    )
}

class RegainApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()
        installCrashSafeDiagnosticLogger()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val timerChannel = NotificationChannel(
            CHANNEL_FOCUS_TIMER,
            "Focus Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent focus session countdown and shield status"
            setShowBadge(false)
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_FOCUS_ALERTS,
            "Focus Milestones & Schedules",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Session completion and scheduled focus notifications"
        }

        nm.createNotificationChannel(timerChannel)
        nm.createNotificationChannel(alertsChannel)
    }

    private fun installCrashSafeDiagnosticLogger() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val diagnostic = buildString {
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (API ${Build.VERSION.SDK_INT})")
                    appendLine("Thread: ${thread.name}")
                    appendLine("Error: ${throwable::class.java.simpleName}: ${throwable.message}")
                    appendLine(sw.toString().take(3000))
                }
                getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                    .edit(commit = true) {
                        putString(KEY_CRASH_LOG, diagnostic)
                    }
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun consumeLastCrashDiagnostic(): String? {
        val prefs = getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY_CRASH_LOG, null)
    }

    fun clearLastCrashDiagnostic() {
        getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
            .edit {
                remove(KEY_CRASH_LOG)
            }
    }

    companion object {
        const val CHANNEL_FOCUS_TIMER = "focus_timer_channel"
        const val CHANNEL_FOCUS_ALERTS = "focus_alerts_channel"
        private const val CRASH_PREFS = "regain_crash_diag"
        private const val KEY_CRASH_LOG = "last_crash_log"
    }
}
