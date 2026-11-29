package com.regainclone.focus.engine.algorithms

import com.regainclone.focus.domain.model.AppRuleType
import com.regainclone.focus.domain.model.SelectedDistractionRule
import com.regainclone.focus.domain.model.StudyBlockStyle

enum class CoachStage {
    ASK_EXAM,
    ASK_FOCUS_TIME,
    ASK_DISTRACTING_APPS,
    REVIEW_AND_CHAT
}

enum class ChatRole {
    ASSISTANT,
    USER
}

data class CoachChatMessage(
    val id: String,
    val role: ChatRole,
    val text: String,
    val isVoiceInput: Boolean = false
)

data class KnownAppOption(
    val packageName: String,
    val appName: String,
    val isProductiveCategory: Boolean = false,
    val isSystemProtected: Boolean = false
)

data class StudyCoachDraft(
    val examGoal: String = "",
    val focusTag: String = "Exam Prep",
    val dailyFocusMinutes: Int = 120,
    val pacingStyle: StudyBlockStyle = StudyBlockStyle.POMODORO_25,
    val distractingApps: List<SelectedDistractionRule> = emptyList(),
    val blockShortFormFeeds: Boolean = true,
    val enableStrictMode: Boolean = false,
    val enableSilentFocus: Boolean = true
)

data class StudyCoachState(
    val stage: CoachStage = CoachStage.ASK_EXAM,
    val draft: StudyCoachDraft = StudyCoachDraft(),
    val messages: List<CoachChatMessage> = emptyList(),
    val readyToApply: Boolean = false,
    val startImmediatelyRequested: Boolean = false,
    val appsCapturedInChat: Boolean = false
)

class StudyCoachAgentEngine {

    private var seqCounter = 0

    fun createInitialState(
        initialGoal: String,
        initialMinutes: Int,
        existingRules: List<SelectedDistractionRule> = emptyList()
    ): StudyCoachState {
        val cleanGoal = initialGoal.trim()
        val safeMinutes = initialMinutes.coerceIn(15, 600)
        val greeting = buildString {
            append("Hi! I'm your Exam Focusser AI Coach. You can speak using the mic or type below. ")
            if (cleanGoal.isNotBlank()) {
                append("Right now your goal is set to $cleanGoal (${formatMinutes(safeMinutes)}/day). ")
            }
            append("Which exam or study goal are you preparing for?")
        }
        return StudyCoachState(
            stage = CoachStage.ASK_EXAM,
            draft = StudyCoachDraft(
                examGoal = cleanGoal,
                focusTag = inferTag(cleanGoal.ifBlank { "Exam Prep" }),
                dailyFocusMinutes = safeMinutes,
                pacingStyle = recommendPacing(safeMinutes),
                distractingApps = existingRules
            ),
            messages = listOf(nextAssistantMessage(greeting))
        )
    }

    fun jumpToStage(state: StudyCoachState, targetStage: CoachStage): StudyCoachState {
        val prompt = when (targetStage) {
            CoachStage.ASK_EXAM -> "Sure — which exam or subject are you preparing for?"
            CoachStage.ASK_FOCUS_TIME -> "How many hours or minutes are you trying to focus each day?"
            CoachStage.ASK_DISTRACTING_APPS -> "Which apps distract you the most while studying? Tell me, tap them below, or say none."
            CoachStage.REVIEW_AND_CHAT -> buildPlanSummary(state.draft)
        }
        return state.copy(
            stage = targetStage,
            messages = state.messages + nextAssistantMessage(prompt)
        )
    }

    fun toggleAppSelection(state: StudyCoachState, option: KnownAppOption): StudyCoachState {
        val exists = state.draft.distractingApps.any { it.packageName == option.packageName }
        val updatedApps = if (exists) {
            state.draft.distractingApps.filterNot { it.packageName == option.packageName }
        } else {
            state.draft.distractingApps + SelectedDistractionRule(
                packageName = option.packageName,
                appName = option.appName,
                ruleType = AppRuleType.MINDFUL_PAUSE,
                dailyLimitMinutes = 25
            )
        }
        return state.copy(draft = state.draft.copy(distractingApps = updatedApps))
    }

