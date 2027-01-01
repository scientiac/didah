package com.didah.app.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Single persistent continuous PCM CW mixer engine with 6 ms raised-cosine envelope.
 *
 * Eliminates start/end pops and "unplugged speaker" thumps caused by repeatedly
 * creating, pausing/flushing, and releasing AudioTrack instances per character/cue.
 * All voices share one always-warm AudioTrack while the app is in the foreground,
 * streaming pure zeros when idle and smoothly ramping envelopes to zero before any
 * frequency switch, interruption, or background teardown.
 */
class MorseAudioEngine {
  companion object {
    private const val SAMPLE_RATE = 44100
    private const val RAMP_MS = 6.0
    private const val TONE_AMPLITUDE = 0.65
    private const val CUE_AMPLITUDE = 0.42
    private const val CHUNK_FRAMES = 256
    private const val SILENT_WARMUP_CHUNKS = 3
    private const val SILENT_TAIL_CHUNKS = 12
  }

  private data class Segment(
    val durationSamples: Int,
    val isTone: Boolean,
    val freqHz: Double,
    val stepIndex: Int = -1,
  )

  private class PlaybackPlan(
    val generation: Long,
    val segments: List<Segment>,
    val onStepIndex: ((Int) -> Unit)?,
    val done: CompletableDeferred<Unit> = CompletableDeferred(),
  )

  private class CuePlan(
    val freqHz: Double,
    val durationSamples: Int,
    val done: CompletableDeferred<Unit> = CompletableDeferred(),
  )

  private class SmoothVoice {
    var phase: Double = 0.0
    var ramp: Double = 0.0 // Linear ramp [0..1]; actual gain is raised-cosine
    var freqHz: Double = 650.0

    fun nextSample(targetOn: Boolean, rampStep: Double, amplitude: Double): Double {
      if (targetOn) {
        if (ramp < 1.0) ramp = (ramp + rampStep).coerceAtMost(1.0)
      } else {
        if (ramp > 0.0) ramp = (ramp - rampStep).coerceAtLeast(0.0)
      }
      if (ramp <= 0.0001) {
        ramp = 0.0
        phase = 0.0
        return 0.0
      }
      val env = 0.5 * (1.0 - cos(PI * ramp))
      val sample = sin(phase) * env * amplitude
      phase += 2.0 * PI * freqHz / SAMPLE_RATE
      if (phase >= 2.0 * PI) phase -= 2.0 * PI
      return sample
    }
  }

  private val _isToneActive = MutableStateFlow(false)
  val isToneActive: StateFlow<Boolean> = _isToneActive.asStateFlow()

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val liveKeyDown = AtomicBoolean(false)
  private val liveToneHz = AtomicInteger(650)

  private val playbackGeneration = AtomicLong(0L)
  private val threadLock = Any()
  private val mixerRunning = AtomicBoolean(false)
  private var mixerThread: Thread? = null

  @Volatile
  private var pendingPlayback: PlaybackPlan? = null

  @Volatile
  private var pendingCue: CuePlan? = null

  @Volatile
  private var cancelCurrentPlayback = false

  fun updateToneHz(hz: Int) {
    liveToneHz.set(hz.coerceIn(300, 1200))
  }

  /** Call from Activity.onStart() to keep the audio path warm with zero pop between sounds. */
  fun onAppStart() {
    ensureMixerRunning()
  }

  /** Call from Activity.onStop() to fade out cleanly and release the audio track. */
  fun onAppStop() {
    liveKeyDown.set(false)
    stopPlayback()
    shutdownMixer()
  }

  private fun ensureMixerRunning() {
    synchronized(threadLock) {
      if (mixerRunning.get() && mixerThread?.isAlive == true) return
      mixerRunning.set(true)
      mixerThread = Thread(::runMixerLoop, "DiDah-Audio-Mixer").apply {
        isDaemon = true
        priority = Thread.MAX_PRIORITY
        start()
      }
    }
  }

  private fun shutdownMixer() {
    val threadToJoin: Thread?
    synchronized(threadLock) {
      if (!mixerRunning.getAndSet(false)) return
      threadToJoin = mixerThread
      mixerThread = null
    }
    threadToJoin?.join(400)
    _isPlaying.value = false
    _isToneActive.value = false
  }

