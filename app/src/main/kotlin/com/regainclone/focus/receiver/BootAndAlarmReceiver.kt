package com.regainclone.focus.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.regainclone.focus.RegainApplication
import com.regainclone.focus.service.FocusTimerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Exported receiver dedicated strictly to OS system boot / upgrade broadcasts.
 */
class BootAndAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val app = context.applicationContext as? RegainApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val active = app.container.focusSessionRepository.getActiveSessionOnce()
                if (active.isActive) {
                    FocusTimerService.restoreOnBoot(context)
                }
                val schedules = app.container.scheduleRepository.getAllSchedulesOnce()
                app.container.scheduleAlarmManager.rescheduleAll(schedules)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SCHEDULE_START = "com.regainclone.focus.ACTION_SCHEDULE_START"
        const val ACTION_SCHEDULE_END = "com.regainclone.focus.ACTION_SCHEDULE_END"
        const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
        const val EXTRA_SCHEDULE_TITLE = "extra_schedule_title"
        const val EXTRA_SCHEDULE_TAG = "extra_schedule_tag"
        const val EXTRA_SCHEDULE_STRICT = "extra_schedule_strict"
        const val EXTRA_SCHEDULE_SILENT = "extra_schedule_silent"
        const val EXTRA_SCHEDULE_DURATION_MIN = "extra_schedule_duration_min"
    }
}

/**
 * Unexported internal receiver for AlarmManager focus schedule transitions.
 */
class ScheduleAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != BootAndAlarmReceiver.ACTION_SCHEDULE_START &&
            action != BootAndAlarmReceiver.ACTION_SCHEDULE_END
        ) {
            return
        }
        val app = context.applicationContext as? RegainApplication ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    BootAndAlarmReceiver.ACTION_SCHEDULE_START -> {
                        val scheduleId = intent.getLongExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_ID, -1L)
                        val tag = intent.getStringExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_TAG) ?: "Scheduled Focus"
                        val duration = intent.getIntExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_DURATION_MIN, 60)
                        val strict = intent.getBooleanExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_STRICT, false)
                        val silent = intent.getBooleanExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_SILENT, true)

                        val current = app.container.focusSessionRepository.getActiveSessionOnce()
                        if (!current.isActive) {
                            FocusTimerService.startScheduledSession(
                                context = context,
                                scheduleId = scheduleId,
                                tag = tag,
                                durationMinutes = duration,
                                strictMode = strict,
                                silentFocus = silent
                            )
                        }
                    }

                    BootAndAlarmReceiver.ACTION_SCHEDULE_END -> {
                        val scheduleId = intent.getLongExtra(BootAndAlarmReceiver.EXTRA_SCHEDULE_ID, -1L)
                        val current = app.container.focusSessionRepository.getActiveSessionOnce()
                        if (current.isActive && current.activeScheduleId == scheduleId) {
                            FocusTimerService.stopSession(context, forceStop = true)
                        }
                    }
                }
                val schedules = app.container.scheduleRepository.getAllSchedulesOnce()
                app.container.scheduleAlarmManager.rescheduleAll(schedules)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
