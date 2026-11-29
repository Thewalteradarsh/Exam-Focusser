package com.regainclone.focus.ui.screens.rooms

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.regainclone.focus.domain.model.FocusRoom
import com.regainclone.focus.domain.model.RoomsDashboard
import com.regainclone.focus.domain.model.UiState
import com.regainclone.focus.ui.screens.state.AppLoadFailureScreen
import com.regainclone.focus.ui.screens.state.LoadingStateScreen
import com.regainclone.focus.ui.screens.state.NoInternetScreen
import com.regainclone.focus.ui.theme.FocusAmber
import com.regainclone.focus.ui.theme.FocusIndigo
import com.regainclone.focus.ui.theme.FocusMint
import com.regainclone.focus.ui.theme.ObsidianBorder
import com.regainclone.focus.ui.theme.ObsidianSurface
import com.regainclone.focus.ui.theme.ObsidianSurfaceElevated
import com.regainclone.focus.ui.theme.ResponsiveLayout

@Composable
fun RoomsScreen(
    uiState: UiState<RoomsDashboard>,
    currentDisplayName: String,
    currentEndpoint: String,
    onSyncRooms: () -> Unit,
    onSwitchToSoloFocus: () -> Unit,
    onOpenNetworkSettings: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onLeaveRoom: () -> Unit,
    onCreateRoom: (String, String) -> Unit,
    onUpdateSyncProfile: (String, String) -> Unit,
    onResetSession: () -> Unit
) {
    LaunchedEffect(Unit) {
        onSyncRooms()
    }

    when (uiState) {
        is UiState.Loading -> LoadingStateScreen("Checking connection & syncing focus rooms...")
        is UiState.NoInternet -> NoInternetScreen(
            onRetryConnection = onSyncRooms,
            onSwitchToSoloFocus = onSwitchToSoloFocus,
            onOpenNetworkSettings = onOpenNetworkSettings
        )
        is UiState.GenericError -> AppLoadFailureScreen(
            title = uiState.title,
            message = uiState.message,
            diagnosticLog = uiState.diagnosticLog,
            onReloadSafely = onSyncRooms,
            onResetActiveSession = onResetSession
        )
        is UiState.Success -> {
            RoomsSuccessContent(
                dashboard = uiState.data,
                currentDisplayName = currentDisplayName,
                currentEndpoint = currentEndpoint,
                onSyncRooms = onSyncRooms,
                onJoinRoom = onJoinRoom,
                onLeaveRoom = onLeaveRoom,
                onCreateRoom = onCreateRoom,
                onUpdateSyncProfile = onUpdateSyncProfile
            )
        }
        else -> LoadingStateScreen()
    }
}