    fun cycleAppRule(state: StudyCoachState, packageName: String): StudyCoachState {
        val updatedApps = state.draft.distractingApps.map { rule ->
            if (rule.packageName != packageName) {
                rule
            } else {
                when (rule.ruleType) {
                    AppRuleType.MINDFUL_PAUSE -> rule.copy(ruleType = AppRuleType.HARD_BLOCK)
                    AppRuleType.HARD_BLOCK -> rule.copy(ruleType = AppRuleType.DAILY_LIMIT, dailyLimitMinutes = 25)
                    AppRuleType.DAILY_LIMIT,
                    AppRuleType.NONE -> rule.copy(ruleType = AppRuleType.MINDFUL_PAUSE)
                }
            }
        }
        return state.copy(draft = state.draft.copy(distractingApps = updatedApps))
    }

    fun updateSettings(
        state: StudyCoachState,
        pacingStyle: StudyBlockStyle = state.draft.pacingStyle,
        blockShortFormFeeds: Boolean = state.draft.blockShortFormFeeds,
        enableStrictMode: Boolean = state.draft.enableStrictMode,
        enableSilentFocus: Boolean = state.draft.enableSilentFocus
    ): StudyCoachState {
        return state.copy(
            draft = state.draft.copy(
                pacingStyle = pacingStyle,
                blockShortFormFeeds = blockShortFormFeeds,
                enableStrictMode = enableStrictMode,
                enableSilentFocus = enableSilentFocus
            )
        )
    }

    fun advanceFromAppPicker(state: StudyCoachState): StudyCoachState {
        val userNote = if (state.draft.distractingApps.isEmpty()) {
            "No apps to block right now"
        } else {
            "Protect me from: ${state.draft.distractingApps.joinToString(", ") { it.appName }}"
        }
        val summary = buildPlanSummary(state.draft)
        return state.copy(
            stage = CoachStage.REVIEW_AND_CHAT,
            messages = state.messages + nextUserMessage(userNote, isVoice = false) + nextAssistantMessage(summary)
        )
    }

