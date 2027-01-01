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
    '=' to "-...-", '+' to ".-.-.", '-' to "-....-", '@' to ".--.-.",
  )

  private val CODE_TO_CHAR: Map<String, Char> = CHAR_TO_CODE.entries.associate { (k, v) -> v to k }

  /** NATO / ITU phonetic words for letters, digits, and punctuation. */
  private val CHAR_TO_PHONETIC: Map<Char, String> = mapOf(
    'A' to "Alfa", 'B' to "Bravo", 'C' to "Charlie", 'D' to "Delta",
    'E' to "Echo", 'F' to "Foxtrot", 'G' to "Golf", 'H' to "Hotel",
    'I' to "India", 'J' to "Juliett", 'K' to "Kilo", 'L' to "Lima",
    'M' to "Mike", 'N' to "November", 'O' to "Oscar", 'P' to "Papa",
    'Q' to "Quebec", 'R' to "Romeo", 'S' to "Sierra", 'T' to "Tango",
    'U' to "Uniform", 'V' to "Victor", 'W' to "Whiskey", 'X' to "X-ray",
    'Y' to "Yankee", 'Z' to "Zulu",
    '0' to "Zero", '1' to "One", '2' to "Two", '3' to "Three",
    '4' to "Four", '5' to "Five", '6' to "Six", '7' to "Seven",
    '8' to "Eight", '9' to "Nine",
    '.' to "Period", ',' to "Comma", '?' to "Question", '/' to "Slash",
    '=' to "Equals", '+' to "Plus", '-' to "Hyphen", '@' to "At",
  )

  /** Procedure signals (prosigns sent without inter-char gap) and common CW abbreviations. */
  data class SignalEntry(
    val label: String,
    val meaning: String,
    val code: String,
    val isProsign: Boolean,
  )

  val SIGNALS: List<SignalEntry> = listOf(
    SignalEntry("<AR>", "End of message", ".-.-.", isProsign = true),
    SignalEntry("<SK>", "End of contact", "...-.-", isProsign = true),
    SignalEntry("<BT>", "Break / new paragraph", "-...-", isProsign = true),
    SignalEntry("<KN>", "Over — named station", "-.--.", isProsign = true),
    SignalEntry("CQ", "Calling any station", "-.-. --.-", isProsign = false),
    SignalEntry("DE", "From (this is)", "-.. .", isProsign = false),
    SignalEntry("73", "Best regards", "--... ...--", isProsign = false),
    SignalEntry("5NN", "Signal report 599", "..... -. -.", isProsign = false),
    SignalEntry("QTH", "My location is", "--.- - ....", isProsign = false),
  )

  val LETTERS: List<Char> = ('A'..'Z').toList()
  val DIGITS: List<Char> = ('0'..'9').toList()
  val PUNCTUATION: List<Char> = listOf('.', ',', '?', '/', '=', '+', '-', '@')

  fun codeOf(c: Char): String = CHAR_TO_CODE[c.uppercaseChar()].orEmpty()

  fun phoneticOf(c: Char): String = CHAR_TO_PHONETIC[c.uppercaseChar()].orEmpty()

  fun decode(code: String): Char? = CODE_TO_CHAR[code]

  fun toVisual(code: String): String =
    code.trim().split(' ').filter { it.isNotEmpty() }.joinToString("  ") { group ->
      group.map { if (it == '.') '·' else '–' }.joinToString(" ")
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
