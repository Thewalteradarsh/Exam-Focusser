package com.regainclone.focus.ui.screens.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import com.regainclone.focus.domain.model.DailyScreenTimePoint
import com.regainclone.focus.domain.model.EmptyStateType
import com.regainclone.focus.domain.model.InsightsSnapshot
import com.regainclone.focus.domain.model.UiState
import com.regainclone.focus.ui.screens.state.AppLoadFailureScreen
import com.regainclone.focus.ui.screens.state.EmptyStateCard
import com.regainclone.focus.ui.screens.state.LoadingStateScreen
import com.regainclone.focus.ui.screens.state.UsageAccessMissingScreen
import com.regainclone.focus.ui.theme.FocusAmber
import com.regainclone.focus.ui.theme.FocusCrimson
import com.regainclone.focus.ui.theme.FocusIndigo
import com.regainclone.focus.ui.theme.FocusMint
import com.regainclone.focus.ui.theme.ObsidianBorder
import com.regainclone.focus.ui.theme.ObsidianSurface
import com.regainclone.focus.ui.theme.ObsidianSurfaceElevated
import com.regainclone.focus.ui.theme.ResponsiveLayout
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(
    uiState: UiState<InsightsSnapshot>,
    onGrantUsageAccess: () -> Unit,
    onRefresh: () -> Unit,
    onUpdateGoals: (Int, Int) -> Unit,
    onStartFirstFocusSession: () -> Unit,
    onResetSession: () -> Unit
) {
    when (uiState) {
        is UiState.Loading -> LoadingStateScreen("Analyzing screen time & focus history...")
        is UiState.PermissionError -> UsageAccessMissingScreen(
            onGrantUsageAccess = onGrantUsageAccess,
            onCheckAgain = onRefresh
        )
        is UiState.GenericError -> AppLoadFailureScreen(
            title = uiState.title,
            message = uiState.message,
            diagnosticLog = uiState.diagnosticLog,
            onReloadSafely = onRefresh,
            onResetActiveSession = onResetSession
        )
        is UiState.Success -> {
            InsightsContent(
                snapshot = uiState.data,
                onRefresh = onRefresh,
                onUpdateGoals = onUpdateGoals,
                onStartFirstFocusSession = onStartFirstFocusSession
            )
        }
        else -> LoadingStateScreen()
    }
}