    fun processUserInput(
        state: StudyCoachState,
        rawInput: String,
        installedApps: List<KnownAppOption>,
        isVoiceInput: Boolean = false
    ): StudyCoachState {
        val clean = rawInput.trim()
        if (clean.isEmpty()) return state

        val withUserMsg = state.messages + nextUserMessage(clean, isVoiceInput)
        val lower = clean.lowercase()

        var updatedDraft = state.draft
        val mentionedTime = extractDailyMinutes(lower, allowBareSmallNumbers = state.stage == CoachStage.ASK_FOCUS_TIME)
        val mentionedStyle = extractPacingStyle(lower)
        val matchedApps = extractDistractingApps(lower, installedApps)
        val explicitRemoval = lower.contains("remove ") ||
            lower.contains("unblock ") ||
            lower.contains("don't block") ||
            lower.contains("dont block") ||
            lower.contains("clear all") ||
            lower.contains("stop blocking")

        var reply = ""
        var nextStage = state.stage
        var readyToApply = state.readyToApply
        var startNow = state.startImmediatelyRequested
        var appsCaptured = state.appsCapturedInChat
        val settingConfirmations = mutableListOf<String>()

        val disableSignal = Regex("""\b(?:off|disable|disabled|stop|no|false)\b""").containsMatchIn(lower)
        if ((lower.contains("strict") && !lower.contains("distract")) || lower.contains("lock settings")) {
            val enable = !disableSignal
            updatedDraft = updatedDraft.copy(enableStrictMode = enable)
            settingConfirmations += if (enable) "Strict Mode enabled" else "Strict Mode disabled"
        }
        if (lower.contains("silent") || lower.contains("dnd") || lower.contains("do not disturb")) {
            val enable = !disableSignal
            updatedDraft = updatedDraft.copy(enableSilentFocus = enable)
            settingConfirmations += if (enable) "Silent Focus enabled" else "Silent Focus disabled"
        }
        if (lower.contains("short") || lower.contains("reel") || lower.contains("spotlight")) {
            val enable = !disableSignal
            updatedDraft = updatedDraft.copy(blockShortFormFeeds = enable)
            settingConfirmations += if (enable) "Shorts & Reels blocker enabled" else "Shorts & Reels blocker disabled"
        }
        if (mentionedStyle != null) {
            updatedDraft = updatedDraft.copy(pacingStyle = mentionedStyle)
            settingConfirmations += "pacing set to ${mentionedStyle.title}"
        }

        val effectiveTime = mentionedTime?.takeUnless { isPacingOnlyDuration(lower, mentionedStyle, it) }

        when (state.stage) {
            CoachStage.ASK_EXAM -> {
                val extractedExam = extractExamGoal(clean, matchedApps)
                val finalExam = if (extractedExam.isBlank()) clean.take(48) else extractedExam
                updatedDraft = updatedDraft.copy(
                    examGoal = finalExam,
                    focusTag = inferTag(finalExam)
                )
                if (matchedApps.isNotEmpty() && !explicitRemoval) {
                    updatedDraft = mergeDistractingApps(updatedDraft, matchedApps, lower)
                    appsCaptured = true
                }
                if (effectiveTime != null) {
                    val safeMin = effectiveTime.coerceIn(15, 600)
                    val style = mentionedStyle ?: recommendPacing(safeMin)
                    updatedDraft = updatedDraft.copy(dailyFocusMinutes = safeMin, pacingStyle = style)
                    if ((matchedApps.isNotEmpty() && !explicitRemoval) || (appsCaptured && updatedDraft.distractingApps.isNotEmpty())) {
                        nextStage = CoachStage.REVIEW_AND_CHAT
                        reply = buildPlanSummary(updatedDraft)
                    } else {
                        nextStage = CoachStage.ASK_DISTRACTING_APPS
                        reply = "Locked in for $finalExam with ${formatMinutes(safeMin)}/day! Next, which apps distract you the most while studying?"
                    }
                } else {
                    nextStage = CoachStage.ASK_FOCUS_TIME
                    reply = if (matchedApps.isNotEmpty() && !explicitRemoval) {
                        val appNames = matchedApps.joinToString(", ") { it.appName }
                        "Got it — preparing for $finalExam, and I've added $appNames to your shield! How much time are you trying to focus each day? (For example: \"3 hours\" or \"90 minutes\")"
                    } else {
                        "Got it — preparing for $finalExam! How much time are you trying to focus each day? (For example: \"3 hours\" or \"90 minutes\")"
                    }
                }
            }

            CoachStage.ASK_FOCUS_TIME -> {
                if (effectiveTime != null) {
                    val safeMin = effectiveTime.coerceIn(15, 600)
                    val style = mentionedStyle ?: recommendPacing(safeMin)
                    updatedDraft = updatedDraft.copy(dailyFocusMinutes = safeMin, pacingStyle = style)
                    if (matchedApps.isNotEmpty() && !explicitRemoval) {
                        updatedDraft = mergeDistractingApps(updatedDraft, matchedApps, lower)
                        appsCaptured = true
                    }
                    if ((matchedApps.isNotEmpty() && !explicitRemoval) || (appsCaptured && updatedDraft.distractingApps.isNotEmpty())) {
                        nextStage = CoachStage.REVIEW_AND_CHAT
                        reply = buildPlanSummary(updatedDraft)
                    } else {
                        nextStage = CoachStage.ASK_DISTRACTING_APPS
                        reply = "Awesome — we'll target ${formatMinutes(updatedDraft.dailyFocusMinutes)} each day (${updatedDraft.pacingStyle.title}). Now tell me which apps distract you most (or tap them below, or say \"none\")."
                    }
                } else if (matchedApps.isNotEmpty() && !explicitRemoval) {
                    updatedDraft = mergeDistractingApps(updatedDraft, matchedApps, lower)
                    appsCaptured = true
                    val appNames = matchedApps.joinToString(", ") { it.appName }
                    reply = "Added $appNames to your shield! How much time are you trying to focus each day? (For example: \"2 hours\", \"4 hours\", or \"90 minutes\")"
                } else if (isTimeQuestion(lower)) {
                    reply = "Most exam learners aim for 2 to 4 hours daily in Pomodoro or 50m Deep Focus blocks. Tell me a target like \"3 hours\" or \"90 minutes\", or tap a preset below."
                } else {
                    reply = "I didn't catch a duration yet. Tell me how long you aim to study daily — like \"2 hours\", \"4 hours\", or \"90 minutes\" — or tap a preset below."
                }
            }

            CoachStage.ASK_DISTRACTING_APPS -> {
                if (isNoneOrSkip(lower)) {
                    nextStage = CoachStage.REVIEW_AND_CHAT
                    reply = buildPlanSummary(updatedDraft)
                } else if (explicitRemoval) {
                    if (matchedApps.isNotEmpty()) {
                        val removeIds = matchedApps.map { it.packageName }.toSet()
                        updatedDraft = updatedDraft.copy(
                            distractingApps = updatedDraft.distractingApps.filterNot { it.packageName in removeIds }
                        )
                        reply = "Got it — won't block ${matchedApps.joinToString(", ") { it.appName }}. Tell me any other distracting apps, or tap Continue below."
                    } else {
                        updatedDraft = updatedDraft.copy(distractingApps = emptyList())
                        nextStage = CoachStage.REVIEW_AND_CHAT
                        reply = buildPlanSummary(updatedDraft)
                    }
                } else if (matchedApps.isNotEmpty()) {
                    updatedDraft = mergeDistractingApps(updatedDraft, matchedApps, lower)
                    nextStage = CoachStage.REVIEW_AND_CHAT
                    val names = updatedDraft.distractingApps.joinToString(", ") { it.appName }
                    reply = "Added $names to your shield.\n\n${buildPlanSummary(updatedDraft)}"
                } else {
                    val requestedUnknown = extractPlainAppCandidate(clean)
                    nextStage = CoachStage.REVIEW_AND_CHAT
                    reply = if (requestedUnknown.isNotBlank()) {
                        "I couldn't find \"$requestedUnknown\" installed right now, but you can pick exact apps anytime on screen or in the Blocker tab.\n\n${buildPlanSummary(updatedDraft)}"
                    } else {
                        buildPlanSummary(updatedDraft)
                    }
                }
            }

            CoachStage.REVIEW_AND_CHAT -> {
                when {
                    isStartCommand(lower) -> {
                        readyToApply = true
                        startNow = true
                        reply = "Applying your ${updatedDraft.examGoal} plan and starting your first ${updatedDraft.pacingStyle.title} session now. Stay sharp!"
                    }
                    isSaveOnlyCommand(lower) -> {
                        readyToApply = true
                        startNow = false
                        reply = "Saved your ${updatedDraft.examGoal} goal, ${formatMinutes(updatedDraft.dailyFocusMinutes)} daily target, and distraction shield settings!"
                    }
                    explicitRemoval && matchedApps.isNotEmpty() -> {
                        val removeIds = matchedApps.map { it.packageName }.toSet()
                        updatedDraft = updatedDraft.copy(
                            distractingApps = updatedDraft.distractingApps.filterNot { it.packageName in removeIds }
                        )
                        reply = "Removed ${matchedApps.joinToString(", ") { it.appName }} from your shield. Current blocked count: ${updatedDraft.distractingApps.size}."
                    }
                    explicitRemoval && (lower.contains("all") || lower.contains("everything") || lower.contains("anything")) -> {
                        updatedDraft = updatedDraft.copy(distractingApps = emptyList())
                        reply = "Cleared all apps from your distraction shield."
                    }
                    matchedApps.isNotEmpty() -> {
                        updatedDraft = mergeDistractingApps(updatedDraft, matchedApps, lower)
                        val names = updatedDraft.distractingApps.joinToString(", ") { "${it.appName} (${it.ruleType.label})" }
                        reply = "Updated your distraction shield: $names."
                    }
                    effectiveTime != null -> {
                        val safeMin = adjustMinutes(updatedDraft.dailyFocusMinutes, effectiveTime, lower)
                        val style = mentionedStyle ?: updatedDraft.pacingStyle
                        updatedDraft = updatedDraft.copy(dailyFocusMinutes = safeMin, pacingStyle = style)
                        reply = "Updated your daily study target to ${formatMinutes(safeMin)} (${style.title}). Anything else to adjust?"
                    }
                    looksLikeExamUpdate(lower) -> {
                        val newExam = extractExamGoal(clean, matchedApps).ifBlank { updatedDraft.examGoal }
                        updatedDraft = updatedDraft.copy(examGoal = newExam, focusTag = inferTag(newExam))
                        reply = "Updated your exam goal to $newExam (Tag: ${updatedDraft.focusTag})."
                    }
                    settingConfirmations.isNotEmpty() -> {
                        reply = "Updated: ${settingConfirmations.joinToString(", ")}. Your ${updatedDraft.examGoal.ifBlank { "Study" }} plan is ready — tap Start Studying when you're set!"
                    }
                    else -> {
                        reply = buildCoachingReply(lower, updatedDraft)
                    }
                }
            }
        }

        return state.copy(
            stage = nextStage,
            draft = updatedDraft,
            messages = withUserMsg + nextAssistantMessage(reply),
            readyToApply = readyToApply,
            startImmediatelyRequested = startNow,
            appsCapturedInChat = appsCaptured
        )
    }

