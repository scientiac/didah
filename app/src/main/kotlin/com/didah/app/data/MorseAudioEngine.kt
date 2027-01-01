package com.didah.app.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure PCM CW sine-wave engine with 5 ms raised-cosine envelope (click-free).
 * Thread-safe: each playback session owns its own AudioTrack release, eliminating
 * native AudioTrack IllegalStateException crashes on rapid taps.
 */
class MorseAudioEngine {
  companion object {
    private const val SAMPLE_RATE = 44100
    private const val RAMP_MS = 5.0
    private const val AMPLITUDE = 0.72
  }

  private val _isToneActive = MutableStateFlow(false)
  val isToneActive: StateFlow<Boolean> = _isToneActive.asStateFlow()

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val liveKeyDown = AtomicBoolean(false)
  private val liveToneHz = AtomicInteger(650)
  private val liveThreadRunning = AtomicBoolean(false)
  private var liveThread: Thread? = null

  private val playbackGeneration = AtomicLong(0L)
  private val trackLock = Any()
  private var activePlaybackTrack: AudioTrack? = null

  fun updateToneHz(hz: Int) {
    liveToneHz.set(hz.coerceIn(300, 1200))
  }

  private fun createTrack(bufferBytes: Int): AudioTrack {
    val minBytes = AudioTrack.getMinBufferSize(
      SAMPLE_RATE,
      AudioFormat.CHANNEL_OUT_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
    ).coerceAtLeast(1024)

    return AudioTrack.Builder()
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build(),
      )
      .setAudioFormat(
        AudioFormat.Builder()
          .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setSampleRate(SAMPLE_RATE)
          .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
          .build(),
      )
      .setBufferSizeInBytes(bufferBytes.coerceAtLeast(minBytes))
      .setTransferMode(AudioTrack.MODE_STREAM)
      .build()
  }

  private fun renderTone(durationMs: Double, freqHz: Double): ShortArray {
    val totalSamples = ((SAMPLE_RATE * durationMs) / 1000.0).toInt().coerceAtLeast(1)
    val rampSamples = ((SAMPLE_RATE * RAMP_MS) / 1000.0).toInt()
      .coerceAtMost(totalSamples / 2)
      .coerceAtLeast(1)
    val phaseStep = 2.0 * PI * freqHz / SAMPLE_RATE
    val pcm = ShortArray(totalSamples)
    for (i in 0 until totalSamples) {
      val env = when {
        i < rampSamples -> 0.5 * (1.0 - cos(PI * i / rampSamples))
        i >= totalSamples - rampSamples -> {
          val remaining = totalSamples - 1 - i
          0.5 * (1.0 - cos(PI * remaining / rampSamples))
        }
        else -> 1.0
      }
      pcm[i] = (sin(phaseStep * i) * env * AMPLITUDE * Short.MAX_VALUE).toInt().toShort()
    }
    return pcm
  }

  private fun renderSilence(durationMs: Double): ShortArray {
    val samples = ((SAMPLE_RATE * durationMs) / 1000.0).toInt().coerceAtLeast(1)
    return ShortArray(samples)
  }

  /** Plays a Morse string using ARRL Farnsworth timing. Safe to cancel or interrupt rapidly. */
  suspend fun playText(
    text: String,
    charWpm: Int,
    spaceWpm: Int,
    toneHz: Int,
    onCharIndex: ((Int) -> Unit)? = null,
  ) {
    val clean = text.uppercase()
    if (clean.isBlank()) return
    val codeGroups = buildList {
      clean.forEachIndexed { idx, ch ->
        if (ch == ' ') {
          add(idx to null)
        } else {
          val code = MorseAlphabet.codeOf(ch)
          if (code.isNotEmpty()) add(idx to code)
        }
      }
    }
    if (codeGroups.isEmpty()) return

    val t = MorseAlphabet.timing(charWpm, spaceWpm)
    val elemGapMs = t.elementGapMs
    val charGapMs = (t.charGapMs - t.elementGapMs).coerceAtLeast(1.0)
    val wordGapMs = (t.wordGapMs - t.charGapMs).coerceAtLeast(1.0)

    playSequence(
      charWpm = charWpm,
      toneHz = toneHz,
      steps = codeGroups,
      elemGapMs = elemGapMs,
      charGapMs = charGapMs,
      wordGapMs = wordGapMs,
      onStepIndex = onCharIndex,
    )
  }

  /** Plays a raw Morse pattern (`.` / `-`, space-separated for inter-char gap). Used for prosigns. */
  suspend fun playCode(
    code: String,
    charWpm: Int,
    spaceWpm: Int,
    toneHz: Int,
  ) {
    val groups = code.trim().split(' ').filter { it.isNotEmpty() }
    if (groups.isEmpty()) return

    val t = MorseAlphabet.timing(charWpm, spaceWpm)
    playSequence(
      charWpm = charWpm,
      toneHz = toneHz,
      steps = groups.mapIndexed { idx, g -> idx to g },
      elemGapMs = t.elementGapMs,
      charGapMs = (t.charGapMs - t.elementGapMs).coerceAtLeast(1.0),
      wordGapMs = t.wordGapMs,
      onStepIndex = null,
    )
  }

  private suspend fun playSequence(
    charWpm: Int,
    toneHz: Int,
    steps: List<Pair<Int, String?>>,
    elemGapMs: Double,
    charGapMs: Double,
    wordGapMs: Double,
    onStepIndex: ((Int) -> Unit)?,
  ) = withContext(Dispatchers.IO) {
    val myGen = playbackGeneration.incrementAndGet()
    pauseAndFlushActiveTrack()

    val ditMs = MorseAlphabet.ditMs(charWpm)
    val freq = toneHz.coerceIn(300, 1200).toDouble()
    val ditPcm = renderTone(ditMs, freq)
    val dahPcm = renderTone(ditMs * 3.0, freq)
    val elemGap = renderSilence(elemGapMs)
    val charGap = renderSilence(charGapMs)
    val wordGap = renderSilence(wordGapMs)

    val track = try {
      createTrack(ditPcm.size * 4)
    } catch (_: Throwable) {
      return@withContext
    }

    synchronized(trackLock) {
      if (playbackGeneration.get() != myGen) {
        try { track.release() } catch (_: Throwable) {}
        return@withContext
      }
      activePlaybackTrack = track
    }
    _isPlaying.value = true

    try {
      track.play()
      val ctx = currentCoroutineContext()
      steps.forEachIndexed { sIdx, (origIdx, code) ->
        if (playbackGeneration.get() != myGen) return@withContext
        ctx.ensureActive()
        if (code == null) {
          _isToneActive.value = false
          if (!writeSafe(track, wordGap, myGen)) return@withContext
          return@forEachIndexed
        }
        onStepIndex?.invoke(origIdx)
        code.forEachIndexed { symIdx, sym ->
          if (playbackGeneration.get() != myGen) return@withContext
          ctx.ensureActive()
          _isToneActive.value = true
          if (!writeSafe(track, if (sym == '.') ditPcm else dahPcm, myGen)) return@withContext
          _isToneActive.value = false
          if (symIdx < code.lastIndex) {
            if (!writeSafe(track, elemGap, myGen)) return@withContext
          }
        }
        val nextIsWord = steps.getOrNull(sIdx + 1)?.second == null
        if (sIdx < steps.lastIndex && !nextIsWord) {
          if (!writeSafe(track, charGap, myGen)) return@withContext
        }
      }
      if (playbackGeneration.get() == myGen) {
        writeSafe(track, renderSilence(25.0), myGen)
        try { track.stop() } catch (_: Throwable) {}
      }
    } catch (_: IllegalStateException) {
      // Track was interrupted cleanly by a newer playback call
    } finally {
      synchronized(trackLock) {
        if (activePlaybackTrack === track) {
          activePlaybackTrack = null
        }
        try { track.release() } catch (_: Throwable) {}
      }
      if (playbackGeneration.get() == myGen) {
        _isPlaying.value = false
        if (!liveKeyDown.get()) {
          _isToneActive.value = false
        }
      }
    }
  }

  private fun writeSafe(track: AudioTrack, data: ShortArray, myGen: Long): Boolean {
    var offset = 0
    while (offset < data.size) {
      if (playbackGeneration.get() != myGen) return false
      val chunk = (data.size - offset).coerceAtMost(1024)
      val written = try {
        track.write(data, offset, chunk)
      } catch (_: IllegalStateException) {
        return false
      }
      if (written <= 0) return false
      offset += written
    }
    return true
  }

  /** Plays a short confirmation or miss feedback chirp. */
  suspend fun playCue(correct: Boolean, baseHz: Int) = withContext(Dispatchers.IO) {
    val freq = if (correct) (baseHz + 180).toDouble() else 260.0
    val duration = if (correct) 55.0 else 110.0
    val pcm = renderTone(duration, freq)
    val track = try {
      createTrack(pcm.size * 2)
    } catch (_: Throwable) {
      return@withContext
    }
    try {
      track.play()
      var offset = 0
      while (offset < pcm.size) {
        val written = track.write(pcm, offset, pcm.size - offset)
        if (written <= 0) break
        offset += written
      }
      val tail = renderSilence(15.0)
      track.write(tail, 0, tail.size)
      track.stop()
    } catch (_: Throwable) {
      // Ignore interrupted feedback cue
    } finally {
      try { track.release() } catch (_: Throwable) {}
    }
  }

  /** Signals active playback to stop without releasing its track from another thread. */
  private fun pauseAndFlushActiveTrack() {
    synchronized(trackLock) {
      activePlaybackTrack?.let {
        try {
          it.pause()
          it.flush()
        } catch (_: Throwable) {
          // Track may already be stopping/stopped
        }
      }
    }
  }

  fun stopPlayback() {
    playbackGeneration.incrementAndGet()
    pauseAndFlushActiveTrack()
    _isPlaying.value = false
    if (!liveKeyDown.get()) {
      _isToneActive.value = false
    }
  }

  /** Starts the low-latency continuous oscillator thread for the Brass Pounder. */
  fun startLiveOscillator() {
    if (liveThreadRunning.getAndSet(true)) return
    liveThread = Thread({
      val chunkFrames = 256
      val buffer = ShortArray(chunkFrames)
      val track = try {
        createTrack(chunkFrames * 4)
      } catch (_: Throwable) {
        liveThreadRunning.set(false)
        return@Thread
      }
      var phase = 0.0
      var env = 0.0
      val envStep = 1.0 / ((SAMPLE_RATE * RAMP_MS) / 1000.0).coerceAtLeast(1.0)

      try {
        track.play()
        while (liveThreadRunning.get()) {
          val target = if (liveKeyDown.get()) 1.0 else 0.0
          val freq = liveToneHz.get().toDouble()
          val phaseInc = 2.0 * PI * freq / SAMPLE_RATE

          for (i in 0 until chunkFrames) {
            if (env < target) {
              env = (env + envStep).coerceAtMost(1.0)
            } else if (env > target) {
              env = (env - envStep).coerceAtLeast(0.0)
            }
            if (env > 0.0001) {
              buffer[i] = (sin(phase) * env * AMPLITUDE * Short.MAX_VALUE).toInt().toShort()
              phase += phaseInc
              if (phase >= 2.0 * PI) phase -= 2.0 * PI
            } else {
              buffer[i] = 0
              phase = 0.0
            }
          }
          track.write(buffer, 0, chunkFrames)
        }
        track.stop()
      } catch (_: Throwable) {
        // Ignore teardown interrupts
      } finally {
        try { track.release() } catch (_: Throwable) {}
      }
    }, "DiDah-CW-Oscillator").apply {
      isDaemon = true
      priority = Thread.MAX_PRIORITY
      start()
    }
  }

  fun setLiveKeyDown(down: Boolean) {
    liveKeyDown.set(down)
    _isToneActive.value = down
  }

  fun stopLiveOscillator() {
    liveKeyDown.set(false)
    liveThreadRunning.set(false)
    liveThread?.join(150)
    liveThread = null
    _isToneActive.value = false
  }

  fun release() {
    stopPlayback()
    stopLiveOscillator()
  }
}
