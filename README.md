# Exam Focusser

Native Android focus, study-timer, and digital-wellbeing application built with Kotlin, Jetpack Compose (Material 3), Room, DataStore Preferences, and WorkManager.

## Key Capabilities

- **Focus Sessions & Personal Study Assistant**: Pomodoro, deep-focus countdown, stopwatch, Strict Mode locking, Silent Focus (Auto-DND + held notification summaries), foreground-service ambient sound synthesis, and interactive study-goal onboarding.
- **On-Device App & Content Blocker**: Per-app hard blocking, daily time limits, mindful pauses, short-form feed detection (YouTube Shorts, Instagram Reels, Snapchat Spotlight, Facebook Reels), YouTube Study Mode channel whitelisting, and browser URL filtering / study whitelist.
- **Launch Permission Setup Gate**: Guided sequential setup check for Notifications, Usage Access, Display Over Other Apps, Accessibility Service, Unrestricted Battery, Silent Focus / DND, Exact Alarms, and Device Admin guard.
- **Adaptive Responsive UI**: Dark-first Material 3 interface supporting compact phones as well as expanded tablet / landscape layouts via navigation rail adaptation.

## Algorithmic Engine (`com.regainclone.focus.engine.algorithms`)

- **`FocusStateMachine`** (`FocusStateMachine.kt`): Deterministic finite automaton managing session and blocking transitions (`IDLE`, `MINDFUL_PAUSE`, `TEMP_PASS`, `FOCUS_ACTIVE`, `BREAK_PHASE`, `STRICT_LOCKED`, `TAMPER_INTERCEPT`).
- **`AhoCorasickMatcher` & `ReversedDomainTrie`** (`TextAndDomainMatchers.kt`): Multi-pattern string matching and subdomain-aware domain trie for URL/channel filtering.
- **`AccessibilityTreeScanner`** (`AccessibilityTreeScanner.kt`): Depth-bounded iterative BFS with debounce throttling and LRU caching for low-overhead foreground UI inspection.
- **`ScheduleIntervalEngine`** (`ScheduleIntervalEngine.kt`): Sweep-line interval merging and priority scheduling for recurring weekly focus blocks.
- **`AdaptiveFrictionEngine`** (`AdaptiveFrictionEngine.kt`): Sliding-window relapse tracking with bounded exponential pause escalation.
- **`FocusAnalyticsEngine`** (`FocusAnalyticsEngine.kt`): 7-day EMA trends and weighted daily Focus Score computation.
- **`TamperHeuristicEngine`** (`TamperHeuristicEngine.kt`): Ring-buffer transition and window-geometry checks to guard Strict Mode sessions.

## Tech Stack & Requirements

- **Application ID**: `com.regainclone.focus`
- **Min SDK**: `26` (Android 8.0)
- **Target SDK**: `34`
- **Compile SDK**: `36`
- **JDK**: Java 17 toolchain
- **Persistence**: Room (`app/schemas/`) + Jetpack DataStore

## Building & Testing

Run the unit tests:

```bash
# macOS / Linux
./gradlew testDebugUnitTest

# Windows
.\gradlew.bat testDebugUnitTest
```

Build the debug APK (`app/build/outputs/apk/debug/app-debug.apk`):

```bash
# macOS / Linux
./gradlew assembleDebug

# Windows
.\gradlew.bat assembleDebug
```