  private fun createTrack(): AudioTrack {
    val minBytes = AudioTrack.getMinBufferSize(
      SAMPLE_RATE,
      AudioFormat.CHANNEL_OUT_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
    ).coerceAtLeast(CHUNK_FRAMES * 4)
    val bufferBytes = minBytes.coerceAtLeast(CHUNK_FRAMES * 8)

    return AudioTrack.Builder()
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
          .build(),
      )
      .setAudioFormat(
        AudioFormat.Builder()
          .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setSampleRate(SAMPLE_RATE)
          .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
          .build(),
      )
      .setBufferSizeInBytes(bufferBytes)
      .setTransferMode(AudioTrack.MODE_STREAM)
      .build()
  }

  private fun msToSamples(ms: Double): Int =
    ((SAMPLE_RATE * ms) / 1000.0).toInt().coerceAtLeast(1)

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

    enqueueSequence(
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
    enqueueSequence(
      charWpm = charWpm,
      toneHz = toneHz,
      steps = groups.mapIndexed { idx, g -> idx to g },
      elemGapMs = t.elementGapMs,
      charGapMs = (t.charGapMs - t.elementGapMs).coerceAtLeast(1.0),
      wordGapMs = t.wordGapMs,
      onStepIndex = null,
    )
  }

  private suspend fun enqueueSequence(
    charWpm: Int,
    toneHz: Int,
    steps: List<Pair<Int, String?>>,
    elemGapMs: Double,
    charGapMs: Double,
    wordGapMs: Double,
    onStepIndex: ((Int) -> Unit)?,
  ) {
    ensureMixerRunning()
    val freq = toneHz.coerceIn(300, 1200).toDouble()
    val ditMs = MorseAlphabet.ditMs(charWpm)
    val ditSamples = msToSamples(ditMs)
    val dahSamples = msToSamples(ditMs * 3.0)
    val elemGapSamples = msToSamples(elemGapMs)
    val charGapSamples = msToSamples(charGapMs)
    val wordGapSamples = msToSamples(wordGapMs)

    val segments = buildList {
      steps.forEachIndexed { sIdx, (origIdx, code) ->
        if (code == null) {
          add(Segment(wordGapSamples, isTone = false, freqHz = freq))
          return@forEachIndexed
        }
        code.forEachIndexed { symIdx, sym ->
          add(
            Segment(
              durationSamples = if (sym == '.') ditSamples else dahSamples,
              isTone = true,
              freqHz = freq,
              stepIndex = if (symIdx == 0) origIdx else -1,
            ),
          )
          if (symIdx < code.lastIndex) {
            add(Segment(elemGapSamples, isTone = false, freqHz = freq))
          }
        }
        val nextIsWord = steps.getOrNull(sIdx + 1)?.second == null
        if (sIdx < steps.lastIndex && !nextIsWord) {
          add(Segment(charGapSamples, isTone = false, freqHz = freq))
        }
      }
    }

    val myGen = playbackGeneration.incrementAndGet()
    val plan = PlaybackPlan(myGen, segments, onStepIndex)
    synchronized(threadLock) {
      pendingPlayback?.done?.complete(Unit)
      pendingPlayback = plan
      cancelCurrentPlayback = true
    }
    _isPlaying.value = true
    try {
      plan.done.await()
    } finally {
      // If the caller coroutine was cancelled externally, ask the mixer to fade out cleanly
      if (!plan.done.isCompleted) {
        if (playbackGeneration.get() == myGen) {
          synchronized(threadLock) {
            if (pendingPlayback === plan) pendingPlayback = null
            cancelCurrentPlayback = true
          }
          _isPlaying.value = false
        }
        plan.done.complete(Unit)
      }
    }
  }

  /** Plays a short confirmation or miss feedback chirp through the same continuous mixer. */
  suspend fun playCue(correct: Boolean, baseHz: Int) {
    ensureMixerRunning()
    val freq = if (correct) (baseHz + 180).coerceIn(300, 1400).toDouble() else 260.0
    val durationMs = if (correct) 55.0 else 110.0
    val plan = CuePlan(freqHz = freq, durationSamples = msToSamples(durationMs))
    synchronized(threadLock) {
      pendingCue?.done?.complete(Unit)
      pendingCue = plan
    }
    try {
      plan.done.await()
    } finally {
      if (!plan.done.isCompleted) {
        plan.done.complete(Unit)
      }
    }
  }

  fun stopPlayback() {
    playbackGeneration.incrementAndGet()
    synchronized(threadLock) {
      pendingPlayback?.done?.complete(Unit)
      pendingPlayback = null
      cancelCurrentPlayback = true
    }
    _isPlaying.value = false
    if (!liveKeyDown.get()) {
      _isToneActive.value = false
    }
  }

  /** Keeps compatibility with PounderScreen; mixer stays warm with no track recreation. */
  fun startLiveOscillator() {
    ensureMixerRunning()
  }

  fun setLiveKeyDown(down: Boolean) {
    if (down) ensureMixerRunning()
    liveKeyDown.set(down)
    _isToneActive.value = down
  }

  fun stopLiveOscillator() {
    liveKeyDown.set(false)
    if (!_isPlaying.value) {
      _isToneActive.value = false
    }
  }

  fun release() {
    liveKeyDown.set(false)
    stopPlayback()
    synchronized(threadLock) {
      pendingCue?.done?.complete(Unit)
      pendingCue = null
    }
    shutdownMixer()
  }

  private fun runMixerLoop() {
    val track = try {
      createTrack()
    } catch (_: Throwable) {
      mixerRunning.set(false)
      return
    }

    val buffer = ShortArray(CHUNK_FRAMES)
    val zeroBuffer = ShortArray(CHUNK_FRAMES)
    val rampSamples = msToSamples(RAMP_MS)
    val rampStep = 1.0 / rampSamples.toDouble()

    val toneVoice = SmoothVoice()
    val cueVoice = SmoothVoice()
    val liveVoice = SmoothVoice()

    var activePlayback: PlaybackPlan? = null
    var segIdx = 0
    var segPos = 0

    var activeCue: CuePlan? = null
    var cuePos = 0

    var lastToneActive = false

    try {
      // Prime the AudioFlinger buffer with clean silence before starting playback
      // to avoid any initial underrun click or pop on the hardware speaker amp.
      repeat(SILENT_WARMUP_CHUNKS) {
        track.write(zeroBuffer, 0, CHUNK_FRAMES)
      }
      track.play()

      while (mixerRunning.get()) {
        renderChunk(
          buffer = buffer,
          rampSamples = rampSamples,
          rampStep = rampStep,
          toneVoice = toneVoice,
          cueVoice = cueVoice,
          liveVoice = liveVoice,
          getState = { activePlayback },
          setState = { activePlayback = it },
          getSegIdx = { segIdx },
          setSegIdx = { segIdx = it },
          getSegPos = { segPos },
          setSegPos = { segPos = it },
          getCue = { activeCue },
          setCue = { activeCue = it },
          getCuePos = { cuePos },
          setCuePos = { cuePos = it },
        )

        val toneActiveNow = liveKeyDown.get() || (
          activePlayback != null &&
            segIdx < (activePlayback?.segments?.size ?: 0) &&
            activePlayback?.segments?.get(segIdx)?.isTone == true
          )
        if (toneActiveNow != lastToneActive) {
          lastToneActive = toneActiveNow
          _isToneActive.value = toneActiveNow
        }

        track.write(buffer, 0, CHUNK_FRAMES)
      }

      // Fade any remaining voice amplitude smoothly down to exact 0.0
      repeat(SILENT_TAIL_CHUNKS) {
        var anyNonZero = false
        for (i in 0 until CHUNK_FRAMES) {
          val s = toneVoice.nextSample(false, rampStep, TONE_AMPLITUDE) +
            cueVoice.nextSample(false, rampStep, CUE_AMPLITUDE) +
            liveVoice.nextSample(false, rampStep, TONE_AMPLITUDE)
          val clamped = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
          buffer[i] = clamped
          if (clamped.toInt() != 0) anyNonZero = true
        }
        track.write(if (anyNonZero) buffer else zeroBuffer, 0, CHUNK_FRAMES)
      }

      // Complete any waiters so coroutines don't hang on teardown
      activePlayback?.done?.complete(Unit)
      activeCue?.done?.complete(Unit)
      try {
        track.pause()
        track.flush()
      } catch (_: Throwable) {
        // Ignore teardown interrupts
      }
    } catch (_: Throwable) {
      activePlayback?.done?.complete(Unit)
      activeCue?.done?.complete(Unit)
    } finally {
      try {
        track.release()
      } catch (_: Throwable) {
        // Ignore teardown interrupts
      }
      if (_isToneActive.value) _isToneActive.value = false
    }
  }

  private inline fun renderChunk(
    buffer: ShortArray,
    rampSamples: Int,
    rampStep: Double,
    toneVoice: SmoothVoice,
    cueVoice: SmoothVoice,
    liveVoice: SmoothVoice,
    getState: () -> PlaybackPlan?,
    setState: (PlaybackPlan?) -> Unit,
    getSegIdx: () -> Int,
    setSegIdx: (Int) -> Unit,
    getSegPos: () -> Int,
    setSegPos: (Int) -> Unit,
    getCue: () -> CuePlan?,
    setCue: (CuePlan?) -> Unit,
    getCuePos: () -> Int,
    setCuePos: (Int) -> Unit,
  ) {
    liveVoice.freqHz = liveToneHz.get().toDouble()

    for (i in 0 until CHUNK_FRAMES) {
      // Handle playback cancellation / switching only after toneVoice fades to exact silence
      var activePlayback = getState()
      if (cancelCurrentPlayback) {
        if (activePlayback != null) {
          activePlayback.done.complete(Unit)
          activePlayback = null
          setState(null)
          setSegIdx(0)
          setSegPos(0)
        }
        if (toneVoice.ramp == 0.0) {
          cancelCurrentPlayback = false
        }
      }

      if (activePlayback == null && toneVoice.ramp == 0.0) {
        val next = synchronized(threadLock) {
          val p = pendingPlayback
          pendingPlayback = null
          p
        }
        if (next != null) {
          activePlayback = next
          setState(next)
          setSegIdx(0)
          setSegPos(0)
          val firstSeg = next.segments.firstOrNull()
          if (firstSeg != null && firstSeg.stepIndex >= 0) {
            next.onStepIndex?.invoke(firstSeg.stepIndex)
          }
        }
      }

      var toneTarget = false
      if (activePlayback != null && !cancelCurrentPlayback) {
        var segIdx = getSegIdx()
        var segPos = getSegPos()
        if (segIdx < activePlayback.segments.size) {
          val seg = activePlayback.segments[segIdx]
          toneVoice.freqHz = seg.freqHz
          if (seg.isTone) {
            val effectiveRamp = rampSamples.coerceAtMost(seg.durationSamples / 2)
            toneTarget = segPos < (seg.durationSamples - effectiveRamp)
          }
          segPos++
          if (segPos >= seg.durationSamples) {
            segIdx++
            segPos = 0
            if (segIdx < activePlayback.segments.size) {
              val nextSeg = activePlayback.segments[segIdx]
              if (nextSeg.stepIndex >= 0) {
                activePlayback.onStepIndex?.invoke(nextSeg.stepIndex)
              }
            } else {
              val finishedGen = activePlayback.generation
              activePlayback.done.complete(Unit)
              setState(null)
              if (playbackGeneration.get() == finishedGen) {
                _isPlaying.value = false
              }
            }
          }
          setSegIdx(segIdx)
          setSegPos(segPos)
        }
      }

      // Handle feedback cue voice (switches cleanly once cueVoice is silent)
      var activeCue = getCue()
      var cuePos = getCuePos()
      if (activeCue == null && cueVoice.ramp == 0.0) {
        val nextCue = synchronized(threadLock) {
          val c = pendingCue
          pendingCue = null
          c
        }
        if (nextCue != null) {
          activeCue = nextCue
          cuePos = 0
          cueVoice.freqHz = nextCue.freqHz
          setCue(nextCue)
          setCuePos(0)
        }
      } else if (pendingCue != null) {
        // If another cue arrives while one is sounding, fade current one out first
        if (cueVoice.ramp == 0.0) {
          activeCue?.done?.complete(Unit)
          val nextCue = synchronized(threadLock) {
            val c = pendingCue
            pendingCue = null
            c
          }
          activeCue = nextCue
          cuePos = 0
          if (nextCue != null) cueVoice.freqHz = nextCue.freqHz
          setCue(nextCue)
          setCuePos(0)
        }
      }

      var cueTarget = false
      if (activeCue != null && pendingCue == null) {
        val effectiveRamp = rampSamples.coerceAtMost(activeCue.durationSamples / 2)
        cueTarget = cuePos < (activeCue.durationSamples - effectiveRamp)
        cuePos++
        if (cuePos >= activeCue.durationSamples) {
          activeCue.done.complete(Unit)
          setCue(null)
          setCuePos(0)
        } else {
          setCuePos(cuePos)
        }
      }

      val mix = toneVoice.nextSample(toneTarget, rampStep, TONE_AMPLITUDE) +
        cueVoice.nextSample(cueTarget, rampStep, CUE_AMPLITUDE) +
        liveVoice.nextSample(liveKeyDown.get(), rampStep, TONE_AMPLITUDE)

      buffer[i] = (mix.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
    }
  }
}