@Composable
private fun InsightsContent(
    snapshot: InsightsSnapshot,
    onRefresh: () -> Unit,
    onUpdateGoals: (Int, Int) -> Unit,
    onStartFirstFocusSession: () -> Unit
) {
    var showGoalsDialog by remember { mutableStateOf(false) }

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
                        InsightsHeaderRow(onEditGoals = { showGoalsDialog = true }, onRefresh = onRefresh)
                    }
                    snapshot.analyticsReport?.let { report ->
                        item { FocusScoreCard(report = report, relapseRiskScore = snapshot.relapseRiskScore) }
                    }
                    item {
                        ScreenTimeAndStreakRow(snapshot = snapshot, stackVertically = false)
                    }
                    item {
                        WeeklyChartCard(snapshot = snapshot)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item { ProductiveVsDistractedCard(snapshot = snapshot) }
                    item {
                        if (!snapshot.hasFocusHistory) {
                            EmptyStateCard(
                                type = EmptyStateType.NO_FOCUS_HISTORY,
                                onPrimaryAction = onStartFirstFocusSession
                            )
                        } else {
                            TagDistributionCard(snapshot = snapshot)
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
                    InsightsHeaderRow(onEditGoals = { showGoalsDialog = true }, onRefresh = onRefresh)
                }
                snapshot.analyticsReport?.let { report ->
                    item { FocusScoreCard(report = report, relapseRiskScore = snapshot.relapseRiskScore) }
                }
                item {
                    ScreenTimeAndStreakRow(snapshot = snapshot, stackVertically = spec.isSmallPhone)
                }
                item { WeeklyChartCard(snapshot = snapshot) }
                item { ProductiveVsDistractedCard(snapshot = snapshot) }
                item {
                    if (!snapshot.hasFocusHistory) {
                        EmptyStateCard(
                            type = EmptyStateType.NO_FOCUS_HISTORY,
                            onPrimaryAction = onStartFirstFocusSession
                        )
                    } else {
                        TagDistributionCard(snapshot = snapshot)
                    }
                }
            }
        }
    }

    if (showGoalsDialog) {
        var screenGoal by remember { mutableIntStateOf(snapshot.dailyScreenTimeGoalMinutes) }
        var focusGoal by remember { mutableIntStateOf(snapshot.dailyFocusGoalMinutes) }
        AlertDialog(
            onDismissRequest = { showGoalsDialog = false },
            title = { Text("Update Daily Goals") },
            text = {
                Column {
                    Text("Daily Screen Time Limit: ${formatMinutes(screenGoal)}")
                    Slider(value = screenGoal.toFloat(), onValueChange = { screenGoal = it.toInt() }, valueRange = 60f..480f)
                    Spacer(Modifier.height(8.dp))
                    Text("Daily Focus Target: ${formatMinutes(focusGoal)}")
                    Slider(value = focusGoal.toFloat(), onValueChange = { focusGoal = it.toInt() }, valueRange = 15f..360f)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateGoals(screenGoal, focusGoal)
                    showGoalsDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showGoalsDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun InsightsHeaderRow(onEditGoals: () -> Unit, onRefresh: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Screen Time Insights", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "UsageStatsManager • 7-Day EMA & Focus Index",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row {
            IconButton(onClick = onEditGoals) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit daily goals")
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh insights")
            }
        }
    }
}

@Composable
private fun FocusScoreCard(
    report: com.regainclone.focus.engine.algorithms.FocusAnalyticsReport,
    relapseRiskScore: Int
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, FocusIndigo.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceElevated)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = FocusIndigo, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Weighted Focus Score", style = MaterialTheme.typography.labelLarge, color = FocusIndigo)
                }
                Spacer(Modifier.height(4.dp))
                Text(report.summaryLabel, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "EMA (α=0.3): ${report.productiveEmaMinutes.roundToInt()}m productive vs ${report.distractedEmaMinutes.roundToInt()}m distracted • Relapse risk $relapseRiskScore%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Surface(
                shape = CircleShape,
                color = FocusMint.copy(alpha = 0.16f),
                modifier = Modifier
                    .size(62.dp)
                    .border(1.5.dp, FocusMint, CircleShape)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${report.focusScore0To100}",
                        style = MaterialTheme.typography.titleLarge,
                        color = FocusMint
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenTimeAndStreakRow(
    snapshot: InsightsSnapshot,
    stackVertically: Boolean
) {
    if (stackVertically) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TodayScreenTimeCard(snapshot = snapshot, modifier = Modifier.fillMaxWidth())
            StreakMiniCard(snapshot = snapshot, modifier = Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TodayScreenTimeCard(snapshot = snapshot, modifier = Modifier.weight(1.3f))
            StreakMiniCard(snapshot = snapshot, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun TodayScreenTimeCard(snapshot: InsightsSnapshot, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Today's Screen Time", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                text = formatMinutes(snapshot.todayScreenTimeMinutes),
                style = MaterialTheme.typography.headlineMedium,
                color = if (snapshot.todayScreenTimeMinutes <= snapshot.dailyScreenTimeGoalMinutes) FocusMint else FocusCrimson
            )
            Spacer(Modifier.height(8.dp))
            val ratio = (snapshot.todayScreenTimeMinutes.toFloat() / snapshot.dailyScreenTimeGoalMinutes.coerceAtLeast(1)).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (snapshot.todayScreenTimeMinutes <= snapshot.dailyScreenTimeGoalMinutes) FocusMint else FocusCrimson,
                trackColor = ObsidianBorder
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Goal: ${formatMinutes(snapshot.dailyScreenTimeGoalMinutes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StreakMiniCard(snapshot: InsightsSnapshot, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = FocusAmber, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Streak", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text("${snapshot.currentStreakDays} days", style = MaterialTheme.typography.headlineMedium, color = FocusAmber)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Best: ${snapshot.bestStreakDays}d • ${formatMinutes(snapshot.totalFocusMinutesAllTime)} focus",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WeeklyChartCard(snapshot: InsightsSnapshot) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("7-Day Screen Time", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot("Productive", FocusMint)
                LegendDot("Distracted", FocusCrimson)
                LegendDot("Goal", FocusAmber)
            }
            Spacer(Modifier.height(14.dp))
            WeeklyScreenTimeChart(
                points = snapshot.weeklyScreenTime,
                goalMinutes = snapshot.dailyScreenTimeGoalMinutes
            )
        }
    }
}

@Composable
private fun ProductiveVsDistractedCard(snapshot: InsightsSnapshot) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Productive vs. Distracted Today", style = MaterialTheme.typography.titleMedium)
            val total = (snapshot.productiveMinutesToday + snapshot.distractedMinutesToday).coerceAtLeast(1)
            val prodFrac = snapshot.productiveMinutesToday.toFloat() / total.toFloat()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(FocusCrimson.copy(alpha = 0.75f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(prodFrac.coerceIn(0.03f, 1f))
                        .height(12.dp)
                        .background(FocusMint)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Productive: ${formatMinutes(snapshot.productiveMinutesToday)}", style = MaterialTheme.typography.labelMedium, color = FocusMint)
                Text("Other/Social: ${formatMinutes(snapshot.distractedMinutesToday)}", style = MaterialTheme.typography.labelMedium, color = FocusCrimson)
            }

            if (snapshot.topUsedApps.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text("Most Used Today", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                snapshot.topUsedApps.forEach { app ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (app.isProductive) FocusMint else FocusCrimson)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(app.appName, style = MaterialTheme.typography.bodyLarge)
                        }
                        Text(formatMinutes(app.minutesUsed), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun TagDistributionCard(snapshot: InsightsSnapshot) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Focus Tag Distribution", style = MaterialTheme.typography.titleMedium)
            val maxTagMin = snapshot.tagBreakdown.maxOfOrNull { it.totalMinutes }?.coerceAtLeast(1) ?: 1
            snapshot.tagBreakdown.forEach { item ->
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${item.tag} (${item.sessionCount} sessions)", style = MaterialTheme.typography.bodyLarge)
                        Text(formatMinutes(item.totalMinutes), style = MaterialTheme.typography.labelLarge, color = FocusIndigo)
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (item.totalMinutes.toFloat() / maxTagMin.toFloat()).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = FocusIndigo,
                        trackColor = ObsidianBorder
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyScreenTimeChart(
    points: List<DailyScreenTimePoint>,
    goalMinutes: Int
) {
    var selectedIdx by remember { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }
    val maxY = maxOf(
        goalMinutes,
        points.maxOfOrNull { it.totalMinutes } ?: 60
    ).coerceAtLeast(60)

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
        ) {
            val count = points.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.44f).coerceAtMost(28.dp.toPx())

            val goalY = size.height * (1f - (goalMinutes.toFloat() / maxY.toFloat()).coerceIn(0f, 1f))
            drawLine(
                color = FocusAmber.copy(alpha = 0.7f),
                start = Offset(0f, goalY),
                end = Offset(size.width, goalY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )

            points.forEachIndexed { idx, point ->
                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                val totalHeight = size.height * (point.totalMinutes.toFloat() / maxY.toFloat()).coerceIn(0f, 1f)
                val prodHeight = if (point.totalMinutes > 0) {
                    totalHeight * (point.productiveMinutes.toFloat() / point.totalMinutes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val distHeight = (totalHeight - prodHeight).coerceAtLeast(0f)

                val baseLine = size.height
                if (totalHeight <= 2f) {
                    drawRoundRect(
                        color = ObsidianBorder,
                        topLeft = Offset(x, baseLine - 4.dp.toPx()),
                        size = Size(barWidth, 4.dp.toPx()),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                } else {
                    if (distHeight > 0f) {
                        drawRoundRect(
                            color = FocusCrimson.copy(alpha = if (idx == selectedIdx) 1f else 0.7f),
                            topLeft = Offset(x, baseLine - totalHeight),
                            size = Size(barWidth, distHeight),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                    if (prodHeight > 0f) {
                        drawRoundRect(
                            color = FocusMint.copy(alpha = if (idx == selectedIdx) 1f else 0.75f),
                            topLeft = Offset(x, baseLine - prodHeight),
                            size = Size(barWidth, prodHeight),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            points.forEachIndexed { idx, p ->
                Text(
                    text = p.dayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (idx == selectedIdx) FocusMint else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { selectedIdx = idx }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }

        points.getOrNull(selectedIdx)?.let { sel ->
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianSurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${sel.dayLabel}: ${formatMinutes(sel.totalMinutes)} total (${formatMinutes(sel.productiveMinutes)} productive)",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatMinutes(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
