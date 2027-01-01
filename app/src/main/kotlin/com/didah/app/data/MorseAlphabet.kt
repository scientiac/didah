package com.didah.app.data

object MorseAlphabet {
  /** Official 40-character Koch (G4FON) sequence. */
  val KOCH_SEQUENCE: List<Char> = listOf(
    'K', 'M', 'R', 'S', 'U', 'A', 'P', 'T', 'L', 'O',
    'W', 'I', '.', 'N', 'J', 'E', 'F', '0', 'Y', ',',
    'V', 'G', '5', '/', 'Q', '9', 'Z', 'H', '3', '8',
    'B', '?', '4', '2', '7', 'C', '1', 'D', '6', 'X',
  )

  private val CHAR_TO_CODE: Map<Char, String> = mapOf(
    'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..",
    'E' to ".", 'F' to "..-.", 'G' to "--.", 'H' to "....",
    'I' to "..", 'J' to ".---", 'K' to "-.-", 'L' to ".-..",
    'M' to "--", 'N' to "-.", 'O' to "---", 'P' to ".--.",
    'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-",
    'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-",
    'Y' to "-.--", 'Z' to "--..",
    '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--",
    '4' to "....-", '5' to ".....", '6' to "-....", '7' to "--...",
    '8' to "---..", '9' to "----.",
    '.' to ".-.-.-", ',' to "--..--", '?' to "..--..", '/' to "-..-.",
  )

  private val CODE_TO_CHAR: Map<String, Char> = CHAR_TO_CODE.entries.associate { (k, v) -> v to k }

  val LETTERS: List<Char> = ('A'..'Z').toList()
  val DIGITS: List<Char> = ('0'..'9').toList()
  val PUNCTUATION: List<Char> = listOf('.', ',', '?', '/')

  fun codeOf(c: Char): String = CHAR_TO_CODE[c.uppercaseChar()].orEmpty()

  fun decode(code: String): Char? = CODE_TO_CHAR[code]

  fun toVisual(code: String): String =
    code.map { if (it == '.') '·' else '–' }.joinToString(" ")

  /** Classic sound-first rhythm mnemonic: "di-dah" for A, "dah-di-dah" for K. */
  fun toRhythm(c: Char): String {
    val code = codeOf(c)
    if (code.isEmpty()) return ""
    return code.mapIndexed { index, symbol ->
      val isLast = index == code.lastIndex
      when {
        symbol == '-' -> "dah"
        isLast -> "dit"
        else -> "di"
      }
    }.joinToString("-")
  }

  /** Standard PARIS dit duration in ms at character speed. */
  fun ditMs(charWpm: Int): Double = 1200.0 / charWpm.coerceAtLeast(5)

  /**
   * ARRL Farnsworth timing (ms):
   * Characters are sent at [charWpm]; extra space stretches inter-char and inter-word
   * gaps so effective overall speed matches [spaceWpm].
   */
  data class Timing(
    val ditMs: Double,
    val dahMs: Double,
    val elementGapMs: Double,
    val charGapMs: Double,
    val wordGapMs: Double,
  )

  fun timing(charWpm: Int, spaceWpm: Int): Timing {
    val c = charWpm.coerceIn(5, 45).toDouble()
    val s = spaceWpm.coerceIn(5, charWpm.coerceIn(5, 45)).toDouble()
    val u = 1200.0 / c
    if (s >= c) {
      return Timing(
        ditMs = u,
        dahMs = u * 3.0,
        elementGapMs = u,
        charGapMs = u * 3.0,
        wordGapMs = u * 7.0,
      )
    }
    // ARRL standard Farnsworth formula:
    // ta = (60*c - 37.2*s) / (c*s) seconds across 19 standard spacing units (3*char + 7*word)
    val taSec = (60.0 * c - 37.2 * s) / (c * s)
    val tcMs = (taSec * 1000.0) / 19.0
    return Timing(
      ditMs = u,
      dahMs = u * 3.0,
      elementGapMs = u,
      charGapMs = tcMs * 3.0,
      wordGapMs = tcMs * 7.0,
    )
  }
}
