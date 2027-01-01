package com.didah.app.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure PCM CW sine-wave engine with 5 ms raised-cosine envelope (click-free).
 * Supports both scheduled Farnsworth pattern playback and low-latency live keying.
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

  @Volatile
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

  /** Plays a Morse string using ARRL Farnsworth timing. Safe to cancel. */
  suspend fun playText(
    text: String,
    charWpm: Int,
    spaceWpm: Int,
    toneHz: Int,
    onCharIndex: ((Int) -> Unit)? = null,
  ) = withContext(Dispatchers.IO) {
    stopPlayback()
    val clean = text.uppercase()
    if (clean.isBlank()) return@withContext

    val t = MorseAlphabet.timing(charWpm, spaceWpm)
    val freq = toneHz.coerceIn(300, 1200).toDouble()
    val ditPcm = renderTone(t.ditMs, freq)
    val dahPcm = renderTone(t.dahMs, freq)
    val elemGap = renderSilence(t.elementGapMs)
    val charGap = renderSilence((t.charGapMs - t.elementGapMs).coerceAtLeast(1.0))
    val wordGap = renderSilence((t.wordGapMs - t.charGapMs).coerceAtLeast(1.0))

    val track = createTrack(ditPcm.size * 4)
    activePlaybackTrack = track
    _isPlaying.value = true

    try {
      track.play()
      val ctx = currentCoroutineContext()
      clean.forEachIndexed { idx, ch ->
        ctx.ensureActive()
        if (ch == ' ') {
          _isToneActive.value = false
          writeAll(track, wordGap)
          return@forEachIndexed
        }
        val code = MorseAlphabet.codeOf(ch)
        if (code.isEmpty()) return@forEachIndexed
        onCharIndex?.invoke(idx)
        code.forEachIndexed { symIdx, sym ->
          ctx.ensureActive()
          _isToneActive.value = true
          writeAll(track, if (sym == '.') ditPcm else dahPcm)
          _isToneActive.value = false
          if (symIdx < code.lastIndex) {
            writeAll(track, elemGap)
          }
        }
        if (idx < clean.lastIndex && clean[idx + 1] != ' ') {
          writeAll(track, charGap)
        }
      }
      // Tail silence so final ramp drains cleanly
      writeAll(track, renderSilence(25.0))
      track.stop()
    } finally {
      _isToneActive.value = false
      _isPlaying.value = false
      if (activePlaybackTrack === track) activePlaybackTrack = null
      runCatching { track.release() }
    }
  }

  private fun writeAll(track: AudioTrack, data: ShortArray) {
    var offset = 0
    while (offset < data.size) {
      val written = track.write(data, offset, data.size - offset)
      if (written <= 0) break
      offset += written
    }
  }

  /** Plays a raw Morse pattern (`.` / `-`, space-separated for inter-char gap). Used for prosigns. */
  suspend fun playCode(
    code: String,
    charWpm: Int,
    spaceWpm: Int,
    toneHz: Int,
  ) = withContext(Dispatchers.IO) {
    stopPlayback()
    val groups = code.trim().split(' ').filter { it.isNotEmpty() }
    if (groups.isEmpty()) return@withContext

    val t = MorseAlphabet.timing(charWpm, spaceWpm)
    val freq = toneHz.coerceIn(300, 1200).toDouble()
    val ditPcm = renderTone(t.ditMs, freq)
    val dahPcm = renderTone(t.dahMs, freq)
    val elemGap = renderSilence(t.elementGapMs)
    val charGap = renderSilence((t.charGapMs - t.elementGapMs).coerceAtLeast(1.0))

    val track = createTrack(ditPcm.size * 4)
    activePlaybackTrack = track
    _isPlaying.value = true

    try {
      track.play()
      val ctx = currentCoroutineContext()
      groups.forEachIndexed { gIdx, group ->
        group.forEachIndexed { symIdx, sym ->
          ctx.ensureActive()
          _isToneActive.value = true
          writeAll(track, if (sym == '.') ditPcm else dahPcm)
          _isToneActive.value = false
          if (symIdx < group.lastIndex) {
            writeAll(track, elemGap)
          }
        }
        if (gIdx < groups.lastIndex) {
          writeAll(track, charGap)
        }
      }
      writeAll(track, renderSilence(25.0))
      track.stop()
    } finally {
      _isToneActive.value = false
      _isPlaying.value = false
      if (activePlaybackTrack === track) activePlaybackTrack = null
      runCatching { track.release() }
    }
  }

  /** Plays a short confirmation or miss feedback chirp. */
  suspend fun playCue(correct: Boolean, baseHz: Int) = withContext(Dispatchers.IO) {
    val freq = if (correct) (baseHz + 180).toDouble() else 260.0
    val duration = if (correct) 55.0 else 110.0
    val pcm = renderTone(duration, freq)
    val track = createTrack(pcm.size * 2)
    try {
      track.play()
      writeAll(track, pcm)
      writeAll(track, renderSilence(15.0))
      track.stop()
    } finally {
      runCatching { track.release() }
    }
  }

  fun stopPlayback() {
    activePlaybackTrack?.let {
      runCatching {
        it.pause()
        it.flush()
        it.release()
      }
    }
    activePlaybackTrack = null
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
      val track = createTrack(chunkFrames * 4)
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
        runCatching { track.release() }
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
