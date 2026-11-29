package com.regainclone.focus.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.regainclone.focus.domain.model.AmbientSound
import com.regainclone.focus.domain.model.FocusPreferences
import com.regainclone.focus.domain.model.FocusTheme
import com.regainclone.focus.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.focusDataStore: DataStore<Preferences> by preferencesDataStore(name = "regain_focus_prefs")

class FocusPreferencesDataStore(
    private val context: Context
) : PreferencesRepository {

    private object Keys {
        val POMODORO_FOCUS_MIN = intPreferencesKey("pomodoro_focus_min")
        val POMODORO_SHORT_MIN = intPreferencesKey("pomodoro_short_min")
        val POMODORO_LONG_MIN = intPreferencesKey("pomodoro_long_min")
        val POMODORO_CYCLES = intPreferencesKey("pomodoro_cycles")
        val COUNTDOWN_MIN = intPreferencesKey("countdown_min")
        val THEME = stringPreferencesKey("theme")
        val AMBIENT_SOUND = stringPreferencesKey("ambient_sound")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
        val SELECTED_TAG = stringPreferencesKey("selected_tag")
        val STRICT_DEFAULT = booleanPreferencesKey("strict_default")
        val SILENT_FOCUS = booleanPreferencesKey("silent_focus")
        val PROTECTION_MASTER = booleanPreferencesKey("protection_master")
        val BLOCK_YT_SHORTS = booleanPreferencesKey("block_yt_shorts")
        val BLOCK_IG_REELS = booleanPreferencesKey("block_ig_reels")
        val BLOCK_SNAP_SPOTLIGHT = booleanPreferencesKey("block_snap_spotlight")
        val BLOCK_FB_REELS = booleanPreferencesKey("block_fb_reels")
        val YT_STUDY_MODE = booleanPreferencesKey("yt_study_mode")
        val BROWSER_STUDY_MODE = booleanPreferencesKey("browser_study_mode")
        val ADULT_FILTER = booleanPreferencesKey("adult_filter")
        val ANTI_TAMPER = booleanPreferencesKey("anti_tamper")
        val PREVENT_SPLIT_SCREEN = booleanPreferencesKey("prevent_split_screen")
        val DAILY_SCREEN_GOAL = intPreferencesKey("daily_screen_goal")
        val DAILY_FOCUS_GOAL = intPreferencesKey("daily_focus_goal")
        val PERSONAL_STUDY_GOAL = stringPreferencesKey("personal_study_goal")
        val HAS_COMPLETED_ASSISTANT = booleanPreferencesKey("has_completed_assistant")
        val HAS_COMPLETED_AI_VOICE_COACH = booleanPreferencesKey("has_completed_ai_voice_coach")
        val LIMITED_MODE_ACCEPTED = booleanPreferencesKey("limited_mode_accepted")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val ROOM_ENDPOINT = stringPreferencesKey("room_endpoint")
        val CUSTOM_TAGS = stringPreferencesKey("custom_tags_json")
        val LAST_DIAGNOSTIC_LOG = stringPreferencesKey("last_diagnostic_log")
    }

    override val preferences: Flow<FocusPreferences> = context.focusDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val customTags = prefs[Keys.CUSTOM_TAGS]?.let {
                runCatching { Json.decodeFromString<List<String>>(it) }.getOrDefault(emptyList())
            } ?: emptyList()

            FocusPreferences(
                pomodoroFocusMinutes = prefs[Keys.POMODORO_FOCUS_MIN] ?: 25,
                pomodoroShortBreakMinutes = prefs[Keys.POMODORO_SHORT_MIN] ?: 5,
                pomodoroLongBreakMinutes = prefs[Keys.POMODORO_LONG_MIN] ?: 15,
                pomodoroCyclesBeforeLongBreak = prefs[Keys.POMODORO_CYCLES] ?: 4,
                defaultCountdownMinutes = prefs[Keys.COUNTDOWN_MIN] ?: 45,
                selectedTheme = prefs[Keys.THEME]?.let {
                    runCatching { FocusTheme.valueOf(it) }.getOrNull()
                } ?: FocusTheme.OBSIDIAN_MINT,
                selectedAmbientSound = prefs[Keys.AMBIENT_SOUND]?.let {
                    runCatching { AmbientSound.valueOf(it) }.getOrNull()
                } ?: AmbientSound.NONE,
                ambientVolume = prefs[Keys.AMBIENT_VOLUME] ?: 0.55f,
                selectedTag = prefs[Keys.SELECTED_TAG] ?: "Deep Work",
                strictModeDefault = prefs[Keys.STRICT_DEFAULT] ?: false,
                silentFocusEnabled = prefs[Keys.SILENT_FOCUS] ?: true,
                protectionMasterEnabled = prefs[Keys.PROTECTION_MASTER] ?: false,
                blockYoutubeShorts = prefs[Keys.BLOCK_YT_SHORTS] ?: true,
                blockInstagramReels = prefs[Keys.BLOCK_IG_REELS] ?: true,
                blockSnapchatSpotlight = prefs[Keys.BLOCK_SNAP_SPOTLIGHT] ?: true,
                blockFacebookReels = prefs[Keys.BLOCK_FB_REELS] ?: true,
                youtubeStudyModeEnabled = prefs[Keys.YT_STUDY_MODE] ?: false,
                browserStudyModeEnabled = prefs[Keys.BROWSER_STUDY_MODE] ?: false,
                adultFilterEnabled = prefs[Keys.ADULT_FILTER] ?: true,
                antiTamperEnabled = prefs[Keys.ANTI_TAMPER] ?: true,
                preventSplitScreen = prefs[Keys.PREVENT_SPLIT_SCREEN] ?: true,
                dailyScreenTimeGoalMinutes = prefs[Keys.DAILY_SCREEN_GOAL] ?: 180,
                dailyFocusGoalMinutes = prefs[Keys.DAILY_FOCUS_GOAL] ?: 120,
                personalStudyGoal = prefs[Keys.PERSONAL_STUDY_GOAL] ?: "",
                hasCompletedStudyAssistant = prefs[Keys.HAS_COMPLETED_ASSISTANT] ?: false,
                hasCompletedAiVoiceCoach = prefs[Keys.HAS_COMPLETED_AI_VOICE_COACH] ?: false,
                limitedModeAccepted = prefs[Keys.LIMITED_MODE_ACCEPTED] ?: false,
                userDisplayName = prefs[Keys.DISPLAY_NAME] ?: "Focus Learner",
                roomBackendEndpoint = prefs[Keys.ROOM_ENDPOINT] ?: "local://demo-sync",
                customTags = customTags
            )
        }

    override suspend fun updatePreferences(transform: (FocusPreferences) -> FocusPreferences) {
        context.focusDataStore.edit { prefs ->
            val current = FocusPreferences(
                pomodoroFocusMinutes = prefs[Keys.POMODORO_FOCUS_MIN] ?: 25,
                pomodoroShortBreakMinutes = prefs[Keys.POMODORO_SHORT_MIN] ?: 5,
                pomodoroLongBreakMinutes = prefs[Keys.POMODORO_LONG_MIN] ?: 15,
                pomodoroCyclesBeforeLongBreak = prefs[Keys.POMODORO_CYCLES] ?: 4,
                defaultCountdownMinutes = prefs[Keys.COUNTDOWN_MIN] ?: 45,
                selectedTheme = prefs[Keys.THEME]?.let { runCatching { FocusTheme.valueOf(it) }.getOrNull() } ?: FocusTheme.OBSIDIAN_MINT,
                selectedAmbientSound = prefs[Keys.AMBIENT_SOUND]?.let { runCatching { AmbientSound.valueOf(it) }.getOrNull() } ?: AmbientSound.NONE,
                ambientVolume = prefs[Keys.AMBIENT_VOLUME] ?: 0.55f,
                selectedTag = prefs[Keys.SELECTED_TAG] ?: "Deep Work",
                strictModeDefault = prefs[Keys.STRICT_DEFAULT] ?: false,
                silentFocusEnabled = prefs[Keys.SILENT_FOCUS] ?: true,
                protectionMasterEnabled = prefs[Keys.PROTECTION_MASTER] ?: false,
                blockYoutubeShorts = prefs[Keys.BLOCK_YT_SHORTS] ?: true,
                blockInstagramReels = prefs[Keys.BLOCK_IG_REELS] ?: true,
                blockSnapchatSpotlight = prefs[Keys.BLOCK_SNAP_SPOTLIGHT] ?: true,
                blockFacebookReels = prefs[Keys.BLOCK_FB_REELS] ?: true,
                youtubeStudyModeEnabled = prefs[Keys.YT_STUDY_MODE] ?: false,
                browserStudyModeEnabled = prefs[Keys.BROWSER_STUDY_MODE] ?: false,
                adultFilterEnabled = prefs[Keys.ADULT_FILTER] ?: true,
                antiTamperEnabled = prefs[Keys.ANTI_TAMPER] ?: true,
                preventSplitScreen = prefs[Keys.PREVENT_SPLIT_SCREEN] ?: true,
                dailyScreenTimeGoalMinutes = prefs[Keys.DAILY_SCREEN_GOAL] ?: 180,
                dailyFocusGoalMinutes = prefs[Keys.DAILY_FOCUS_GOAL] ?: 120,
                personalStudyGoal = prefs[Keys.PERSONAL_STUDY_GOAL] ?: "",
                hasCompletedStudyAssistant = prefs[Keys.HAS_COMPLETED_ASSISTANT] ?: false,
                hasCompletedAiVoiceCoach = prefs[Keys.HAS_COMPLETED_AI_VOICE_COACH] ?: false,
                limitedModeAccepted = prefs[Keys.LIMITED_MODE_ACCEPTED] ?: false,
                userDisplayName = prefs[Keys.DISPLAY_NAME] ?: "Focus Learner",
                roomBackendEndpoint = prefs[Keys.ROOM_ENDPOINT] ?: "local://demo-sync",
                customTags = prefs[Keys.CUSTOM_TAGS]?.let { runCatching { Json.decodeFromString<List<String>>(it) }.getOrDefault(emptyList()) } ?: emptyList()
            )
            val updated = transform(current)
            prefs[Keys.POMODORO_FOCUS_MIN] = updated.pomodoroFocusMinutes
            prefs[Keys.POMODORO_SHORT_MIN] = updated.pomodoroShortBreakMinutes
            prefs[Keys.POMODORO_LONG_MIN] = updated.pomodoroLongBreakMinutes
            prefs[Keys.POMODORO_CYCLES] = updated.pomodoroCyclesBeforeLongBreak
            prefs[Keys.COUNTDOWN_MIN] = updated.defaultCountdownMinutes
            prefs[Keys.THEME] = updated.selectedTheme.name
            prefs[Keys.AMBIENT_SOUND] = updated.selectedAmbientSound.name
            prefs[Keys.AMBIENT_VOLUME] = updated.ambientVolume
            prefs[Keys.SELECTED_TAG] = updated.selectedTag
            prefs[Keys.STRICT_DEFAULT] = updated.strictModeDefault
            prefs[Keys.SILENT_FOCUS] = updated.silentFocusEnabled
            prefs[Keys.PROTECTION_MASTER] = updated.protectionMasterEnabled
            prefs[Keys.BLOCK_YT_SHORTS] = updated.blockYoutubeShorts
            prefs[Keys.BLOCK_IG_REELS] = updated.blockInstagramReels
            prefs[Keys.BLOCK_SNAP_SPOTLIGHT] = updated.blockSnapchatSpotlight
            prefs[Keys.BLOCK_FB_REELS] = updated.blockFacebookReels
            prefs[Keys.YT_STUDY_MODE] = updated.youtubeStudyModeEnabled
            prefs[Keys.BROWSER_STUDY_MODE] = updated.browserStudyModeEnabled
            prefs[Keys.ADULT_FILTER] = updated.adultFilterEnabled
            prefs[Keys.ANTI_TAMPER] = updated.antiTamperEnabled
            prefs[Keys.PREVENT_SPLIT_SCREEN] = updated.preventSplitScreen
            prefs[Keys.DAILY_SCREEN_GOAL] = updated.dailyScreenTimeGoalMinutes
            prefs[Keys.DAILY_FOCUS_GOAL] = updated.dailyFocusGoalMinutes
            prefs[Keys.PERSONAL_STUDY_GOAL] = updated.personalStudyGoal
            prefs[Keys.HAS_COMPLETED_ASSISTANT] = updated.hasCompletedStudyAssistant
            prefs[Keys.HAS_COMPLETED_AI_VOICE_COACH] = updated.hasCompletedAiVoiceCoach
            prefs[Keys.LIMITED_MODE_ACCEPTED] = updated.limitedModeAccepted
            prefs[Keys.DISPLAY_NAME] = updated.userDisplayName
            prefs[Keys.ROOM_ENDPOINT] = updated.roomBackendEndpoint
            prefs[Keys.CUSTOM_TAGS] = Json.encodeToString(updated.customTags)
        }
    }

    override suspend fun setProtectionMasterEnabled(enabled: Boolean) {
        context.focusDataStore.edit { it[Keys.PROTECTION_MASTER] = enabled }
    }

    val lastDiagnosticLog: Flow<String?> = context.focusDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { it[Keys.LAST_DIAGNOSTIC_LOG] }

    suspend fun saveLastDiagnosticLog(log: String?) {
        context.focusDataStore.edit {
            if (log == null) it.remove(Keys.LAST_DIAGNOSTIC_LOG) else it[Keys.LAST_DIAGNOSTIC_LOG] = log
        }
    }
}

