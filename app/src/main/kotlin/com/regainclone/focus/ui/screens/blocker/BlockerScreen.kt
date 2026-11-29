package com.regainclone.focus.ui.screens.blocker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.core.graphics.createBitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.EmptyStateType
import com.regainclone.focus.domain.model.FocusPreferences
import com.regainclone.focus.domain.model.InstalledAppInfo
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
import com.regainclone.focus.ui.theme.ResponsiveSpec
import com.regainclone.focus.ui.viewmodel.BlockerAppFilter
import com.regainclone.focus.ui.viewmodel.BlockerUiData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun BlockerScreen(
    uiState: UiState<BlockerUiData>,
    onSetFilter: (BlockerAppFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onSetAppRule: (InstalledAppInfo, AppRuleType, Int) -> Unit,
    onUpdatePrefs: ((FocusPreferences) -> FocusPreferences) -> Unit,
    onAddChannel: (String) -> Unit,
    onRemoveChannel: (String) -> Unit,
    onAddWebsiteRule: (String, Boolean) -> Unit,
    onRemoveWebsiteRule: (String) -> Unit,
    onPreviewMindfulPause: () -> Unit,
    onOpenPermissionFix: (PermissionIssueType) -> Unit,
    onReloadApps: () -> Unit,
    onResetSession: () -> Unit
) {
    when (uiState) {
        is UiState.Loading -> LoadingStateScreen("Scanning installed apps...")
        is UiState.GenericError -> AppLoadFailureScreen(
            title = uiState.title,
            message = uiState.message,
            diagnosticLog = uiState.diagnosticLog,
            onReloadSafely = onReloadApps,
            onResetActiveSession = onResetSession
        )
        is UiState.Success -> {
            BlockerContent(
                data = uiState.data,
                onSetFilter = onSetFilter,
                onSearchChange = onSearchChange,
                onSetAppRule = onSetAppRule,
                onUpdatePrefs = onUpdatePrefs,
                onAddChannel = onAddChannel,
                onRemoveChannel = onRemoveChannel,
                onAddWebsiteRule = onAddWebsiteRule,
                onRemoveWebsiteRule = onRemoveWebsiteRule,
                onPreviewMindfulPause = onPreviewMindfulPause,
                onOpenPermissionFix = onOpenPermissionFix
            )
        }
        else -> LoadingStateScreen()
    }
}

@Composable
private fun BlockerContent(
    data: BlockerUiData,
    onSetFilter: (BlockerAppFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onSetAppRule: (InstalledAppInfo, AppRuleType, Int) -> Unit,
    onUpdatePrefs: ((FocusPreferences) -> FocusPreferences) -> Unit,
    onAddChannel: (String) -> Unit,
    onRemoveChannel: (String) -> Unit,
    onAddWebsiteRule: (String, Boolean) -> Unit,
    onRemoveWebsiteRule: (String) -> Unit,
    onPreviewMindfulPause: () -> Unit,
    onOpenPermissionFix: (PermissionIssueType) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var strictLockWarning by remember { mutableStateOf<String?>(null) }

    ResponsiveLayout(modifier = Modifier.fillMaxSize()) { spec ->
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = spec.horizontalPadding, vertical = 12.dp)) {
                Text("Distraction Blocker", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "${data.blockedAppsCount} guarded apps • Shorts, Study Mode & Web Shield",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (data.isStrictModeLocked || strictLockWarning != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FocusAmber.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, FocusAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = FocusAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = strictLockWarning ?: "Strict Mode Active: App limits cannot be relaxed mid-session.",
                                style = MaterialTheme.typography.labelMedium,
                                color = FocusAmber
                            )
                        }
                    }
                }
            }

            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = ObsidianSurface,
                contentColor = FocusMint
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Apps") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Shorts & Reels") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Study & Web") })
            }

            when (selectedTab) {
                0 -> AppsTabContent(
                    data = data,
                    spec = spec,
                    onSetFilter = onSetFilter,
                    onSearchChange = onSearchChange,
                    onSelectApp = { app ->
                        when {
                            app.isSystemProtected -> {
                                strictLockWarning = "${app.appName} is essential (Dialer/Clock/System) and can never be blocked."
                            }
                            data.isStrictModeLocked -> {
                                strictLockWarning = "Locked: Cannot modify ${app.appName} while Strict Mode session is running."
                            }
                            else -> {
                                strictLockWarning = null
                                editingApp = app
                            }
                        }
                    }
                )
                1 -> ShortsAndReelsTab(
                    data = data,
                    spec = spec,
                    onUpdatePrefs = onUpdatePrefs,
                    onPreviewMindfulPause = {
                        if (!data.isOverlayHealthy) {
                            onOpenPermissionFix(PermissionIssueType.OVERLAY)
                        } else {
                            onPreviewMindfulPause()
                        }
                    },
                    onOpenPermissionFix = onOpenPermissionFix
                )
                2 -> StudyAndWebTab(
                    data = data,
                    spec = spec,
                    onUpdatePrefs = onUpdatePrefs,
                    onAddChannel = onAddChannel,
                    onRemoveChannel = onRemoveChannel,
                    onAddWebsiteRule = onAddWebsiteRule,
                    onRemoveWebsiteRule = onRemoveWebsiteRule,
                    onOpenPermissionFix = onOpenPermissionFix
                )
            }
        }
    }

    editingApp?.let { targetApp ->
        AppRuleBottomSheet(
            app = targetApp,
            onDismiss = { editingApp = null },
            onSave = { ruleType, limitMinutes ->
                onSetAppRule(targetApp, ruleType, limitMinutes)
                editingApp = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppsTabContent(
    data: BlockerUiData,
    spec: ResponsiveSpec,
    onSetFilter: (BlockerAppFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectApp: (InstalledAppInfo) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = data.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search installed apps...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (data.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spec.horizontalPadding, vertical = 10.dp)
        )

        FlowRow(
            modifier = Modifier.padding(horizontal = spec.horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BlockerAppFilter.entries.forEach { filter ->
                FilterChip(
                    selected = data.filter == filter,
                    onClick = { onSetFilter(filter) },
                    label = {
                        val suffix = if (filter == BlockerAppFilter.BLOCKED) " (${data.blockedAppsCount})" else ""
                        Text("${filter.label}$suffix")
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FocusMint.copy(alpha = 0.18f),
                        selectedLabelColor = FocusMint
                    )
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = spec.horizontalPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (data.filter == BlockerAppFilter.BLOCKED && data.blockedAppsCount == 0) {
                item {
                    EmptyStateCard(
                        type = EmptyStateType.NO_BLOCKED_APPS,
                        onPrimaryAction = { onSetFilter(BlockerAppFilter.ALL) }
                    )
                }
            } else {
                item {
                    Text(
                        text = "Phone Dialer, Clock/Alarms, and System UI are always protected and cannot be blocked.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                if (spec.useTwoColumn) {
                    val rows = data.filteredApps.chunked(2)
                    items(rows, key = { pair -> pair.first().packageName }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { app ->
                                Box(modifier = Modifier.weight(1f)) {
                                    AppRuleRow(
                                        app = app,
                                        lockedByStrict = data.isStrictModeLocked,
                                        onClick = { onSelectApp(app) }
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(data.filteredApps, key = { it.packageName }) { app ->
                        AppRuleRow(app = app, lockedByStrict = data.isStrictModeLocked, onClick = { onSelectApp(app) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRuleRow(
    app: InstalledAppInfo,
    lockedByStrict: Boolean,
    onClick: () -> Unit
) {
    val ruleType = app.rule?.ruleType ?: AppRuleType.NONE
    val badgeColor = when {
        app.isSystemProtected -> FocusIndigo
        ruleType == AppRuleType.HARD_BLOCK -> FocusCrimson
        ruleType == AppRuleType.DAILY_LIMIT -> FocusAmber
        ruleType == AppRuleType.MINDFUL_PAUSE -> FocusMint
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconImage(packageName = app.packageName, contentDescription = app.appName)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (app.isSystemProtected) {
                        "Essential system app • Always allowed"
                    } else {
                        "${app.todayUsageMinutes}m used today"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            if (lockedByStrict && !app.isSystemProtected) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Locked by Strict Mode",
                    tint = FocusAmber,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeColor.copy(alpha = 0.14f)
            ) {
                val label = when {
                    app.isSystemProtected -> "Protected"
                    ruleType == AppRuleType.DAILY_LIMIT -> "Limit ${app.rule?.dailyLimitMinutes ?: 30}m"
                    else -> ruleType.label
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

private val blockerAppIconCache = LruCache<String, ImageBitmap>(80)

@Composable
private fun AppIconImage(packageName: String, contentDescription: String) {
    val context = LocalContext.current
    val cached = blockerAppIconCache.get(packageName)
    val bitmap by produceState<ImageBitmap?>(initialValue = cached, packageName) {
        if (cached != null) {
            value = cached
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                drawableToBitmap(drawable).asImageBitmap().also { img ->
                    blockerAppIconCache.put(packageName, img)
                }
            }.getOrNull()
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = contentDescription,
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianSurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap
    }
    val w = drawable.intrinsicWidth.coerceAtLeast(1)
    val h = drawable.intrinsicHeight.coerceAtLeast(1)
    val bmp = createBitmap(w, h)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AppRuleBottomSheet(
    app: InstalledAppInfo,
    onDismiss: () -> Unit,
    onSave: (AppRuleType, Int) -> Unit
) {
    var selectedType by remember { mutableStateOf(app.rule?.ruleType ?: AppRuleType.NONE) }
    var limitMinutes by remember { mutableIntStateOf(app.rule?.dailyLimitMinutes ?: 30) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ObsidianSurface) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text("Rule for ${app.appName}", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Choose how Exam Focusser handles ${app.appName} when opened.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(AppRuleType.entries) { type ->
                val isSelected = selectedType == type
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) FocusMint.copy(alpha = 0.16f) else ObsidianSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (isSelected) FocusMint else ObsidianBorder, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { selectedType = type }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(type.label, style = MaterialTheme.typography.titleMedium, color = if (isSelected) FocusMint else MaterialTheme.colorScheme.onSurface)
                        val desc = when (type) {
                            AppRuleType.NONE -> "No restriction — app opens normally."
                            AppRuleType.HARD_BLOCK -> "Immediately closes app and shows Focus Shield."
                            AppRuleType.DAILY_LIMIT -> "Blocks once today's UsageStats budget is exhausted."
                            AppRuleType.MINDFUL_PAUSE -> "Adaptive breathing prompt before allowing a 5-min open."
                        }
                        Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (selectedType == AppRuleType.DAILY_LIMIT) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 30, 60).forEach { preset ->
                                FilterChip(
                                    selected = limitMinutes == preset,
                                    onClick = { limitMinutes = preset },
                                    label = { Text("${preset}m") }
                                )
                            }
                        }
                        Text("Custom Daily Budget: ${limitMinutes} minutes", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = limitMinutes.toFloat(),
                            onValueChange = { limitMinutes = it.toInt() },
                            valueRange = 5f..180f
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = { onSave(selectedType, limitMinutes) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FocusMint, contentColor = Color(0xFF042419))
                ) {
                    Text("Save Rule", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ShortsAndReelsTab(
    data: BlockerUiData,
    spec: ResponsiveSpec,
    onUpdatePrefs: ((FocusPreferences) -> FocusPreferences) -> Unit,
    onPreviewMindfulPause: () -> Unit,
    onOpenPermissionFix: (PermissionIssueType) -> Unit
) {
    val prefs = data.preferences
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(spec.horizontalPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!data.isAccessibilityHealthy) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = FocusCrimson.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, FocusCrimson.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable { onOpenPermissionFix(PermissionIssueType.ACCESSIBILITY) }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = FocusCrimson)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Accessibility Shield Required", style = MaterialTheme.typography.labelLarge, color = FocusCrimson)
                                Text("Tap to enable on-device Shorts & Reels detection.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            item {
                ToggleFeatureCard(
                    title = "YouTube Shorts",
                    subtitle = "Blocks Shorts player & Shorts tab in com.google.android.youtube while keeping regular videos usable.",
                    checked = prefs.blockYoutubeShorts,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(blockYoutubeShorts = checked) } }
                )
            }
            item {
                ToggleFeatureCard(
                    title = "Instagram Reels",
                    subtitle = "Blocks Reels feed in com.instagram.android while keeping DMs and regular posts usable.",
                    checked = prefs.blockInstagramReels,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(blockInstagramReels = checked) } }
                )
            }
            item {
                ToggleFeatureCard(
                    title = "Snapchat Spotlight",
                    subtitle = "Exits Spotlight feed in com.snapchat.android while keeping Chats intact.",
                    checked = prefs.blockSnapchatSpotlight,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(blockSnapchatSpotlight = checked) } }
                )
            }
            item {
                ToggleFeatureCard(
                    title = "Facebook Reels",
                    subtitle = "Deflects full-screen Facebook Reels in com.facebook.katana.",
                    checked = prefs.blockFacebookReels,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(blockFacebookReels = checked) } }
                )
            }

            item {
                OutlinedButton(
                    onClick = onPreviewMindfulPause,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        if (data.isOverlayHealthy) "Preview Adaptive Mindful Pause Overlay" else "Enable Overlay to Preview Mindful Pause"
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyAndWebTab(
    data: BlockerUiData,
    spec: ResponsiveSpec,
    onUpdatePrefs: ((FocusPreferences) -> FocusPreferences) -> Unit,
    onAddChannel: (String) -> Unit,
    onRemoveChannel: (String) -> Unit,
    onAddWebsiteRule: (String, Boolean) -> Unit,
    onRemoveWebsiteRule: (String) -> Unit,
    onOpenPermissionFix: (PermissionIssueType) -> Unit
) {
    val prefs = data.preferences
    var channelInput by remember { mutableStateOf("") }
    var domainInput by remember { mutableStateOf("") }
    var domainIsWhitelist by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(spec.horizontalPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("YouTube Study Mode", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Allow only whitelisted study channels and block Shorts.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = prefs.youtubeStudyModeEnabled,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(youtubeStudyModeEnabled = c) } }
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = channelInput,
                                onValueChange = { channelInput = it },
                                placeholder = { Text("Add channel (e.g., 3Blue1Brown)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                if (channelInput.isNotBlank()) {
                                    onAddChannel(channelInput)
                                    channelInput = ""
                                }
                            }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add channel", tint = FocusMint)
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        data.whitelistedChannels.forEach { channel ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(channel.channelName, style = MaterialTheme.typography.bodyLarge)
                                IconButton(onClick = { onRemoveChannel(channel.channelName) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = FocusCrimson)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Website Blocker & Browser Study Mode", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Monitors URL bars in Chrome, Brave, Edge & Firefox via Aho-Corasick & Reversed Domain Trie.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Built-in Adult-Site Keyword Filter", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Switch(checked = prefs.adultFilterEnabled, onCheckedChange = { c -> onUpdatePrefs { it.copy(adultFilterEnabled = c) } })
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Browser Study Mode", style = MaterialTheme.typography.bodyLarge)
                                Text("Allow only whitelisted study domains", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = prefs.browserStudyModeEnabled, onCheckedChange = { c -> onUpdatePrefs { it.copy(browserStudyModeEnabled = c) } })
                        }

                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !domainIsWhitelist,
                                onClick = { domainIsWhitelist = false },
                                label = { Text("Block Domain") }
                            )
                            FilterChip(
                                selected = domainIsWhitelist,
                                onClick = { domainIsWhitelist = true },
                                label = { Text("Study Whitelist") }
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = domainInput,
                                onValueChange = { domainInput = it },
                                placeholder = { Text(if (domainIsWhitelist) "e.g., khanacademy.org" else "e.g., reddit.com") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                if (domainInput.isNotBlank()) {
                                    onAddWebsiteRule(domainInput, domainIsWhitelist)
                                    domainInput = ""
                                }
                            }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add domain", tint = FocusMint)
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        data.websiteRules.forEach { rule ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rule.pattern, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        if (rule.isStudyWhitelist) "Study Whitelist" else "Blocked Domain",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (rule.isStudyWhitelist) FocusMint else FocusCrimson
                                    )
                                }
                                IconButton(onClick = { onRemoveWebsiteRule(rule.pattern) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = FocusCrimson)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Anti-Bypass Shield", style = MaterialTheme.typography.titleMedium)

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Block Split-Screen & Floating Windows", style = MaterialTheme.typography.bodyLarge)
                                Text("Enforced during Strict Mode sessions", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = prefs.preventSplitScreen, onCheckedChange = { c -> onUpdatePrefs { it.copy(preventSplitScreen = c) } })
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Settings Tamper Guard", style = MaterialTheme.typography.bodyLarge)
                                Text("Intercepts Accessibility/App Info disable pages during focus", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = prefs.antiTamperEnabled, onCheckedChange = { c -> onUpdatePrefs { it.copy(antiTamperEnabled = c) } })
                        }

                        OutlinedButton(
                            onClick = { onOpenPermissionFix(PermissionIssueType.DEVICE_ADMIN) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Configure Device Admin Uninstall Lock")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleFeatureCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