@Composable
private fun RoomsSuccessContent(
    dashboard: RoomsDashboard,
    currentDisplayName: String,
    currentEndpoint: String,
    onSyncRooms: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onLeaveRoom: () -> Unit,
    onCreateRoom: (String, String) -> Unit,
    onUpdateSyncProfile: (String, String) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showEndpointDialog by remember { mutableStateOf(false) }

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
                        .weight(1.1f)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        RoomsHeaderRow(
                            onOpenSettings = { showEndpointDialog = true },
                            onSync = onSyncRooms
                        )
                    }
                    item {
                        EndpointStatusCard(
                            dashboard = dashboard,
                            onCreateRoom = { showCreateDialog = true }
                        )
                    }
                    item { Text("Live Study Rooms", style = MaterialTheme.typography.titleMedium) }
                    items(dashboard.rooms, key = { it.id }) { room ->
                        FocusRoomCard(
                            room = room,
                            isJoined = dashboard.joinedRoomId == room.id,
                            onJoin = { onJoinRoom(room.id) },
                            onLeave = onLeaveRoom
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item { LeaderboardCard(dashboard = dashboard) }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(hPad),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    RoomsHeaderRow(
                        onOpenSettings = { showEndpointDialog = true },
                        onSync = onSyncRooms
                    )
                }
                item {
                    EndpointStatusCard(
                        dashboard = dashboard,
                        onCreateRoom = { showCreateDialog = true }
                    )
                }
                item { Text("Live Study Rooms", style = MaterialTheme.typography.titleMedium) }
                items(dashboard.rooms, key = { it.id }) { room ->
                    FocusRoomCard(
                        room = room,
                        isJoined = dashboard.joinedRoomId == room.id,
                        onJoin = { onJoinRoom(room.id) },
                        onLeave = onLeaveRoom
                    )
                }
                item { LeaderboardCard(dashboard = dashboard) }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var tag by remember { mutableStateOf("Study") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Focus Room") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Room Name") }, singleLine = true)
                    OutlinedTextField(value = tag, onValueChange = { tag = it }, label = { Text("Topic Tag") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateRoom(name, tag)
                    showCreateDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showEndpointDialog) {
        var displayName by remember { mutableStateOf(currentDisplayName) }
        var endpoint by remember { mutableStateOf(currentEndpoint) }
        AlertDialog(
            onDismissRequest = { showEndpointDialog = false },
            title = { Text("Room Sync Adapter") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Endpoint URL or local://demo-sync") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateSyncProfile(displayName, endpoint)
                    showEndpointDialog = false
                }) { Text("Save & Sync") }
            },
            dismissButton = {
                TextButton(onClick = { showEndpointDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RoomsHeaderRow(onOpenSettings: () -> Unit, onSync: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Focus Rooms", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Study together & weekly accountability",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row {
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = "Configure room endpoint")
            }
            IconButton(onClick = onSync) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Sync rooms")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EndpointStatusCard(
    dashboard: RoomsDashboard,
    onCreateRoom: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = FocusMint.copy(alpha = 0.12f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, FocusMint.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
    ) {
        FlowRow(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(0.68f)) {
                Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = FocusMint)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (dashboard.isUsingDemoLocalAdapter) "Online • Sync-Ready Local Room Adapter" else "Online • Connected to Custom Server",
                        style = MaterialTheme.typography.labelLarge,
                        color = FocusMint
                    )
                    Text(
                        text = "Endpoint: ${dashboard.endpointLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = onCreateRoom,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FocusMint, contentColor = Color(0xFF042419)),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Room")
            }
        }
    }
}

@Composable
private fun LeaderboardCard(dashboard: RoomsDashboard) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = FocusAmber)
                Spacer(Modifier.width(8.dp))
                Text("Weekly Focus Leaderboard", style = MaterialTheme.typography.titleMedium)
            }

            dashboard.leaderboard.forEach { entry ->
                val highlight = entry.isCurrentUser
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (highlight) FocusMint.copy(alpha = 0.14f) else ObsidianSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (highlight) FocusMint.copy(alpha = 0.5f) else Color.Transparent,
                            RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${entry.rank}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (entry.rank <= 3) FocusAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(32.dp)
                            )
                            Column {
                                Text(entry.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal)
                                Text("${entry.streakDays}d streak", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            text = "${entry.weeklyFocusMinutes / 60}h ${entry.weeklyFocusMinutes % 60}m",
                            style = MaterialTheme.typography.labelLarge,
                            color = FocusMint
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusRoomCard(
    room: FocusRoom,
    isJoined: Boolean,
    onJoin: () -> Unit,
    onLeave: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (isJoined) FocusMint else ObsidianBorder, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = FocusIndigo)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(room.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${room.code} • ${room.topicTag} • ${room.activeMembers} focusing",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (isJoined) {
                    OutlinedButton(onClick = onLeave, modifier = Modifier.heightIn(min = 44.dp)) {
                        Text("Leave")
                    }
                } else {
                    Button(
                        onClick = onJoin,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FocusIndigo, contentColor = Color(0xFF0A0D12)),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text("Join")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            room.participants.take(3).forEach { member ->
                Row(
                    modifier = Modifier.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (member.isActivelyFocusing) FocusMint else FocusAmber)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${member.name} • ${member.currentTag} (${member.minutesFocusedToday}m)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
