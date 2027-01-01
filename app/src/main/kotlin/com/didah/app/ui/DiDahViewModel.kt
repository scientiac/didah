package com.didah.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.didah.app.data.KeyerMode
import com.didah.app.data.MorseAlphabet
import com.didah.app.data.MorseAudioEngine
import com.didah.app.data.PreferencesStore
import com.didah.app.data.UserPrefs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class FeedbackKind { NONE, HIT, MISS }

data class KochUiState(
  val prompt: String = "",
  val typed: String = "",
  val attempts: Int = 0,
  val hits: Int = 0,
  val feedback: FeedbackKind = FeedbackKind.NONE,
  val revealedChar: Char? = null,
  val activePromptIndex: Int = -1,
  val canUnlockNext: Boolean = false,
  val sessionActive: Boolean = false,
) {
  val accuracy: Float get() = if (attempts == 0) 0f else hits.toFloat() / attempts.toFloat()
  val accuracyPct: Int get() = (accuracy * 100f).toInt()
}

data class PounderUiState(
  val currentCode: String = "",
  val decodedText: String = "",
  val isKeyDown: Boolean = false,
)

class DiDahViewModel(application: Application) : AndroidViewModel(application) {
  companion object {
    const val UNLOCK_MIN_ATTEMPTS = 20
    const val UNLOCK_THRESHOLD = 0.90f
  }

  private val store = PreferencesStore(application)
  val audio = MorseAudioEngine()