    private fun mergeDistractingApps(
        draft: StudyCoachDraft,
        matched: List<KnownAppOption>,
        lowerInput: String
    ): StudyCoachDraft {
        val requestedRule = when {
            lowerInput.contains("hard block") || lowerInput.contains("completely") || lowerInput.contains("always block") -> AppRuleType.HARD_BLOCK
            lowerInput.contains("limit") -> AppRuleType.DAILY_LIMIT
            else -> AppRuleType.MINDFUL_PAUSE
        }
        val limitMin = if (requestedRule == AppRuleType.DAILY_LIMIT) {
            extractDailyMinutes(lowerInput, allowBareSmallNumbers = false)?.coerceIn(5, 180) ?: 25
        } else {
            25
        }
        val existing = draft.distractingApps.associateBy { it.packageName }.toMutableMap()
        for (opt in matched) {
            existing[opt.packageName] = SelectedDistractionRule(
                packageName = opt.packageName,
                appName = opt.appName,
                ruleType = requestedRule,
                dailyLimitMinutes = limitMin
            )
        }
        return draft.copy(distractingApps = existing.values.toList())
    }

    private fun buildPlanSummary(draft: StudyCoachDraft): String {
        val goalLabel = draft.examGoal.ifBlank { "Exam Prep" }
        val durationLabel = formatMinutes(draft.dailyFocusMinutes)
        val blockLen = if (draft.pacingStyle == StudyBlockStyle.CUSTOM_COUNTDOWN) draft.dailyFocusMinutes else draft.pacingStyle.blockMinutes
        val blocks = (draft.dailyFocusMinutes / blockLen.coerceAtLeast(1)).coerceAtLeast(1)
        val shieldText = if (draft.distractingApps.isEmpty()) {
            if (draft.blockShortFormFeeds) "Short-form video blocker active" else "No apps locked yet"
        } else {
            "Shielding ${draft.distractingApps.joinToString(", ") { it.appName }}"
        }
        return "Your plan for $goalLabel is ready: $durationLabel/day (~$blocks x ${blockLen}m blocks). $shieldText. Ask me for study tips, say changes like \"add 1 hour\" or \"turn on strict mode\", or tap Start Studying below!"
    }

