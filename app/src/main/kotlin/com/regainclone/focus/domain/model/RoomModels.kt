package com.regainclone.focus.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class RoomParticipant(
    val id: String,
    val name: String,
    val currentTag: String,
    val minutesFocusedToday: Int,
    val isActivelyFocusing: Boolean
)

@Serializable
data class FocusRoom(
    val id: String,
    val code: String,
    val name: String,
    val topicTag: String,
    val activeMembers: Int,
    val totalMinutesToday: Int,
    val participants: List<RoomParticipant>
)

@Serializable
data class LeaderboardEntry(
    val rank: Int,
    val userId: String,
    val displayName: String,
    val weeklyFocusMinutes: Int,
    val streakDays: Int,
    val isCurrentUser: Boolean = false
)

data class RoomsDashboard(
    val rooms: List<FocusRoom>,
    val leaderboard: List<LeaderboardEntry>,
    val joinedRoomId: String?,
    val endpointLabel: String,
    val lastSyncedEpochMs: Long,
    val isUsingDemoLocalAdapter: Boolean
)

