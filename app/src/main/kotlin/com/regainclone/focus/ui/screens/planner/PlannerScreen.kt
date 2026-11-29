package com.regainclone.focus.ui.screens.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.regainclone.focus.domain.model.DayOfWeekBit
import com.regainclone.focus.domain.model.DefaultFocusTags
import com.regainclone.focus.domain.model.EmptyStateType
import com.regainclone.focus.domain.model.FocusSchedule
import com.regainclone.focus.domain.model.PermissionIssueType
import com.regainclone.focus.domain.model.UiState
import com.regainclone.focus.ui.screens.state.AppLoadFailureScreen
import com.regainclone.focus.ui.screens.state.EmptyStateCard
import com.regainclone.focus.ui.screens.state.LoadingStateScreen
import com.regainclone.focus.ui.theme.FocusAmber
import com.regainclone.focus.ui.theme.FocusCrimson
import com.regainclone.focus.ui.theme.FocusIndigo
import com.regainclone.focus.ui.theme.FocusMint
import com.regainclone.focus.ui.theme.ObsidianBorder
import com.regainclone.focus.ui.theme.ObsidianSurface
import com.regainclone.focus.ui.theme.ObsidianSurfaceElevated
import com.regainclone.focus.ui.theme.ResponsiveLayout
import com.regainclone.focus.ui.viewmodel.PlannerUiData