  val prefs: StateFlow<UserPrefs> = store.prefs.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = UserPrefs(),
  )

  private val _koch = MutableStateFlow(KochUiState())
  val koch: StateFlow<KochUiState> = _koch.asStateFlow()

  private val _pounder = MutableStateFlow(PounderUiState())
  val pounder: StateFlow<PounderUiState> = _pounder.asStateFlow()

  private val _activeSoundboardChar = MutableStateFlow<Char?>(null)
  val activeSoundboardChar: StateFlow<Char?> = _activeSoundboardChar.asStateFlow()

  private val _activeSignalLabel = MutableStateFlow<String?>(null)
  val activeSignalLabel: StateFlow<String?> = _activeSignalLabel.asStateFlow()

  val isToneActive: StateFlow<Boolean> = audio.isToneActive
  val isPlaying: StateFlow<Boolean> = audio.isPlaying

  private var playJob: Job? = null
  private var feedbackJob: Job? = null
  private var decodeGapJob: Job? = null
  private var paddleJob: Job? = null
  private var keyDownAtMs: Long = 0L

  init {
    viewModelScope.launch {
      prefs.collect { p ->
        audio.updateToneHz(p.toneHz)
      }
    }
    // Lightweight practice clock: increments only while actively drilling Koch
    viewModelScope.launch {
      while (true) {
        delay(5_000L)
        if (_koch.value.sessionActive) {
          store.addPracticeSeconds(5)
        }
      }
    }
  }

  fun unlockedChars(level: Int = prefs.value.kochLevel): List<Char> =
    MorseAlphabet.KOCH_SEQUENCE.take(level.coerceIn(2, MorseAlphabet.KOCH_SEQUENCE.size))

  // --- Koch Trainer ---

  fun startOrReplayPrompt() {
    val state = _koch.value
    if (state.prompt.isEmpty()) {
      nextPrompt(autoPlay = true)
    } else {
      playCurrentPrompt()
    }
  }

  fun nextPrompt(autoPlay: Boolean = true) {
    val p = prefs.value
    val pool = unlockedChars(p.kochLevel)
    val next = buildString {
      repeat(p.groupSize) {
        // Weight newest unlocked char slightly higher so users hear it often
        val ch = if (Random.nextFloat() < 0.35f) pool.last() else pool.random()
        append(ch)
      }
    }
    _koch.update {
      it.copy(
        prompt = next,
        typed = "",
        feedback = FeedbackKind.NONE,
        revealedChar = null,
        activePromptIndex = -1,
        sessionActive = true,
      )
    }
    if (autoPlay) playCurrentPrompt()
  }

  private fun playCurrentPrompt() {
    val prompt = _koch.value.prompt
    if (prompt.isEmpty()) return
    val p = prefs.value
    playJob?.cancel()
    playJob = viewModelScope.launch {
      _koch.update { it.copy(sessionActive = true) }
      audio.playText(
        text = prompt,
        charWpm = p.charWpm,
        spaceWpm = p.spaceWpm,
        toneHz = p.toneHz,
        onCharIndex = { idx -> _koch.update { it.copy(activePromptIndex = idx) } },
      )
      _koch.update { it.copy(activePromptIndex = -1) }
    }
  }

  fun submitAnswer(char: Char): Boolean? {
    val state = _koch.value
    if (state.prompt.isEmpty()) {
      previewChar(char)
      return null
    }
    val expected = state.prompt.getOrNull(state.typed.length) ?: return null
    val hit = char.uppercaseChar() == expected.uppercaseChar()
    val newAttempts = state.attempts + 1
    val newHits = state.hits + if (hit) 1 else 0
    val newTyped = state.typed + expected
    val canUnlock = newAttempts >= UNLOCK_MIN_ATTEMPTS &&
      (newHits.toFloat() / newAttempts) >= UNLOCK_THRESHOLD &&
      prefs.value.kochLevel < MorseAlphabet.KOCH_SEQUENCE.size

    _koch.update {
      it.copy(
        typed = newTyped,
        attempts = newAttempts,
        hits = newHits,
        feedback = if (hit) FeedbackKind.HIT else FeedbackKind.MISS,
        revealedChar = expected,
        canUnlockNext = canUnlock,
        sessionActive = true,
      )
    }

    feedbackJob?.cancel()
    feedbackJob = viewModelScope.launch {
      val tone = prefs.value.toneHz
      if (hit) {
        audio.playCue(correct = true, baseHz = tone)
      } else {
        // Teach by sound on miss: play the expected character back immediately
        audio.playCue(correct = false, baseHz = tone)
        delay(120)
        audio.playText(
          text = expected.toString(),
          charWpm = prefs.value.charWpm,
          spaceWpm = prefs.value.spaceWpm,
          toneHz = tone,
        )
      }
      if (newTyped.length >= state.prompt.length) {
        delay(if (hit) 240 else 420)
        nextPrompt(autoPlay = true)
      } else {
        delay(180)
        _koch.update { it.copy(feedback = FeedbackKind.NONE) }
      }
    }
    return hit
  }

  fun unlockNextLevel() {
    val nextLevel = (prefs.value.kochLevel + 1).coerceAtMost(MorseAlphabet.KOCH_SEQUENCE.size)
    viewModelScope.launch {
      store.updateKochLevel(nextLevel)
      _koch.value = KochUiState(sessionActive = true)
      val newest = MorseAlphabet.KOCH_SEQUENCE[nextLevel - 1]
      audio.playText(
        text = newest.toString(),
        charWpm = prefs.value.charWpm,
        spaceWpm = prefs.value.spaceWpm,
        toneHz = prefs.value.toneHz,
      )
      delay(350)
      nextPrompt(autoPlay = true)
    }
  }

  fun resetKochRound() {
    playJob?.cancel()
    audio.stopPlayback()
    _koch.value = KochUiState()
  }

  fun setSessionActive(active: Boolean) {
    _koch.update { it.copy(sessionActive = active) }
  }

  // --- Soundboard ---

  fun previewChar(char: Char) {
    val p = prefs.value
    playJob?.cancel()
    _activeSignalLabel.value = null
    playJob = viewModelScope.launch {
      _activeSoundboardChar.value = char
      audio.playText(
        text = char.toString(),
        charWpm = p.charWpm,
        spaceWpm = p.charWpm, // single character at full rhythm
        toneHz = p.toneHz,
      )
      _activeSoundboardChar.value = null
    }
  }

  fun previewSignal(signal: MorseAlphabet.SignalEntry) {
    val p = prefs.value
    playJob?.cancel()
    _activeSoundboardChar.value = null
    playJob = viewModelScope.launch {
      _activeSignalLabel.value = signal.label
      audio.playCode(
        code = signal.code,
        charWpm = p.charWpm,
        spaceWpm = if (signal.isProsign) p.charWpm else p.spaceWpm,
        toneHz = p.toneHz,
      )
      _activeSignalLabel.value = null
    }
  }

  fun previewTone(hz: Int) {
    playJob?.cancel()
    playJob = viewModelScope.launch {
      audio.playText(text = "E", charWpm = 18, spaceWpm = 18, toneHz = hz)
    }
  }

  // --- Brass Pounder ---

  fun onPounderEnter() {
    playJob?.cancel()
    audio.stopPlayback()
    audio.startLiveOscillator()
  }

  fun onPounderExit() {
    paddleJob?.cancel()
    decodeGapJob?.cancel()
    audio.setLiveKeyDown(false)
    audio.stopLiveOscillator()
  }

  fun onStraightKeyDown() {
    if (_pounder.value.isKeyDown) return
    decodeGapJob?.cancel()
    keyDownAtMs = System.currentTimeMillis()
    audio.setLiveKeyDown(true)
    _pounder.update { it.copy(isKeyDown = true) }
  }

  fun onStraightKeyUp() {
    if (!_pounder.value.isKeyDown) return
    val heldMs = (System.currentTimeMillis() - keyDownAtMs).coerceAtLeast(1L)
    audio.setLiveKeyDown(false)
    val dit = MorseAlphabet.ditMs(prefs.value.charWpm)
    val symbol = if (heldMs >= dit * 2.0) '-' else '.'
    _pounder.update {
      it.copy(
        isKeyDown = false,
        currentCode = it.currentCode + symbol,
      )
    }
    scheduleDecodeGap()
  }

  fun onPaddlePress(symbol: Char) {
    paddleJob?.cancel()
    decodeGapJob?.cancel()
    paddleJob = viewModelScope.launch {
      val dit = MorseAlphabet.ditMs(prefs.value.charWpm)
      val onMs = (if (symbol == '.') dit else dit * 3.0).toLong().coerceAtLeast(35L)
      val offMs = dit.toLong().coerceAtLeast(35L)
      while (true) {
        audio.setLiveKeyDown(true)
        _pounder.update { it.copy(isKeyDown = true) }
        delay(onMs)
        audio.setLiveKeyDown(false)
        _pounder.update {
          it.copy(
            isKeyDown = false,
            currentCode = it.currentCode + symbol,
          )
        }
        delay(offMs)
      }
    }
  }

  fun onPaddleRelease() {
    paddleJob?.cancel()
    audio.setLiveKeyDown(false)
    _pounder.update { it.copy(isKeyDown = false) }
    scheduleDecodeGap()
  }

  private fun scheduleDecodeGap() {
    decodeGapJob?.cancel()
    val dit = MorseAlphabet.ditMs(prefs.value.charWpm)
    val charDelay = (dit * 3.8).toLong().coerceIn(240L, 650L)
    val wordDelay = (dit * 9.0).toLong().coerceIn(650L, 1600L)
    decodeGapJob = viewModelScope.launch {
      delay(charDelay)
      val code = _pounder.value.currentCode
      if (code.isNotEmpty()) {
        val decoded = MorseAlphabet.decode(code) ?: '·'
        _pounder.update {
          it.copy(
            currentCode = "",
            decodedText = (it.decodedText + decoded).takeLast(48),
          )
        }
      }
      delay((wordDelay - charDelay).coerceAtLeast(300L))
      val txt = _pounder.value.decodedText
      if (txt.isNotEmpty() && !txt.endsWith(' ')) {
        _pounder.update { it.copy(decodedText = "$txt ") }
      }
    }
  }

  fun pounderBackspace() {
    decodeGapJob?.cancel()
    _pounder.update {
      if (it.currentCode.isNotEmpty()) {
        it.copy(currentCode = it.currentCode.dropLast(1))
      } else {
        it.copy(decodedText = it.decodedText.dropLast(1))
      }
    }
  }

  fun pounderClear() {
    decodeGapJob?.cancel()
    _pounder.value = PounderUiState()
  }

  fun pounderPlayBack() {
    val text = _pounder.value.decodedText.trim()
    if (text.isEmpty()) return
    val p = prefs.value
    playJob?.cancel()
    audio.stopLiveOscillator()
    playJob = viewModelScope.launch {
      audio.playText(text, p.charWpm, p.spaceWpm, p.toneHz)
      audio.startLiveOscillator()
    }
  }

  fun setKeyerMode(mode: KeyerMode) {
    viewModelScope.launch { store.updateKeyerMode(mode) }
  }

  // --- Settings ---

  fun setCharWpm(wpm: Int) { viewModelScope.launch { store.updateCharWpm(wpm) } }
  fun setSpaceWpm(wpm: Int) { viewModelScope.launch { store.updateSpaceWpm(wpm) } }
  fun setToneHz(hz: Int) { viewModelScope.launch { store.updateToneHz(hz) } }
  fun setGoalMinutes(min: Int) { viewModelScope.launch { store.updateGoalMinutes(min) } }
  fun setGroupSize(size: Int) { viewModelScope.launch { store.updateGroupSize(size) } }
  fun setHaptics(enabled: Boolean) { viewModelScope.launch { store.updateHaptics(enabled) } }
  fun setShowHints(enabled: Boolean) { viewModelScope.launch { store.updateShowHints(enabled) } }
  fun setDynamicColor(enabled: Boolean) { viewModelScope.launch { store.updateDynamicColor(enabled) } }
  fun setKochLevel(level: Int) {
    viewModelScope.launch {
      store.updateKochLevel(level)
      _koch.value = KochUiState()
    }
  }

  fun resetAllProgress() {
    playJob?.cancel()
    audio.stopPlayback()
    _koch.value = KochUiState()
    viewModelScope.launch { store.resetProgress() }
  }

  override fun onCleared() {
    audio.release()
    super.onCleared()
  }
}