    private fun buildCoachingReply(lower: String, draft: StudyCoachDraft): String {
        val goal = draft.examGoal.ifBlank { "your exam" }
        val duration = formatMinutes(draft.dailyFocusMinutes)
        return when {
            lower.contains("schedule") || lower.contains("timetable") || lower.contains("split") || lower.contains("plan") -> {
                val third = (draft.dailyFocusMinutes / 3).coerceAtLeast(15)
                "For $duration toward $goal, try 3 focused waves: Morning (${formatMinutes(third)}) for hardest concepts, Afternoon (${formatMinutes(third)}) for practice questions, and Evening (${formatMinutes(draft.dailyFocusMinutes - third * 2)}) for active recall & revision."
            }
            lower.contains("break") || lower.contains("tired") || lower.contains("burnout") -> {
                "Avoid checking social apps during breaks! Stand up, drink water, and rest your eyes for 5–10 minutes so dopamine stays steady before your next ${draft.pacingStyle.blockMinutes}m block."
            }
            lower.contains("focus") || lower.contains("concentrat") || lower.contains("distract") || lower.contains("phone") || lower.contains("tip") -> {
                val extra = if (draft.distractingApps.isNotEmpty()) {
                    "Your Mindful Pause shield on ${draft.distractingApps.take(3).joinToString(", ") { it.appName }} will interrupt automatic scrolling."
                } else {
                    "Enable Mindful Pause or Hard Block on any tempting app and turn on Strict Mode when solving timed mock papers."
                }
                "Put your phone face-down in Silent Focus mode before hitting Start. $extra"
            }
            else -> {
                "Your setup for $goal ($duration/day, ${draft.pacingStyle.title}) is locked and loaded. You can tell me to adjust hours, add/remove distracting apps, toggle Strict Mode, or ask for a study timetable!"
            }
        }
    }