@Composable
fun PlannerScreen(
    uiState: UiState<PlannerUiData>,
    onSelectDay: (DayOfWeekBit) -> Unit,
    onSaveSchedule: (FocusSchedule) -> Unit,
    onToggleSchedule: (Long, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onToggleSilentFocus: (Boolean) -> Unit,
    onClearHeldNotifications: () -> Unit,
    onOpenSilentFocusPermission: (PermissionIssueType) -> Unit,
    onReload: () -> Unit,
    onResetSession: () -> Unit
) {
    when (uiState) {
        is UiState.Loading -> LoadingStateScreen("Loading focus schedules...")
        is UiState.GenericError -> AppLoadFailureScreen(
            title = uiState.title,
            message = uiState.message,
            diagnosticLog = uiState.diagnosticLog,
            onReloadSafely = onReload,
            onResetActiveSession = onResetSession
        )
        is UiState.Success -> {
            PlannerContent(
                data = uiState.data,
                onSelectDay = onSelectDay,
                onSaveSchedule = onSaveSchedule,
                onToggleSchedule = onToggleSchedule,
                onDeleteSchedule = onDeleteSchedule,
                onToggleSilentFocus = onToggleSilentFocus,
                onClearHeldNotifications = onClearHeldNotifications,
                onOpenSilentFocusPermission = onOpenSilentFocusPermission
            )
        }
        else -> LoadingStateScreen()
    }
}

@Composable
private fun PlannerContent(
    data: PlannerUiData,
    onSelectDay: (DayOfWeekBit) -> Unit,
    onSaveSchedule: (FocusSchedule) -> Unit,
    onToggleSchedule: (Long, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onToggleSilentFocus: (Boolean) -> Unit,
    onClearHeldNotifications: () -> Unit,
    onOpenSilentFocusPermission: (PermissionIssueType) -> Unit
) {
    var editingSchedule by remember { mutableStateOf<FocusSchedule?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showAllDays by remember { mutableStateOf(false) }

    val daySchedules = data.schedules.filter { it.includesDay(data.selectedDay) }
    val listToShow = if (showAllDays || daySchedules.isEmpty()) data.schedules else daySchedules

    ResponsiveLayout(modifier = Modifier.fillMaxSize()) { spec ->
        val hPad = spec.horizontalPadding

        if (spec.useTwoColumn) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = hPad),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        PlannerHeaderRow(onAddClick = { editingSchedule = null; showCreateDialog = true })
                    }
                    item {
                        SilentFocusCard(
                            data = data,
                            onToggleSilentFocus = onToggleSilentFocus,
                            onOpenSilentFocusPermission = onOpenSilentFocusPermission
                        )
                    }
                    item {
                        WeeklyCalendarStrip(
                            schedules = data.schedules,
                            selectedDay = data.selectedDay,
                            showAllDays = showAllDays,
                            onSelectDay = { day ->
                                showAllDays = false
                                onSelectDay(day)
                            },
                            onToggleShowAll = { showAllDays = !showAllDays }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (data.schedules.isEmpty()) {
                        item {
                            EmptyStateCard(
                                type = EmptyStateType.NO_SCHEDULES,
                                onPrimaryAction = { editingSchedule = null; showCreateDialog = true }
                            )
                        }
                    } else {
                        item {
                            ScheduleListHeading(
                                selectedDay = data.selectedDay,
                                showAllDays = showAllDays,
                                dayCount = daySchedules.size,
                                totalCount = data.schedules.size
                            )
                        }
                        items(listToShow, key = { it.id }) { schedule ->
                            ScheduleCard(
                                schedule = schedule,
                                onEdit = { editingSchedule = schedule; showCreateDialog = true },
                                onToggle = { enabled -> onToggleSchedule(schedule.id, enabled) },
                                onDelete = { onDeleteSchedule(schedule.id) }
                            )
                        }
                    }

                    if (data.heldNotifications.isNotEmpty()) {
                        item {
                            HeldNotificationsInboxCard(
                                data = data,
                                onClearHeldNotifications = onClearHeldNotifications
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(hPad),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    PlannerHeaderRow(onAddClick = { editingSchedule = null; showCreateDialog = true })
                }
                item {
                    SilentFocusCard(
                        data = data,
                        onToggleSilentFocus = onToggleSilentFocus,
                        onOpenSilentFocusPermission = onOpenSilentFocusPermission
                    )
                }
                item {
                    WeeklyCalendarStrip(
                        schedules = data.schedules,
                        selectedDay = data.selectedDay,
                        showAllDays = showAllDays,
                        onSelectDay = { day ->
                            showAllDays = false
                            onSelectDay(day)
                        },
                        onToggleShowAll = { showAllDays = !showAllDays }
                    )
                }

                if (data.schedules.isEmpty()) {
                    item {
                        EmptyStateCard(
                            type = EmptyStateType.NO_SCHEDULES,
                            onPrimaryAction = { editingSchedule = null; showCreateDialog = true }
                        )
                    }
                } else {
                    item {
                        ScheduleListHeading(
                            selectedDay = data.selectedDay,
                            showAllDays = showAllDays,
                            dayCount = daySchedules.size,
                            totalCount = data.schedules.size
                        )
                    }
                    items(listToShow, key = { it.id }) { schedule ->
                        ScheduleCard(
                            schedule = schedule,
                            onEdit = { editingSchedule = schedule; showCreateDialog = true },
                            onToggle = { enabled -> onToggleSchedule(schedule.id, enabled) },
                            onDelete = { onDeleteSchedule(schedule.id) }
                        )
                    }
                }

                if (data.heldNotifications.isNotEmpty()) {
                    item {
                        HeldNotificationsInboxCard(
                            data = data,
                            onClearHeldNotifications = onClearHeldNotifications
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateOrEditScheduleDialog(
            existing = editingSchedule,
            onDismiss = { showCreateDialog = false },
            onSave = { schedule ->
                onSaveSchedule(schedule)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun PlannerHeaderRow(onAddClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Schedule Planner", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Sweep-line merged recurring blocks & Silent Focus",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = onAddClick,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = FocusMint, contentColor = Color(0xFF042419)),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add")
        }
    }
}

@Composable
private fun SilentFocusCard(
    data: PlannerUiData,
    onToggleSilentFocus: (Boolean) -> Unit,
    onOpenSilentFocusPermission: (PermissionIssueType) -> Unit
) {
    val silentReady = data.notificationListenerGranted && data.dndPolicyGranted
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (silentReady) ObsidianBorder else FocusIndigo.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.NotificationsPaused, contentDescription = null, tint = FocusIndigo)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Silent Focus & Notification Hold", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (silentReady) "DND & Notification queuing ready" else "Needs Notification Listener & DND access",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (silentReady) FocusMint else FocusAmber
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = data.preferences.silentFocusEnabled,
                    onCheckedChange = onToggleSilentFocus
                )
            }

            if (!silentReady) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onOpenSilentFocusPermission(PermissionIssueType.NOTIFICATION_DND) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Grant Notification & DND Access")
                }
            }
        }
    }
}

@Composable
private fun WeeklyCalendarStrip(
    schedules: List<FocusSchedule>,
    selectedDay: DayOfWeekBit,
    showAllDays: Boolean,
    onSelectDay: (DayOfWeekBit) -> Unit,
    onToggleShowAll: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DayOfWeekBit.entries.forEach { day ->
                val selected = !showAllDays && selectedDay == day
                val hasScheduleOnDay = schedules.any { it.enabled && it.includesDay(day) }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) FocusMint.copy(alpha = 0.2f) else ObsidianSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                        .border(1.dp, if (selected) FocusMint else ObsidianBorder, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectDay(day) }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = day.shortName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) FocusMint else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (hasScheduleOnDay) FocusMint else Color.Transparent)
                        )
                    }
                }
            }
        }
        if (schedules.isNotEmpty()) {
            FilterChip(
                selected = showAllDays,
                onClick = onToggleShowAll,
                label = { Text(if (showAllDays) "Showing All Days" else "Show All Schedules (${schedules.size})") }
            )
        }
    }
}

@Composable
private fun ScheduleListHeading(
    selectedDay: DayOfWeekBit,
    showAllDays: Boolean,
    dayCount: Int,
    totalCount: Int
) {
    Text(
        text = when {
            showAllDays -> "All Recurring Schedules ($totalCount)"
            dayCount > 0 -> "Schedules for ${selectedDay.shortName} ($dayCount)"
            else -> "No schedules on ${selectedDay.shortName} — showing all ($totalCount)"
        },
        style = MaterialTheme.typography.titleMedium
    )
}

