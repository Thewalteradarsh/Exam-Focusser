package com.regainclone.focus.data.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.regainclone.focus.RegainApplication
import com.regainclone.focus.domain.model.FocusSchedule
import com.regainclone.focus.engine.algorithms.MergedScheduleInterval
import com.regainclone.focus.engine.algorithms.ScheduleIntervalEngine
import com.regainclone.focus.engine.algorithms.ScheduleTransitionType
import com.regainclone.focus.receiver.BootAndAlarmReceiver
import com.regainclone.focus.service.FocusTimerService
import java.util.concurrent.TimeUnit

class ScheduleAlarmManager(
    private val context: Context,
    private val intervalEngine: ScheduleIntervalEngine = ScheduleIntervalEngine()
) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /**
     * Merges overlapping schedules via O(n log n) Sweep-Line and schedules ONLY
     * the single next transition from the Min-Heap PriorityQueue with AlarmManager.
     */
    fun rescheduleAll(schedules: List<FocusSchedule>) {
        cancelSingleNextAlarmSlots()

        val nextTransition = intervalEngine.findNextTransition(schedules)
        if (nextTransition != null) {
            val action = when (nextTransition.type) {
                ScheduleTransitionType.START -> BootAndAlarmReceiver.ACTION_SCHEDULE_START
                ScheduleTransitionType.END -> BootAndAlarmReceiver.ACTION_SCHEDULE_END
            }
            val requestCode = when (nextTransition.type) {
                ScheduleTransitionType.START -> NEXT_START_REQ_CODE
                ScheduleTransitionType.END -> NEXT_END_REQ_CODE
            }
            val pending = buildPendingIntent(
                interval = nextTransition.interval,
                action = action,
                requestCode = requestCode
            )
            setAlarmSafely(
                triggerAtMs = intervalEngine.epochMinutesToMillis(nextTransition.triggerEpochMin),
                pendingIntent = pending
            )
        }

        if (schedules.any { it.enabled }) {
            ensurePeriodicWorkManagerSync()
        } else {
            WorkManager.getInstance(context).cancelUniqueWork("regain_schedule_sync")
        }
    }

    fun cancelSchedule(@Suppress("UNUSED_PARAMETER") scheduleId: Long) {
        cancelSingleNextAlarmSlots()
    }

    private fun cancelSingleNextAlarmSlots() {
        val startPending = PendingIntent.getBroadcast(
            context,
            NEXT_START_REQ_CODE,
            Intent(context, BootAndAlarmReceiver::class.java).setAction(BootAndAlarmReceiver.ACTION_SCHEDULE_START),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val endPending = PendingIntent.getBroadcast(
            context,
            NEXT_END_REQ_CODE,
            Intent(context, BootAndAlarmReceiver::class.java).setAction(BootAndAlarmReceiver.ACTION_SCHEDULE_END),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(startPending)
        alarmManager.cancel(endPending)
    }

    private fun setAlarmSafely(triggerAtMs: Long, pendingIntent: PendingIntent) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            }
        }
    }

    private fun buildPendingIntent(
        interval: MergedScheduleInterval,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, BootAndAlarmReceiver::class.java).apply {
            this.action = action
            putExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_ID, interval.primaryScheduleId)
            putExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_TITLE, interval.title)
            putExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_TAG, interval.tag)
            putExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_STRICT, interval.strictMode)
            putExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_SILENT, interval.silentFocus)
            putExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_DURATION_MIN, interval.durationMinutes)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun findActiveIntervalNow(schedules: List<FocusSchedule>): MergedScheduleInterval? {
        return intervalEngine.findActiveIntervalNow(schedules)
    }

    private fun ensurePeriodicWorkManagerSync() {
        val request = PeriodicWorkRequestBuilder<ScheduleSyncWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "regain_schedule_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        private const val NEXT_START_REQ_CODE = 8101
        private const val NEXT_END_REQ_CODE = 8102
    }
}

class ScheduleSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val app = applicationContext as RegainApplication
            val schedules = app.container.scheduleRepository.getAllSchedulesOnce()
            app.container.scheduleAlarmManager.rescheduleAll(schedules)

            val activeSession = app.container.focusSessionRepository.getActiveSessionOnce()
            if (!activeSession.isActive) {
                val activeInterval = app.container.scheduleAlarmManager.findActiveIntervalNow(schedules)
                if (activeInterval != null) {
                    FocusTimerService.startScheduledSession(
                        context = applicationContext,
                        scheduleId = activeInterval.primaryScheduleId,
                        tag = activeInterval.tag,
                        durationMinutes = activeInterval.durationMinutes,
                        strictMode = activeInterval.strictMode,
                        silentFocus = activeInterval.silentFocus
                    )
                }
            }
            Result.success()
        }.getOrElse { Result.retry() }
    }
}