    fun extractExamGoal(raw: String, matchedApps: List<KnownAppOption> = emptyList()): String {
        var text = raw.trim()
        val prefixes = listOf(
            "i am preparing for", "i'm preparing for", "im preparing for",
            "preparing for", "studying for", "i am studying for", "i'm studying for",
            "i am focusing on", "i'm focusing on", "focusing on",
            "change exam to", "change goal to", "my exam is", "my goal is",
            "exam is", "goal is", "preparing", "for"
        )
        var changed = true
        while (changed) {
            changed = false
            val low = text.lowercase()
            for (p in prefixes) {
                if (low.startsWith("$p ")) {
                    text = text.substring(p.length).trim()
                    changed = true
                    break
                }
            }
        }
        val splitCandidates = listOf(" and i", ", i", " for about", " trying to", " daily", " every day")
            .map { text.lowercase().indexOf(it) }
            .filter { it > 0 }
        val durationTrailMatch = Regex(
            """\s+(?:(?:and|for)\s+)?(?:\d+\s*(?:h|hr|hrs|hour|hours)?\s+and\s+a\s+half|half\s+(?:an?\s+)?hour|\d+(?:\.\d+)?\s*(?:h|hr|hrs|hour|hours|m|min|mins|minute|minutes))\b""",
            RegexOption.IGNORE_CASE
        )
            .find(text)
            ?.range?.first
            ?.takeIf { it > 0 }
        val appTrailMatch = if (matchedApps.isNotEmpty()) {
            val appTerms = matchedApps.map { Regex.escape(it.appName) } +
                listOf("insta", "ig", "yt", "snap", "fb", "wa", "tg", "social media", "all social")
            Regex(
                """\s+(?:(?:and|with|plus|,)\s+)+(?:${appTerms.joinToString("|")})\b""",
                RegexOption.IGNORE_CASE
            ).find(text)?.range?.first?.takeIf { it > 0 }
        } else null

        val splitIndex = (splitCandidates + listOfNotNull(durationTrailMatch, appTrailMatch)).minOrNull()
        if (splitIndex != null) {
            text = text.substring(0, splitIndex).trim()
        }
        text = text.replace(Regex("""\s+(?:and|for|with)$""", RegexOption.IGNORE_CASE), "")
        return text.trim('.', ',', '!', '?').take(48).replaceFirstChar { it.uppercase() }
    }