@Composable
private fun HeldNotificationsInboxCard(
    data: PlannerUiData,
    onClearHeldNotifications: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Held Notifications (${data.heldNotifications.size})", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onClearHeldNotifications) { Text("Clear") }
            }
            data.heldNotifications.take(8).forEach { n ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = FocusIndigo, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${n.appName} • ${n.title}", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(n.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleCard(
    schedule: FocusSchedule,
    onEdit: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = FocusMint)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(schedule.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${schedule.formattedTimeRange()} • ${schedule.formattedDays()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(checked = schedule.enabled, onCheckedChange = onToggle)
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TagBadge(schedule.tag, FocusMint)
                    if (schedule.strictMode) TagBadge("Strict", FocusAmber)
                    if (schedule.silentFocus) TagBadge("Silent", FocusIndigo)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete schedule", tint = FocusCrimson)
                }
            }
        }
    }
}

@Composable
private fun TagBadge(label: String, tint: Color) {
    Surface(shape = RoundedCornerShape(999.dp), color = tint.copy(alpha = 0.14f)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateOrEditScheduleDialog(
    existing: FocusSchedule?,
    onDismiss: () -> Unit,
    onSave: (FocusSchedule) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "Study Hours") }
    var tag by remember { mutableStateOf(existing?.tag ?: "Study") }
    var daysMask by remember { mutableIntStateOf(existing?.daysOfWeekMask ?: 0b0011111) }
    var startHour by remember { mutableIntStateOf(existing?.startHour ?: 9) }
    var startMinute by remember { mutableIntStateOf(existing?.startMinute ?: 0) }
    var endHour by remember { mutableIntStateOf(existing?.endHour ?: 12) }
    var endMinute by remember { mutableIntStateOf(existing?.endMinute ?: 0) }
    var strictMode by remember { mutableStateOf(existing?.strictMode ?: false) }
    var silentFocus by remember { mutableStateOf(existing?.silentFocus ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Focus Schedule" else "Edit Focus Schedule") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 390.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = title == "Study Hours",
                            onClick = {
                                title = "Study Hours"; tag = "Study"; startHour = 9; startMinute = 0; endHour = 12; endMinute = 0; daysMask = 0b0011111
                            },
                            label = { Text("Study Hours") }
                        )
                        FilterChip(
                            selected = title == "Bedtime Detox",
                            onClick = {
                                title = "Bedtime Detox"; tag = "Reading"; startHour = 22; startMinute = 30; endHour = 6; endMinute = 30; daysMask = 0b1111111; silentFocus = true
                            },
                            label = { Text("Bedtime Detox") }
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Schedule Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Days", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DayOfWeekBit.entries.forEach { day ->
                                val active = (daysMask and day.mask) != 0
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        daysMask = if (active) daysMask and day.mask.inv() else daysMask or day.mask
                                    },
                                    label = { Text(day.shortName) }
                                )
                            }
                        }
                    }
                }
                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimeStepper("Start", startHour, startMinute, onHourChange = { startHour = it }, onMinChange = { startMinute = it })
                        TimeStepper("End", endHour, endMinute, onHourChange = { endHour = it }, onMinChange = { endMinute = it })
                    }
                }
                item {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DefaultFocusTags.builtIn.forEach { t ->
                            FilterChip(selected = tag == t, onClick = { tag = t }, label = { Text(t) })
                        }
                    }
                }
                item {
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Strict Mode")
                            Switch(checked = strictMode, onCheckedChange = { strictMode = it })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Silent Focus (DND + Hold)")
                            Switch(checked = silentFocus, onCheckedChange = { silentFocus = it })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    FocusSchedule(
                        id = existing?.id ?: 0L,
                        title = title.trim().ifBlank { "Focus Block" },
                        daysOfWeekMask = if (daysMask == 0) 0b1111111 else daysMask,
                        startHour = startHour,
                        startMinute = startMinute,
                        endHour = endHour,
                        endMinute = endMinute,
                        tag = tag,
                        strictMode = strictMode,
                        silentFocus = silentFocus,
                        enabled = existing?.enabled ?: true
                    )
                )
            }) { Text("Save Schedule") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TimeStepper(
    label: String,
    hour: Int,
    minute: Int,
    onHourChange: (Int) -> Unit,
    onMinChange: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianSurfaceElevated,
        modifier = Modifier.border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("%02d:%02d".format(hour, minute), style = MaterialTheme.typography.titleMedium)
            Row {
                TextButton(onClick = { onHourChange((hour + 23) % 24) }) { Text("-1h") }
                TextButton(onClick = { onHourChange((hour + 1) % 24) }) { Text("+1h") }
            }
            Row {
                TextButton(onClick = { onMinChange((minute + 45) % 60) }) { Text("-15m") }
                TextButton(onClick = { onMinChange((minute + 15) % 60) }) { Text("+15m") }
            }
        }
    }
}
