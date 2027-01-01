package com.didah.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.diDahDataStore by preferencesDataStore(name = "didah_prefs")

enum class KeyerMode { STRAIGHT, PADDLE }

data class UserPrefs(
  val kochLevel: Int = 2,
  val charWpm: Int = 20,
  val spaceWpm: Int = 10,
  val toneHz: Int = 650,
  val goalMinutes: Int = 10,
  val groupSize: Int = 1,
  val hapticsEnabled: Boolean = true,
  val showHints: Boolean = false,
  val dynamicColor: Boolean = true,
  val keyerMode: KeyerMode = KeyerMode.STRAIGHT,
  val todaySeconds: Int = 0,
  val lastPracticeDate: String = "",
  val streakDays: Int = 0,
  val totalSessions: Int = 0,
)

class PreferencesStore(private val context: Context) {
  private object Keys {
    val KOCH_LEVEL = intPreferencesKey("koch_level")
    val CHAR_WPM = intPreferencesKey("char_wpm")
    val SPACE_WPM = intPreferencesKey("space_wpm")
    val TONE_HZ = intPreferencesKey("tone_hz")
    val GOAL_MIN = intPreferencesKey("goal_min")
    val GROUP_SIZE = intPreferencesKey("group_size")
    val HAPTICS = booleanPreferencesKey("haptics")
    val SHOW_HINTS = booleanPreferencesKey("show_hints")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val KEYER_MODE = stringPreferencesKey("keyer_mode")
    val TODAY_SECONDS = intPreferencesKey("today_seconds")
    val LAST_DATE = stringPreferencesKey("last_date")
    val STREAK_DAYS = intPreferencesKey("streak_days")
    val TOTAL_SESSIONS = intPreferencesKey("total_sessions")
  }

  val prefs: Flow<UserPrefs> = context.diDahDataStore.data.map { p ->
    val today = LocalDate.now().toString()
    val lastDate = p[Keys.LAST_DATE].orEmpty()
    val todaySeconds = if (lastDate == today) p[Keys.TODAY_SECONDS] ?: 0 else 0
    val rawMode = p[Keys.KEYER_MODE] ?: KeyerMode.STRAIGHT.name
    UserPrefs(
      kochLevel = (p[Keys.KOCH_LEVEL] ?: 2).coerceIn(2, MorseAlphabet.KOCH_SEQUENCE.size),
      charWpm = (p[Keys.CHAR_WPM] ?: 20).coerceIn(15, 35),
      spaceWpm = (p[Keys.SPACE_WPM] ?: 10).coerceIn(5, 35),
      toneHz = (p[Keys.TONE_HZ] ?: 650).coerceIn(400, 1000),
      goalMinutes = (p[Keys.GOAL_MIN] ?: 10).coerceIn(5, 30),
      groupSize = (p[Keys.GROUP_SIZE] ?: 1).let { if (it in listOf(1, 3, 5)) it else 1 },
      hapticsEnabled = p[Keys.HAPTICS] ?: true,
      showHints = p[Keys.SHOW_HINTS] ?: false,
      dynamicColor = p[Keys.DYNAMIC_COLOR] ?: true,
      keyerMode = runCatching { KeyerMode.valueOf(rawMode) }.getOrDefault(KeyerMode.STRAIGHT),
      todaySeconds = todaySeconds,
      lastPracticeDate = lastDate,
      streakDays = p[Keys.STREAK_DAYS] ?: 0,
      totalSessions = p[Keys.TOTAL_SESSIONS] ?: 0,
    )
  }

  suspend fun updateKochLevel(level: Int) {
    context.diDahDataStore.edit {
      it[Keys.KOCH_LEVEL] = level.coerceIn(2, MorseAlphabet.KOCH_SEQUENCE.size)
    }
  }

  suspend fun updateCharWpm(wpm: Int) {
    context.diDahDataStore.edit {
      val c = wpm.coerceIn(15, 35)
      it[Keys.CHAR_WPM] = c
      val s = it[Keys.SPACE_WPM] ?: 10
      if (s > c) it[Keys.SPACE_WPM] = c
    }
  }

  suspend fun updateSpaceWpm(wpm: Int) {
    context.diDahDataStore.edit {
      val c = it[Keys.CHAR_WPM] ?: 20
      it[Keys.SPACE_WPM] = wpm.coerceIn(5, c)
    }
  }

  suspend fun updateToneHz(hz: Int) {
    context.diDahDataStore.edit { it[Keys.TONE_HZ] = hz.coerceIn(400, 1000) }
  }

  suspend fun updateGoalMinutes(min: Int) {
    context.diDahDataStore.edit { it[Keys.GOAL_MIN] = min.coerceIn(5, 30) }
  }

  suspend fun updateGroupSize(size: Int) {
    context.diDahDataStore.edit { it[Keys.GROUP_SIZE] = size }
  }

  suspend fun updateHaptics(enabled: Boolean) {
    context.diDahDataStore.edit { it[Keys.HAPTICS] = enabled }
  }

  suspend fun updateShowHints(enabled: Boolean) {
    context.diDahDataStore.edit { it[Keys.SHOW_HINTS] = enabled }
  }

  suspend fun updateDynamicColor(enabled: Boolean) {
    context.diDahDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
  }

  suspend fun updateKeyerMode(mode: KeyerMode) {
    context.diDahDataStore.edit { it[Keys.KEYER_MODE] = mode.name }
  }

  suspend fun addPracticeSeconds(delta: Int) {
    if (delta <= 0) return
    val today = LocalDate.now()
    val todayStr = today.toString()
    val yesterdayStr = today.minusDays(1).toString()
    context.diDahDataStore.edit { p ->
      val lastDate = p[Keys.LAST_DATE].orEmpty()
      val prevSec = if (lastDate == todayStr) p[Keys.TODAY_SECONDS] ?: 0 else 0
      val nextSec = prevSec + delta
      p[Keys.TODAY_SECONDS] = nextSec
      if (lastDate != todayStr) {
        val prevStreak = p[Keys.STREAK_DAYS] ?: 0
        p[Keys.STREAK_DAYS] = if (lastDate == yesterdayStr) prevStreak + 1 else 1
        p[Keys.TOTAL_SESSIONS] = (p[Keys.TOTAL_SESSIONS] ?: 0) + 1
        p[Keys.LAST_DATE] = todayStr
      }
    }
  }

  suspend fun resetProgress() {
    context.diDahDataStore.edit {
      it[Keys.KOCH_LEVEL] = 2
      it[Keys.TODAY_SECONDS] = 0
      it[Keys.STREAK_DAYS] = 0
      it[Keys.TOTAL_SESSIONS] = 0
      it[Keys.LAST_DATE] = ""
    }
  }
}