    fun extractDailyMinutes(lowerInput: String, allowBareSmallNumbers: Boolean): Int? {
        val normalized = normalizeNumberWords(lowerInput)
        if (normalized.contains("and a half")) {
            val num = Regex("""(\d+)\s*(?:h|hr|hrs|hour|hours)?\s+and\s+a\s+half\b""").find(normalized)
                ?.groupValues?.get(1)?.toIntOrNull()
            if (num != null && num > 0) return num * 60 + 30
        }
        if (Regex("""\bhalf\s+(?:an?\s+)?hour\b""").containsMatchIn(normalized)) {
            return 30
        }
        val compoundRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:h|hr|hrs|hour|hours)\s*(?:and\s*)?(?:(\d+)\s*(?:m|min|mins|minute|minutes))?""")
        val compound = compoundRegex.find(normalized)
        if (compound != null) {
            val hours = compound.groupValues[1].toDoubleOrNull() ?: 0.0
            val mins = compound.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
            val total = (hours * 60).toInt() + mins
            if (total > 0) return total
        }
        val minRegex = Regex("""(\d+)\s*(?:m|min|mins|minute|minutes)\b""")
        val minMatch = minRegex.find(normalized)
        if (minMatch != null) {
            val mins = minMatch.groupValues[1].toIntOrNull()
            if (mins != null && mins > 0) return mins
        }
        if (allowBareSmallNumbers) {
            val bare = Regex("""\b(\d+(?:\.\d+)?)\b""").find(normalized)?.groupValues?.get(1)?.toDoubleOrNull()
            if (bare != null && bare > 0) {
                return if (bare <= 12.0) (bare * 60).toInt() else bare.toInt()
            }
        }
        return null
    }

    private fun isPacingOnlyDuration(lower: String, mentionedStyle: StudyBlockStyle?, minutes: Int): Boolean {
        if (mentionedStyle == null) return false
        val hasDailySignal = lower.contains("daily") || lower.contains("per day") || lower.contains("a day") ||
            lower.contains("hour") || lower.contains("hr") ||
            Regex("""\b(?:add|plus|increase|reduce|subtract|minus)\b""").containsMatchIn(lower)
        if (hasDailySignal) return false
        return minutes == 25 || minutes == 50
    }

    private fun adjustMinutes(currentMinutes: Int, deltaOrTargetMinutes: Int, lower: String): Int {
        val isAdd = Regex("""\b(?:add|plus|increase|extra|more)\b""").containsMatchIn(lower)
        val isSubtract = Regex("""\b(?:reduce|subtract|minus|less|decrease)\b""").containsMatchIn(lower)
        val updated = when {
            isAdd -> currentMinutes + deltaOrTargetMinutes
            isSubtract -> currentMinutes - deltaOrTargetMinutes
            else -> deltaOrTargetMinutes
        }
        return updated.coerceIn(15, 600)
    }

    fun extractDistractingApps(lowerInput: String, installedApps: List<KnownAppOption>): List<KnownAppOption> {
        val selectable = installedApps.filter { !it.isSystemProtected }
        if (selectable.isEmpty()) return emptyList()

        val found = LinkedHashMap<String, KnownAppOption>()
        if (lowerInput.contains("all social") || lowerInput.contains("social media")) {
            val socialHints = listOf("instagram", "youtube", "snapchat", "facebook", "reddit", "twitter", "threads", "tiktok")
            selectable.filter { app ->
                val n = app.appName.lowercase()
                val p = app.packageName.lowercase()
                socialHints.any { n.contains(it) || p.contains(it) } || n == "x" || p.contains("twitter")
            }.take(6).forEach { found[it.packageName] = it }
        }

        val cleanedInput = lowerInput.replace(Regex("[^a-z0-9 ]"), " ")
        val words = cleanedInput.split(Regex("\\s+")).filter { it.isNotEmpty() }

        for (app in selectable) {
            val appLower = app.appName.lowercase().trim()
            val pkgLower = app.packageName.lowercase()
            val appWords = appLower.replace(Regex("[^a-z0-9 ]"), " ").trim()
            val directHit = if (appLower.length <= 3) {
                appWords.isNotEmpty() && Regex("""\b${Regex.escape(appWords)}\b""").containsMatchIn(cleanedInput)
            } else {
                lowerInput.contains(appLower) ||
                    cleanedInput.contains(appLower.replace(" ", "")) ||
                    pkgLower.split('.').any { part -> part.length >= 4 && part in words && part !in listOf("android", "google", "mobile", "apps") }
            }

            val shortHintHit = matchesCommonAlias(words, appLower, pkgLower)
            if (directHit || shortHintHit) {
                found[app.packageName] = app
            }
        }
        return found.values.toList()
    }

    private fun matchesCommonAlias(words: List<String>, appLower: String, pkgLower: String): Boolean {
        if (("twitter" in words || "tweet" in words) && (appLower == "x" || appLower.contains("twitter") || pkgLower.contains("twitter"))) {
            return true
        }
        val aliasGroups = listOf(
            listOf("insta", "ig") to listOf("instagram"),
            listOf("yt") to listOf("youtube"),
            listOf("snap") to listOf("snapchat"),
            listOf("fb") to listOf("facebook"),
            listOf("wa") to listOf("whatsapp"),
            listOf("tele", "tg") to listOf("telegram"),
            listOf("game", "games", "gaming") to listOf("game", "play", "pubg", "bgmi", "clash", "freefire", "cod")
        )
        for ((triggers, targets) in aliasGroups) {
            if (triggers.any { it in words } && targets.any { appLower.contains(it) || pkgLower.contains(it) }) {
                return true
            }
        }
        return false
    }

    private fun extractPacingStyle(lower: String): StudyBlockStyle? {
        return when {
            lower.contains("pomodoro") || lower.contains("25") -> StudyBlockStyle.POMODORO_25
            lower.contains("deep") || lower.contains("50") -> StudyBlockStyle.DEEP_50
            lower.contains("single block") || lower.contains("continuous") || lower.contains("countdown") -> StudyBlockStyle.CUSTOM_COUNTDOWN
            else -> null
        }
    }

    private fun recommendPacing(minutes: Int): StudyBlockStyle = when {
        minutes >= 150 -> StudyBlockStyle.DEEP_50
        minutes >= 45 -> StudyBlockStyle.POMODORO_25
        else -> StudyBlockStyle.CUSTOM_COUNTDOWN
    }

    private fun inferTag(goal: String): String = when {
        goal.contains("code", true) || goal.contains("dev", true) || goal.contains("program", true) -> "Coding"
        goal.contains("read", true) || goal.contains("book", true) -> "Reading"
        goal.contains("writ", true) || goal.contains("essay", true) -> "Writing"
        else -> goal.trim().take(18).ifBlank { "Exam Prep" }
    }

    private fun normalizeNumberWords(input: String): String {
        var out = input.replace(Regex("""\bhalf\s+(?:an?\s+)?hour\b"""), "30 minutes")
        val map = listOf(
            "an hour" to "1 hour",
            "one" to "1",
            "two" to "2",
            "three" to "3",
            "four" to "4",
            "five" to "5",
            "six" to "6",
            "seven" to "7",
            "eight" to "8",
            "nine" to "9",
            "ten" to "10"
        )
        for ((k, v) in map) {
            out = out.replace(Regex("""\b$k\b"""), v)
        }
        return out
    }

    private fun isTimeQuestion(lower: String): Boolean =
        lower.contains("how") && (lower.contains("hour") || lower.contains("long") || lower.contains("time"))

    private fun isNoneOrSkip(lower: String): Boolean =
        lower in setOf("none", "no", "nothing", "skip", "no apps", "nope", "no thanks") ||
            lower.contains("no distracting") || lower.contains("nothing distracts") ||
            lower.startsWith("no,") || lower.startsWith("none,")

    private fun isStartCommand(lower: String): Boolean {
        if (lower.contains("?") || lower.startsWith("how ") || lower.startsWith("when ") || lower.startsWith("should ")) {
            return false
        }
        return lower.contains("start focus") || lower.contains("start studying") || lower.contains("start timer") ||
            lower.contains("let's start") || lower.contains("lets start") || lower == "start"
    }

    private fun isSaveOnlyCommand(lower: String): Boolean {
        if (lower.contains("?") || lower.startsWith("how ") || lower.startsWith("when ")) {
            return false
        }
        return lower.contains("save plan") || lower.contains("apply plan") || lower == "done" ||
            lower == "i'm done" || lower == "im done" || lower.contains("go home") || lower.contains("looks good")
    }

    private fun looksLikeExamUpdate(lower: String): Boolean =
        lower.contains("exam") || lower.contains("preparing") || lower.contains("studying") || lower.contains("goal")

    private fun extractPlainAppCandidate(raw: String): String =
        raw.replace(Regex("(?i)block|distracting|apps|app|are|is|my|mostly|the"), "").trim().take(28)

    private fun nextAssistantMessage(text: String): CoachChatMessage =
        CoachChatMessage(id = "a_${++seqCounter}", role = ChatRole.ASSISTANT, text = text)

    private fun nextUserMessage(text: String, isVoice: Boolean): CoachChatMessage =
        CoachChatMessage(id = "u_${++seqCounter}", role = ChatRole.USER, text = text, isVoiceInput = isVoice)

    companion object {
        fun formatMinutes(minutes: Int): String {
            val h = minutes / 60
            val m = minutes % 60
            return when {
                h > 0 && m > 0 -> "${h}h ${m}m"
                h > 0 -> "${h} hr${if (h > 1) "s" else ""}"
                else -> "${m} min"
            }
        }
    }
}

